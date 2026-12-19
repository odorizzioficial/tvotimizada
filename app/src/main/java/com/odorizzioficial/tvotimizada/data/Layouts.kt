package com.odorizzioficial.tvotimizada.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Um layout (tela inicial) pronto para instalar na aba Layouts. */
@Serializable
data class LayoutItem(
    val id: String,
    val name: String,
    /** Descricao por idioma: "pt", "en", "es". */
    val about: Map<String, String> = emptyMap(),
    /** Link do projeto no GitHub (o app acha o APK no ultimo release) ou link direto do .apk. */
    val source: String,
    /** Parte do nome do arquivo do release, quando o projeto publica varios APKs. */
    val apk: String? = null,
    /** Pacote do launcher, quando conhecido (para saber se ja esta instalado). */
    val pkg: String? = null,
    /** Cor do cartao (#RRGGBB). */
    val color: String? = null,
    /**
     * Imagem de exemplo: nome de um arquivo de data/previews (ex.: "aura-tv.jpg",
     * que tambem pode vir dentro do app) ou um link https direto.
     */
    val preview: String? = null,
    /** Nao roda em Fire TV. */
    val noFireTv: Boolean = false
) {
    /** Pagina do projeto no GitHub (para o botao de link), tambem quando o APK vem direto do repositorio. */
    val projectUrl: String?
        get() {
            val m = Regex("""^https://(?:github\.com|raw\.githubusercontent\.com)/([^/]+)/([^/?#]+)""").find(source) ?: return null
            return "https://github.com/${m.groupValues[1]}/${m.groupValues[2].removeSuffix(".git")}"
        }

    fun aboutFor(lang: String): String =
        about[lang] ?: about[lang.substringBefore('-')] ?: about["en"] ?: about.values.firstOrNull().orEmpty()
}

@Serializable
private data class LayoutFile(val schema: Int = 1, val layouts: List<LayoutItem> = emptyList())

/**
 * Lista de layouts. Vem do arquivo data/layouts.json do repositorio do app no
 * GitHub, assim da para adicionar layouts novos sem lancar uma versao. Sem
 * internet, usa a ultima lista baixada ou a que vem dentro do app.
 */
object LayoutCatalog {

    const val URL = "https://raw.githubusercontent.com/odorizzioficial/tvotimizada/main/data/layouts.json"

    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun load(context: Context): List<LayoutItem> = withContext(Dispatchers.IO) {
        val cache = File(context.filesDir, "layouts.json")
        val remote = runCatching {
            client.newCall(Request.Builder().url(URL).header("User-Agent", "TVOtimizada").build()).execute().use { r ->
                if (!r.isSuccessful) null else r.body?.string()
            }
        }.getOrNull()?.takeIf { parse(it).isNotEmpty() }
        if (remote != null) {
            runCatching { cache.writeText(remote) }
            return@withContext parse(remote)
        }
        val cached = runCatching { cache.readText() }.getOrNull()?.let { parse(it) }.orEmpty()
        if (cached.isNotEmpty()) return@withContext cached
        val bundled = runCatching { context.assets.open("layouts.json").use { it.readBytes().decodeToString() } }.getOrNull()
        bundled?.let { parse(it) }.orEmpty()
    }

    /** Versao do ultimo release do layout no GitHub (null se nao for do GitHub ou sem internet). */
    suspend fun latestVersion(item: LayoutItem, abis: List<String>): String? = withContext(Dispatchers.IO) {
        if (!GithubApk.isRepoLink(item.source)) return@withContext null
        runCatching { GithubApk.resolve(client, item.source, abis, item.apk).tag }.getOrNull()
    }

    /** O release tem numero de versao maior que o instalado na TV? */
    fun isNewer(latest: String, installed: String): Boolean {
        val a = Regex("\\d+").findAll(latest).map { it.value.toLongOrNull() ?: 0L }.toList()
        val b = Regex("\\d+").findAll(installed).map { it.value.toLongOrNull() ?: 0L }.toList()
        if (a.isEmpty() || b.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0L }
            val y = b.getOrElse(i) { 0L }
            if (x != y) return x > y
        }
        return false
    }

    private fun parse(text: String): List<LayoutItem> =
        runCatching { json.decodeFromString<LayoutFile>(text).layouts }.getOrDefault(emptyList())
            .filter { it.source.startsWith("https://") && it.name.isNotBlank() }
}
