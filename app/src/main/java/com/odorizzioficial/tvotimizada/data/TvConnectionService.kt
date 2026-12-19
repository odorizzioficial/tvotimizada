package com.odorizzioficial.tvotimizada.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Pedidos vindos da notificacao (ex.: "Desconectar") para o app. */
object ConnectionEvents {
    private val _disconnect = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val disconnect: SharedFlow<Unit> = _disconnect.asSharedFlow()

    fun requestDisconnect() {
        _disconnect.tryEmit(Unit)
    }
}

/**
 * Mantem o app vivo em segundo plano enquanto esta conectado a uma TV, com
 * uma notificacao "Conectado a ...". Assim a conexao (e o controle rapido)
 * continuam prontos quando voce volta ao app, sem reconectar.
 */
class TvConnectionService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ConnectionEvents.requestDisconnect()
            stopSelf()
            return START_NOT_STICKY
        }
        val tv = intent?.getStringExtra(EXTRA_TV) ?: getString(R.string.app_name)
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, TvConnectionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val remote = PendingIntent.getActivity(
            this, 2,
            Intent(this, com.odorizzioficial.tvotimizada.ui.RemoteLaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_tv)
            .setContentTitle(getString(R.string.notif_connected, tv))
            .setContentText(getString(R.string.notif_connected_text))
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_remote), remote)
            .addAction(0, getString(R.string.notif_disconnect), stop)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(ID, notification)
            }
        } catch (t: Throwable) {
            // O Android nao deixou (ex.: app em segundo plano): o app so nao fica preso na memoria.
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** Fechou o app pela lista de recentes: solta a TV. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        ConnectionEvents.requestDisconnect()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        private const val CHANNEL = "connection"
        private const val ID = 42
        private const val EXTRA_TV = "tv"
        private const val ACTION_STOP = "com.odorizzioficial.tvotimizada.STOP"

        fun start(context: Context, tvName: String) {
            runCatching {
                ContextCompat.startForegroundService(
                    context, Intent(context, TvConnectionService::class.java).putExtra(EXTRA_TV, tvName)
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, TvConnectionService::class.java)) }
        }
    }
}
