package com.odorizzioficial.tvotimizada.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.data.RemoteShortcuts
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet

/**
 * Tela das permissoes, no comeco do app (e em Configuracoes > Permissoes):
 * cada uma com o motivo e um botao para ativar.
 */
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    // Muda ao voltar das telas do Android, para reler o que foi ativado.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val isTv = remember { RemoteShortcuts.isTv(context) }

    GlassBackground {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.headlineMedium, color = TextHigh)
                Text(stringResource(R.string.perm_intro), style = MaterialTheme.typography.bodyMedium, color = TextMid)

                // "tick" faz o Compose reler cada estado ao voltar.
                key(tick) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        PermissionRow(
                            Icons.Rounded.Notifications, Cyan,
                            stringResource(R.string.perm_notif_title), stringResource(R.string.perm_notif_desc), granted
                        ) {
                            val sp = context.getSharedPreferences("tv", Context.MODE_PRIVATE)
                            if (sp.getBoolean("asked_notifications", false)) {
                                // Ja negou uma vez: o Android nao pergunta de novo, vai para as configuracoes.
                                openScreen(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            } else {
                                sp.edit().putBoolean("asked_notifications", true).apply()
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }

                    val power = context.getSystemService(PowerManager::class.java)
                    val unrestricted = power?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                    PermissionRow(
                        Icons.Rounded.BatteryChargingFull, Mint,
                        stringResource(R.string.perm_battery_title), stringResource(R.string.perm_battery_desc), unrestricted
                    ) {
                        val ok = openScreen(
                            context,
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                        )
                        if (!ok) openScreen(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }

                    val canInstall = context.packageManager.canRequestPackageInstalls()
                    PermissionRow(
                        Icons.Rounded.SystemUpdate, Violet,
                        stringResource(R.string.perm_install_title), stringResource(R.string.perm_install_desc), canInstall
                    ) {
                        openScreen(context, Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                    }

                    if (!isTv) {
                        val tileOn = RemoteShortcuts.tileAdded(context)
                        PermissionRow(
                            Icons.Rounded.SettingsRemote, Amber,
                            stringResource(R.string.perm_tile_title),
                            stringResource(if (RemoteShortcuts.canRequestTile(context)) R.string.perm_tile_desc else R.string.remote_tile_manual),
                            tileOn,
                            showButton = RemoteShortcuts.canRequestTile(context)
                        ) {
                            RemoteShortcuts.requestTile(context) { tick++ }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                GlassButton(
                    stringResource(R.string.perm_continue), onDone, style = ButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.perm_later), style = MaterialTheme.typography.bodySmall, color = TextLow,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    color: Color,
    title: String,
    description: String,
    granted: Boolean,
    showButton: Boolean = true,
    onAllow: () -> Unit
) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(color, Indigo))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextHigh)
                Text(description, style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Check, null, tint = Mint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Pill(stringResource(R.string.perm_on), Mint)
            }
        } else if (showButton) {
            GlassButton(stringResource(R.string.perm_allow), onAllow, style = ButtonStyle.Primary, height = 44.dp, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Abre uma tela do Android. False = esse aparelho nao tem ela. */
private fun openScreen(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}
