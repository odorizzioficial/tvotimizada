package com.odorizzioficial.tvotimizada.data

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.RemoteLaunchActivity

/** Bloco da central e atalho da tela inicial que abrem o controle. */
object RemoteShortcuts {

    private fun sp(context: Context) = context.getSharedPreferences("tv", Context.MODE_PRIVATE)

    /** Rodando na propria TV: nao tem central de blocos nem tela de toque. */
    fun isTv(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    fun tileAdded(context: Context): Boolean = sp(context).getBoolean("tile_added", false)

    fun setTileAdded(context: Context, added: Boolean) {
        sp(context).edit().putBoolean("tile_added", added).apply()
    }

    /** Android 13+ pergunta direto se pode colocar o bloco; antes disso, a pessoa arrasta ele na central. */
    fun canRequestTile(context: Context): Boolean = Build.VERSION.SDK_INT >= 33 && !isTv(context)

    /** Pede ao Android para colocar o bloco "Controle TV" na central. Resposta: true = esta la. */
    fun requestTile(context: Context, onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 33) {
            onResult(false)
            return
        }
        val bar = context.getSystemService(StatusBarManager::class.java)
        if (bar == null) {
            onResult(false)
            return
        }
        runCatching {
            bar.requestAddTileService(
                ComponentName(context, RemoteTileService::class.java),
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile_remote),
                context.mainExecutor
            ) { result ->
                val ok = result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                if (ok) setTileAdded(context, true)
                onResult(ok || tileAdded(context))
            }
        }.onFailure { onResult(false) }
    }

    fun canPinShortcut(context: Context): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    /** Atalho "Controle TV" na tela inicial do celular. False = o celular nao deixa. */
    fun pinShortcut(context: Context): Boolean {
        if (!canPinShortcut(context)) return false
        val info = ShortcutInfoCompat.Builder(context, "remote")
            .setShortLabel(context.getString(R.string.tile_label))
            .setLongLabel(context.getString(R.string.tile_label))
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_shortcut_remote))
            .setIntent(Intent(context, RemoteLaunchActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        return runCatching { ShortcutManagerCompat.requestPinShortcut(context, info, null) }.getOrDefault(false)
    }
}
