package com.odorizzioficial.tvotimizada.data

import com.odorizzioficial.tvotimizada.R
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/** APK escolhido pela pessoa (arquivo do aparelho ou link). */
data class PickedApk(
    val name: String,
    val sizeBytes: Long,
    val uri: Uri? = null,
    val url: String? = null,
    /** Parte do nome do APK no release do GitHub, quando o projeto publica varios. */
    val assetHint: String? = null
) {
    /** .apks / .xapk / .apkm: APK dividido em varias partes. */
    val isBundle: Boolean
        get() = name.substringAfterLast('.', "").lowercase() in setOf("apks", "xapk", "apkm")
}

/** Arquivos prontos para mandar para a TV. [obbs] = arquivo local -> caminho na TV. */
data class PreparedApk(
    val apks: List<File>,
    val obbs: List<Pair<File, String>>,
    /** Pacote e nome lidos do proprio APK (para conferir na TV depois). */
    val packageName: String? = null,
    val label: String? = null
) {
    val isSplit: Boolean get() = apks.size > 1
}

/**
 * Prepara o APK numa copia temporaria do app antes de mandar para a TV: assim o
 * tamanho e conhecido (o ADB precisa dele) e o arquivo original nao e alterado.
 */
object ApkSource {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun describe(context: Context, uri: Uri): PickedApk {
        var name = "app.apk"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val s = c.getColumnIndex(OpenableColumns.SIZE)
                    if (n >= 0) name = c.getString(n) ?: name
                    if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                }
            }
        }
        return PickedApk(name = name, sizeBytes = size, uri = uri)
    }

    fun fromUrl(url: String): PickedApk {
        val name = url.substringBefore('?').substringAfterLast('/').ifBlank { "app.apk" }
        return PickedApk(name = name, sizeBytes = -1, url = url)
    }

    /**
     * Copia o arquivo para o cache e prepara o envio. Aceita .apk comum e os
     * pacotes com APK dividido (.apks, .xapk, .apkm): neles os varios APKs saem
     * do ZIP, e os arquivos .obb do .xapk vao junto. [onProgress] recebe 0..1
     * (ou -1 sem tamanho).
     */
    suspend fun materialize(
        context: Context,
        apk: PickedApk,
        abis: List<String>,
        onResolved: (GithubAsset) -> Unit,
        onProgress: (Float) -> Unit
    ): PreparedApk =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "apk")
            dir.deleteRecursively()
            dir.mkdirs()
            val download = File(dir, "recebido.bin")
            try {
                when {
                    apk.uri != null -> {
                        val input = context.contentResolver.openInputStream(apk.uri)
                            ?: throw UserMessage(R.string.err_open_file)
                        input.use { copy(it, download, apk.sizeBytes, onProgress) }
                    }

                    apk.url != null -> {
                        // Link do repositorio (sem ser do .apk): acha o APK no release sozinho.
                        val link = if (GithubApk.isRepoLink(apk.url)) {
                            GithubApk.resolve(client, apk.url, abis, apk.assetHint).also(onResolved).url
                        } else apk.url
                        // Se o link abrir uma pagina (ex.: link encurtado que leva ao
                        // GitHub), descobre o endereco final e procura o APK la.
                        val page = fetch(link, download, onProgress)
                        if (page != null) {
                            if (!GithubApk.isRepoLink(page)) throw UserMessage(R.string.err_link_is_page)
                            val asset = GithubApk.resolve(client, page, abis, apk.assetHint).also(onResolved)
                            if (fetch(asset.url, download, onProgress) != null) throw UserMessage(R.string.err_link_is_page)
                        }
                    }

                    else -> throw UserMessage(R.string.err_no_apk)
                }
                if (!looksLikeZip(download)) throw UserMessage(R.string.err_invalid_apk)
                withIdentity(context, unpack(download, dir))
            } catch (e: CancellationException) {
                dir.deleteRecursively()
                throw e
            }
        }

    /** Le o nome do pacote e do app direto do APK (o base, se for dividido). */
    private fun withIdentity(context: Context, prepared: PreparedApk): PreparedApk {
        val base = prepared.apks.firstOrNull { it.name.contains("base", ignoreCase = true) }
            ?: prepared.apks.maxByOrNull { it.length() }
            ?: return prepared
        return runCatching {
            val pm = context.packageManager
            val info = pm.getPackageArchiveInfo(base.path, 0) ?: return prepared
            val label = info.applicationInfo?.let { app ->
                app.sourceDir = base.path
                app.publicSourceDir = base.path
                app.loadLabel(pm).toString()
            }
            prepared.copy(packageName = info.packageName, label = label)
        }.getOrDefault(prepared)
    }

    private fun unpack(download: File, dir: File): PreparedApk {
        ZipFile(download).use { zip ->
            val entries = zip.entries().toList().filter { !it.isDirectory }
            // APK comum: o AndroidManifest.xml fica na raiz do ZIP.
            if (entries.any { it.name == "AndroidManifest.xml" }) {
                val base = File(dir, "base.apk")
                download.renameTo(base)
                return PreparedApk(apks = listOf(base), obbs = emptyList())
            }
            val apkEntries = entries.filter { it.name.endsWith(".apk", ignoreCase = true) }
            if (apkEntries.isEmpty()) {
                throw UserMessage(R.string.err_no_apk_inside)
            }
            val parts = File(dir, "partes").apply { mkdirs() }
            val apks = apkEntries.mapIndexed { i, entry ->
                val name = entry.name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9_.-]"), "_")
                val out = File(parts, "${i}_$name")
                zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                out
            }
            val obbs = entries
                .filter { it.name.startsWith("Android/obb/") && it.name.endsWith(".obb", ignoreCase = true) }
                .mapIndexed { i, entry ->
                    val out = File(parts, "obb_$i.obb")
                    zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                    out to "/sdcard/${entry.name}"
                }
            download.delete()
            return PreparedApk(apks = apks, obbs = obbs)
        }
    }

    /**
     * Baixa [url] para [target]. Se a resposta for uma pagina da web (HTML) em
     * vez de um arquivo, nao salva e devolve o endereco final (depois dos
     * redirecionamentos); se baixou o arquivo, devolve null.
     */
    private suspend fun fetch(url: String, target: File, onProgress: (Float) -> Unit): String? {
        val request = Request.Builder().url(url).header("User-Agent", "TVOtimizada").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw UserMessage(R.string.err_http, response.code)
            val body = response.body ?: throw UserMessage(R.string.err_empty)
            val type = body.contentType()?.let { "${it.type}/${it.subtype}" }.orEmpty().lowercase()
            if (type == "text/html") return response.request.url.toString()
            body.byteStream().use { copy(it, target, body.contentLength(), onProgress) }
            return null
        }
    }

    /** Aceita link sem "https://" e com espacos em volta. */
    fun normalizeUrl(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.contains(' ')) return null
        val withScheme = if (text.startsWith("http://") || text.startsWith("https://")) text else "https://$text"
        return withScheme.takeIf { it.substringAfter("://").substringBefore('/').contains('.') }
    }

    private suspend fun copy(input: InputStream, target: File, total: Long, onProgress: (Float) -> Unit) {
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var copied = 0L
            var last = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                copied += read
                val now = System.currentTimeMillis()
                if (now - last > 150) {
                    last = now
                    onProgress(if (total > 0) (copied.toFloat() / total).coerceIn(0f, 1f) else -1f)
                }
            }
        }
    }

    /** APK (e .apks/.xapk/.apkm) e um ZIP: comeca com "PK". */
    private fun looksLikeZip(file: File): Boolean = runCatching {
        file.inputStream().use { val b = ByteArray(2); it.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte() }
    }.getOrDefault(false)

    fun cleanup(context: Context) {
        runCatching { File(context.cacheDir, "apk").deleteRecursively() }
    }
}
