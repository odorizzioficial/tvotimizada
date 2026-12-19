package com.odorizzioficial.tvotimizada.data

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.RemoteLaunchActivity

/** Bloco "Controle TV" na central (Configuracoes rapidas): abre o controle sem passar pelo app. */
class RemoteTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile_label)
            updateTile()
        }
    }

    override fun onTileAdded() {
        super.onTileAdded()
        RemoteShortcuts.setTileAdded(this, true)
    }

    override fun onTileRemoved() {
        RemoteShortcuts.setTileAdded(this, false)
        super.onTileRemoved()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { openRemote() } else openRemote()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openRemote() {
        val intent = Intent(this, RemoteLaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 7, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
