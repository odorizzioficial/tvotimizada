package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import dadb.AdbKeyPair
import java.io.File

/**
 * Chave ADB do app, criada uma vez e guardada na pasta privada. E ela que a TV
 * "lembra" quando a pessoa marca "Sempre permitir": enquanto o app nao for
 * desinstalado, a TV nao pergunta de novo.
 */
object AdbKeys {

    @Volatile
    private var cached: AdbKeyPair? = null

    fun get(context: Context): AdbKeyPair {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: load(context.applicationContext).also { cached = it }
        }
    }

    private fun load(context: Context): AdbKeyPair {
        val dir = File(context.filesDir, "adb").apply { mkdirs() }
        val privateKey = File(dir, "adbkey")
        val publicKey = File(dir, "adbkey.pub")
        if (!privateKey.exists() || !publicKey.exists()) {
            AdbKeyPair.generate(privateKey, publicKey)
            // Nome que aparece na lista de chaves autorizadas da TV.
            runCatching {
                publicKey.writeText(publicKey.readText().replace("unknown@unknown", "TVOtimizada@celular"))
            }
        }
        return AdbKeyPair.read(privateKey, publicKey)
    }
}
