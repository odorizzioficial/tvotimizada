package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import android.os.Build
import dadb.AdbStream
import dadb.Dadb
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import okio.BufferedSink
import okio.BufferedSource
import okio.buffer
import okio.sink
import okio.source
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * "Depuracao sem fio" (Android 11+ na TV): a TV mostra um codigo de 6 digitos,
 * o app pareia uma vez e depois conecta por TLS numa porta que muda.
 *
 * A biblioteca libadb-android cuida do pareamento e do TLS. Para o resto do app
 * nada muda: [WirelessDadb] se apresenta como uma conexao do dadb, entao shell,
 * instalar APK, enviar arquivo e reiniciar funcionam igual a porta 5555.
 */
object WirelessAdb {

    /** Chave e certificado do app para o pareamento, criados uma vez e guardados. */
    private class Identity(val key: PrivateKey, val cert: Certificate)

    @Volatile
    private var identity: Identity? = null

    private fun identity(context: Context): Identity {
        identity?.let { return it }
        return synchronized(this) {
            identity ?: load(context.applicationContext).also { identity = it }
        }
    }

    private fun load(context: Context): Identity {
        val dir = File(context.filesDir, "adb-tls").apply { mkdirs() }
        val keyFile = File(dir, "key.pk8")
        val certFile = File(dir, "cert.der")
        if (keyFile.exists() && certFile.exists()) {
            runCatching {
                val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                val cert = certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
                return Identity(key, cert)
            }
        }
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val name = X500Name("CN=TVOtimizada")
        val now = Date()
        val until = Date(now.time + 25L * 365 * 24 * 60 * 60 * 1000)
        val holder = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now.time), now, until, name, pair.public)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private))
        val cert = JcaX509CertificateConverter().getCertificate(holder)
        keyFile.writeBytes(pair.private.encoded)
        certFile.writeBytes(cert.encoded)
        return Identity(pair.private, cert)
    }

    /** Uma conexao da libadb (cada uma guarda uma so conexao). */
    private class Manager(private val id: Identity) : AbsAdbConnectionManager() {
        init {
            // Protocolo do Android 11 (o que tem TLS); a TV e que decide o resto.
            setApi(Build.VERSION_CODES.R)
            setTimeout(20, TimeUnit.SECONDS)
        }

        override fun getPrivateKey(): PrivateKey = id.key
        override fun getCertificate(): Certificate = id.cert
        override fun getDeviceName(): String = "TVOtimizada"
    }

    /**
     * Pareia com a TV usando o codigo e a porta da tela "Parear dispositivo com
     * codigo de pareamento". So precisa uma vez por TV.
     */
    fun pair(context: Context, host: String, pairPort: Int, code: String) {
        val manager = Manager(identity(context))
        try {
            manager.pair(host, pairPort, code.filter { it.isDigit() })
        } finally {
            runCatching { manager.disconnect() }
        }
    }

    /** Conecta na porta da "Depuracao sem fio" (a que aparece em "Endereco IP e porta"). */
    fun connect(context: Context, host: String, port: Int): Dadb {
        val manager = Manager(identity(context))
        val ok = try {
            manager.connect(host, port)
        } catch (e: InterruptedException) {
            throw IOException("timeout", e)
        }
        if (!ok && !manager.isConnected) throw IOException("Wireless debugging connection failed")
        return WirelessDadb(manager)
    }

    /** Faz a conexao da libadb parecer uma conexao do dadb. */
    private class WirelessDadb(private val manager: Manager) : Dadb {

        override fun open(destination: String): AdbStream {
            val stream = try {
                manager.openStream(destination)
            } catch (e: InterruptedException) {
                throw IOException("interrupted", e)
            } catch (e: IllegalStateException) {
                throw IOException(e.message, e)
            }
            val input = EndSafeInput(stream)
            val output = stream.openOutputStream()
            return object : AdbStream {
                override val source: BufferedSource = input.source().buffer()
                override val sink: BufferedSink = output.sink().buffer()
                override fun close() {
                    runCatching { stream.close() }
                }
            }
        }

        // Depuracao sem fio so existe no Android 11+, que tem "cmd" e o shell v2.
        override fun supportsFeature(feature: String): Boolean = feature == "cmd" || feature == "shell_v2"

        override fun close() {
            runCatching { manager.disconnect() }
        }

        override fun toString() = "wireless"
    }

    /**
     * A libadb as vezes avisa o fim normal de um comando com o erro "Stream closed."
     * (quando a TV fecha o canal enquanto o app ainda esperava dados), em vez de
     * devolver "fim" (-1). Isso fazia instalar APK e alguns comandos falharem pela
     * Depuracao sem fio mesmo dando certo na TV. Aqui o fim vira fim de verdade.
     */
    private class EndSafeInput(private val stream: io.github.muntashirakon.adb.AdbStream) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n <= 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (stream.isClosed) return -1
            return try {
                stream.read(b, off, len)
            } catch (e: IOException) {
                if (stream.isClosed) -1 else throw e
            }
        }
    }
}
