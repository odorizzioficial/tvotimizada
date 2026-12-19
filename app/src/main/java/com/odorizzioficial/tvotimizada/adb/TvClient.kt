package com.odorizzioficial.tvotimizada.adb

import com.odorizzioficial.tvotimizada.data.UserMessage
import com.odorizzioficial.tvotimizada.R
import android.content.Context
import dadb.AdbAuthException
import dadb.AdbShellResponse
import dadb.Dadb
import dadb.InstallResult
import dadb.SyncResult
import com.odorizzioficial.tvotimizada.data.PreparedApk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.source
import java.io.File
import java.io.IOException

/** O que a TV contou sobre ela mesma logo depois de conectar. */
data class TvInfo(
    val host: String,
    val port: Int,
    val brand: String,
    val model: String,
    val androidVersion: String,
    val sdk: Int,
    /** Conectada pela "Depuracao sem fio" (TLS) em vez da porta 5555. */
    val wireless: Boolean = false,
    /** Nome que a pessoa deu para a TV (ex.: "TV da Sala"), se a TV informou. */
    val name: String = ""
) {
    /** Marca e modelo (ex.: "TCL Smart TV Pro"). */
    val brandModel: String
        get() = listOf(brand.replaceFirstChar { it.uppercase() }, model)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android TV" }

    /** Nome para mostrar: o nome da TV, ou marca e modelo. */
    val title: String
        get() = name.takeIf { isRealName(it) } ?: brandModel

    companion object {
        fun isRealName(n: String?): Boolean =
            !n.isNullOrBlank() && n.trim() != "null" && !n.contains("Exception") && n.length <= 60
    }
}

/**
 * Conexao ADB com a TV pela rede (o mesmo que "adb connect IP:5555" no Termux),
 * feita pela biblioteca dadb: nao precisa de Termux nem do binario adb.
 * Todas as chamadas rodam fora da thread principal.
 */
class TvClient private constructor(
    private val factory: () -> Dadb,
    initial: Dadb,
    info: TvInfo
) : AutoCloseable {

    /** Pode ganhar o nome da TV achado na rede depois de conectar. */
    @Volatile
    var info: TvInfo = info

    @Volatile
    private var dadb: Dadb = initial

    /** Chamado quando a conexao caiu e foi refeita sozinha (para mostrar no registro). */
    var onReconnected: (() -> Unit)? = null

    /**
     * Roda [block] na conexao. Se a conexao tiver caido (TV dormiu, Wi-Fi
     * oscilou), refaz a conexao com a mesma chave ja autorizada (a TV nao
     * pergunta de novo) e tenta mais uma vez.
     */
    private fun <T> io(block: (Dadb) -> T): T = try {
        block(dadb)
    } catch (e: Exception) {
        if (!isConnectionLoss(e)) throw e
        runCatching { dadb.close() }
        dadb = factory()
        onReconnected?.invoke()
        block(dadb)
    }

    private fun isConnectionLoss(e: Exception): Boolean =
        e is IOException && e !is UserMessage && e !is AdbAuthException && e !is java.io.FileNotFoundException

    suspend fun shell(command: String): AdbShellResponse = withContext(Dispatchers.IO) {
        io { it.shell(command) }
    }

    /** Abre um canal ADB direto (ex.: "exec:..."), para programas que ficam rodando. */
    suspend fun openStream(destination: String): dadb.AdbStream = withContext(Dispatchers.IO) {
        io { it.open(destination) }
    }

    /** Envia um arquivo do celular para a TV. */
    suspend fun pushFile(file: File, remote: String) = withContext(Dispatchers.IO) {
        val result = io { d -> d.push(file.source(), remote, REGULAR_FILE_0644, System.currentTimeMillis()) }
        if (result is SyncResult.Failure) throw UserMessage(R.string.err_push, result.reason)
    }

    /** Confere se a TV ainda responde (refaz a conexao se precisar). */
    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        runCatching { io { it.shell("echo ok") }.output.contains("ok") }.getOrDefault(false)
    }

    /** Instala (ou atualiza, -r) o APK na TV: comum ou dividido em partes. */
    suspend fun install(prepared: PreparedApk): InstallResult = withContext(Dispatchers.IO) {
        val result = io { d -> if (prepared.isSplit) installSplit(d, prepared.apks) else installSingle(d, prepared.apks.first()) }
        if (result is InstallResult.Success) {
            for ((file, remote) in prepared.obbs) {
                val push = io { d ->
                    d.shell("mkdir -p \"${remote.substringBeforeLast('/')}\"")
                    d.push(file.source(), remote, REGULAR_FILE_0644, System.currentTimeMillis())
                }
                if (push is SyncResult.Failure) {
                    throw UserMessage(R.string.err_obb, push.reason)
                }
            }
        }
        result
    }

    private fun installSingle(d: Dadb, apk: File): InstallResult =
        if (d.supportsFeature("cmd")) {
            d.install(apk.source(), apk.length(), "-r", "--user", "current")
        } else {
            // Android TV muito antiga (antes do 7): envia o arquivo e chama o pm.
            val remote = "/data/local/tmp/tvotimizada-install.apk"
            val push = d.push(apk.source(), remote, REGULAR_FILE_0644, System.currentTimeMillis())
            if (push is SyncResult.Failure) {
                throw UserMessage(R.string.err_push, push.reason)
            } else {
                val response = d.shell("pm install -r \"$remote\"")
                runCatching { d.shell("rm -f \"$remote\"") }
                if (response.allOutput.contains("Success")) InstallResult.Success
                else InstallResult.Failure(response.allOutput.trim())
            }
        }

    /**
     * APK dividido (.apks/.xapk/.apkm): manda so as partes que servem para o
     * processador da TV (as de idioma e tela vao todas) e instala de uma vez.
     */
    private fun installSplit(d: Dadb, apks: List<File>): InstallResult {
        if (!d.supportsFeature("cmd")) {
            throw UserMessage(R.string.err_old_split)
        }
        val abis = d.shell("getprop ro.product.cpu.abilist").output.trim()
            .ifBlank { d.shell("getprop ro.product.cpu.abi").output.trim() }
            .split(',').map { it.trim().replace('-', '_') }.filter { it.isNotEmpty() }
        val abiSplit = Regex("""config\.(arm64_v8a|armeabi_v7a|armeabi|x86_64|x86|mips64|mips)\.apk$""", RegexOption.IGNORE_CASE)
        val (abiParts, others) = apks.partition { abiSplit.containsMatchIn(it.name) }
        val matching = abiParts.filter { f -> abiSplit.find(f.name)?.groupValues?.get(1)?.lowercase()?.let { it in abis } == true }
        val chosen = others + (if (abiParts.isNotEmpty() && matching.isEmpty()) abiParts else matching)
        return d.installMultiple(chosen, "-r", "--user", "current")
    }

    /** Processadores aceitos pela TV, do preferido para o menos (ex.: arm64_v8a, armeabi_v7a). */
    suspend fun abis(): List<String> = withContext(Dispatchers.IO) {
        io { d ->
            d.shell("getprop ro.product.cpu.abilist").output.trim()
                .ifBlank { d.shell("getprop ro.product.cpu.abi").output.trim() }
        }.split(',').map { it.trim().replace('-', '_') }.filter { it.isNotEmpty() }
    }

    /** Reinicia a TV (a conexao cai em seguida). */
    suspend fun reboot() = withContext(Dispatchers.IO) {
        runCatching { dadb.open("reboot:").close() }
        Unit
    }

    override fun close() {
        runCatching { dadb.close() }
    }

    companion object {
        const val DEFAULT_PORT = 5555

        // Arquivo comum com permissao 0644 (octal 100644), como o adb do PC envia.
        private const val REGULAR_FILE_0644 = 33188

        /**
         * Conecta e confere se a TV respondeu. Na primeira vez a TV mostra
         * "Permitir depuracao?": a leitura espera ate 2 minutos pela resposta.
         */
        suspend fun connect(context: Context, host: String, port: Int): TvClient =
            withContext(Dispatchers.IO) {
                val keyPair = AdbKeys.get(context)
                val factory = {
                    Dadb.create(
                        host = host,
                        port = port,
                        keyPair = keyPair,
                        connectTimeout = 5_000,
                        socketTimeout = 120_000,
                        keepAlive = true
                    )
                }
                open(factory, host, port, wireless = false)
            }

        /**
         * Conecta pela "Depuracao sem fio" (TV ja pareada). Se a conexao cair, ela e
         * refeita na mesma porta; se a TV mudar a porta, o app procura de novo.
         */
        suspend fun connectWireless(context: Context, host: String, port: Int): TvClient =
            withContext(Dispatchers.IO) {
                val app = context.applicationContext
                open({ WirelessAdb.connect(app, host, port) }, host, port, wireless = true)
            }

        /** Pareia uma vez com a TV (codigo de 6 digitos e porta da tela de pareamento). */
        suspend fun pair(context: Context, host: String, pairPort: Int, code: String) =
            withContext(Dispatchers.IO) {
                try {
                    WirelessAdb.pair(context.applicationContext, host, pairPort, code)
                } catch (e: Exception) {
                    throw UserMessage(R.string.err_pair_failed)
                }
            }

        private fun open(factory: () -> Dadb, host: String, port: Int, wireless: Boolean): TvClient {
            val dadb = factory()
            try {
                val out = dadb.shell(
                    "getprop ro.product.brand; getprop ro.product.model; " +
                        "getprop ro.build.version.release; getprop ro.build.version.sdk; " +
                        "settings get global device_name 2>/dev/null || echo"
                ).output.lines().map { it.trim() }
                val info = TvInfo(
                    host = host,
                    port = port,
                    brand = out.getOrElse(0) { "" },
                    model = out.getOrElse(1) { "" },
                    androidVersion = out.getOrElse(2) { "" },
                    sdk = out.getOrElse(3) { "" }.toIntOrNull() ?: 0,
                    wireless = wireless,
                    name = out.getOrElse(4) { "" }.takeIf { TvInfo.isRealName(it) }.orEmpty()
                )
                return TvClient(factory, dadb, info)
            } catch (t: Throwable) {
                runCatching { dadb.close() }
                throw t
            }
        }
    }
}
