package com.odorizzioficial.tvotimizada.data

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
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
        val folder = folderFor(backup).substringAfterLast('/')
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
                // Confere onde o Android realmente guardou (algumas marcas ignoram a subpasta).
                val real = runCatching {
                    resolver.query(uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull()?.trim('/')
                if (!real.isNullOrBlank()) return real.replaceFirst(Environment.DIRECTORY_DOWNLOADS, "Download")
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

    /** Nome da pasta da TV dentro de "TV Otimizada Backup". */
    fun folderFor(backup: TvBackup): String =
        "Download/$ROOT/" + backup.title.replace(Regex("""[\\/:*?"<>|]"""), "").trim().ifBlank { "Android TV" }

    /**
     * Abre a pasta do backup no app de arquivos. Se o aparelho nao abrir a pasta
     * direto, abre os Downloads. Devolve false se nao tiver como abrir nada.
     */
    fun openFolder(context: Context, path: String): Boolean {
        val docId = "primary:" + path.trim('/')
        val folderUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", docId)
        val attempts = listOf(
            Intent(Intent.ACTION_VIEW).setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            Intent(Intent.ACTION_VIEW).setDataAndType(folderUri, "resource/folder"),
            Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        )
        for (intent in attempts) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (ignored: ActivityNotFoundException) {
            } catch (ignored: SecurityException) {
            }
        }
        return false
    }
}
