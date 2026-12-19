package com.odorizzioficial.tvotimizada.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Imagens de exemplo dos layouts: primeiro as que vem dentro do app, depois
 * as baixadas antes (guardadas no celular) e, por ultimo, a internet.
 */
object Previews {

    private const val BASE = "https://raw.githubusercontent.com/odorizzioficial/tvotimizada/main/data/previews/"
    private val memory = LruCache<String, Bitmap>(16)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun cached(preview: String): Bitmap? = memory.get(preview)

    suspend fun load(context: Context, preview: String): Bitmap? = withContext(Dispatchers.IO) {
        memory.get(preview)?.let { return@withContext it }
        val bitmap = fromAssets(context, preview) ?: fromDisk(context, preview) ?: download(context, preview)
        bitmap?.also { memory.put(preview, it) }
    }

    private fun fromAssets(context: Context, preview: String): Bitmap? {
        if (preview.startsWith("https://")) return null
        val bytes = runCatching { context.assets.open("previews/$preview").use { it.readBytes() } }.getOrNull() ?: return null
        return decode(bytes)
    }

    private fun cacheFile(context: Context, preview: String) =
        File(File(context.cacheDir, "previews").apply { mkdirs() }, "p" + preview.hashCode().toUInt().toString(16))

    private fun fromDisk(context: Context, preview: String): Bitmap? {
        val f = cacheFile(context, preview)
        return if (f.length() > 0) decode(f.readBytes()) else null
    }

    private fun download(context: Context, preview: String): Bitmap? = runCatching {
        val url = if (preview.startsWith("https://")) preview else BASE + preview
        client.newCall(Request.Builder().url(url).header("User-Agent", "TVOtimizada").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val bytes = r.body?.bytes() ?: return null
            val bitmap = decode(bytes) ?: return null
            // Guarda uma copia pequena (JPEG) para abrir na hora da proxima vez.
            runCatching {
                cacheFile(context, preview).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            }
            bitmap
        }
    }.getOrNull()

    /** Abre a imagem ja reduzida (no maximo ~960 px de largura), para nao pesar na memoria. */
    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 960) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
