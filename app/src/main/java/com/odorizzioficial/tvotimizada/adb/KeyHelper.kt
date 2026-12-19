package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import com.odorizzioficial.tvotimizada.BuildConfig
import dadb.AdbStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Controle rapido: deixa o KeyServer (helper/KeyServer.java) rodando na TV e
 * manda as teclas por um canal que fica aberto. Cada tecla chega na hora, em
 * vez de esperar o "input keyevent" abrir uma maquina Java nova.
 *
 * O KeyServer vai dentro do proprio APK do app: so os .dex sao copiados para
 * a TV (em /data/local/tmp, uma vez por versao do app). Nada e instalado.
 */
class KeyHelper private constructor(private val stream: AdbStream) : AutoCloseable {

    @Volatile
    private var alive = true

    val isAlive: Boolean get() = alive

    /** Aperta a tecla. False = o canal caiu (o app usa o "input keyevent"). */
    fun press(code: Int): Boolean {
        if (!alive) return false
        return try {
            synchronized(this) {
                stream.sink.writeUtf8("$code\n")
                stream.sink.flush()
            }
            true
        } catch (e: Exception) {
            alive = false
            false
        }
    }

    override fun close() {
        if (!alive) return
        alive = false
        runCatching {
            synchronized(this) {
                stream.sink.writeUtf8("q\n")
                stream.sink.flush()
            }
        }
        runCatching { stream.close() }
    }

    companion object {
        private const val SERVER = "com.odorizzioficial.tvotimizada.helper.KeyServer"
        private val REMOTE = "/data/local/tmp/tvotimizada-keys-${BuildConfig.VERSION_CODE}.jar"

        private val pushLock = Mutex()

        /** Copia o arquivo do KeyServer para a TV (so se ainda nao estiver la). */
        private suspend fun ensureOnTv(context: Context, c: TvClient) = pushLock.withLock {
            val jar = localJar(context)
            val size = runCatching { c.shell("stat -c %s $REMOTE 2>/dev/null").output.trim().toLong() }.getOrNull()
            if (size != jar.length()) {
                runCatching { c.shell("rm -f /data/local/tmp/tvotimizada-keys-*.jar") }
                c.pushFile(jar, REMOTE)
            }
        }

        /**
         * Nome de cada app como aparece na TV (o mesmo dos atalhos da tela
         * inicial), lido pelo proprio Android da TV. Vazio = nao deu.
         */
        suspend fun labels(context: Context, c: TvClient): Map<String, String> {
            ensureOnTv(context, c)
            val out = c.shell("CLASSPATH=$REMOTE app_process / $SERVER labels 2>/dev/null").output
            val map = HashMap<String, String>()
            out.lineSequence().forEach { line ->
                if (!line.startsWith("LBL ")) return@forEach
                val body = line.removePrefix("LBL ")
                val tab = body.indexOf('\t')
                if (tab <= 0) return@forEach
                val pkg = body.substring(0, tab).trim()
                val name = body.substring(tab + 1).trim()
                // Um nome igual ao pacote nao ajuda: fica o nome que o app ja conhece.
                if (name.isNotEmpty() && name != pkg && name.length <= 60) map[pkg] = name
            }
            return map
        }

        /** Liga o controle rapido na TV. Null = nao deu (fica o modo normal). */
        suspend fun start(context: Context, c: TvClient): KeyHelper? {
            ensureOnTv(context, c)
            val stream = c.openStream("exec:CLASSPATH=$REMOTE app_process / $SERVER")
            // Espera o "READY" (o Java da TV pode levar um ou dois segundos para abrir).
            val ready = FutureTask { runCatching { stream.source.readUtf8Line() }.getOrNull() }
            Thread(ready, "tvo-keys").apply { isDaemon = true }.start()
            val line = runCatching { ready.get(8, TimeUnit.SECONDS) }.getOrNull()
            if (line?.contains("READY") != true) {
                runCatching { stream.close() }
                return null
            }
            return KeyHelper(stream)
        }

        /** Prepara o arquivo do controle rapido antes de precisar (ao abrir o app). */
        fun prepare(context: Context) {
            runCatching { localJar(context) }
        }

        /**
         * Um .jar so com o .dex onde o KeyServer esta (sem imagens, bibliotecas
         * nem os outros .dex): bem menor, chega na TV e abre mais rapido.
         */
        @Synchronized
        private fun localJar(context: Context): File {
            val out = File(context.cacheDir, "keys-${BuildConfig.VERSION_CODE}.jar")
            if (out.length() > 0) return out
            context.cacheDir.listFiles { f -> f.name.startsWith("keys-") && f.name.endsWith(".jar") }?.forEach { it.delete() }
            val tmp = File(context.cacheDir, "keys.tmp")
            val marker = "L" + SERVER.replace('.', '/') + ";"
            ZipFile(context.applicationInfo.sourceDir).use { apk ->
                val dexes = apk.entries().asSequence().filter { Regex("classes\\d*\\.dex").matches(it.name) }.toList()
                // O .dex que tem o KeyServer (se nao achar, vai tudo, como antes).
                val mine = dexes.firstOrNull { entry ->
                    apk.getInputStream(entry).use { String(it.readBytes(), Charsets.ISO_8859_1).contains(marker) }
                }
                ZipOutputStream(FileOutputStream(tmp)).use { zip ->
                    if (mine != null) {
                        zip.putNextEntry(ZipEntry("classes.dex"))
                        apk.getInputStream(mine).use { it.copyTo(zip) }
                        zip.closeEntry()
                    } else {
                        dexes.forEach { entry ->
                            zip.putNextEntry(ZipEntry(entry.name))
                            apk.getInputStream(entry).use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
            tmp.renameTo(out)
            return out
        }
    }
}
