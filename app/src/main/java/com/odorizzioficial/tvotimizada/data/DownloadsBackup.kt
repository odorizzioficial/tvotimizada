package com.odorizzioficial.tvotimizada.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.odorizzioficial.tvotimizada.adb.TvBackup
import com.odorizzioficial.tvotimizada.adb.TvBackups
import java.io.File

/**
 * Guarda uma copia de cada backup na pasta Download do celular, em
 * "Download/TV Otimizada Backup/<nome da TV>/", sem pedir nada a pessoa.
 * Assim o backup continua existindo mesmo se o app for desinstalado.
 */
object DownloadsBackup {

    private const val ROOT = "TV Otimizada Backup"

    /** Salva e devolve a pasta (ex.: Download/TV Otimizada Backup/TCL Smart TV Pro) ou null se nao deu. */
    fun save(context: Context, backup: TvBackup, fileName: String): String? {
        val folder = backup.title.replace(Regex("""[\\/:*?"<>|]"""), "").trim().ifBlank { "Android TV" }
        val bytes = TvBackups.encode(backup).toByteArray()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$ROOT/$folder")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                val written = resolver.openOutputStream(uri)?.use { it.write(bytes); true } ?: false
                if (!written) {
                    resolver.delete(uri, null, null)
                    return null
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                // Android 8/9: precisa da permissao de armazenamento; sem ela, fica so a copia interna.
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "$ROOT/$folder")
                dir.mkdirs()
                File(dir, fileName).writeBytes(bytes)
            }
            "Download/$ROOT/$folder"
        }.getOrNull()
    }
}
