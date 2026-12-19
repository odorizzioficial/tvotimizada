package com.odorizzioficial.tvotimizada.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.data.LocaleHelper
import com.odorizzioficial.tvotimizada.data.RemoteShortcuts
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsRemote
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid

/** Engrenagem: idioma, atualizacoes, sobre e privacidade. */
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onLanguageChanged: (String) -> Unit
) {
    val state by vm.state.collectAsState()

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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(Icons.Rounded.ArrowBack, stringResource(R.string.back), onBack)
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium, color = TextHigh)
                }

                // Menus que abrem ao tocar: so um aberto por vez, para ficar limpo.
                var open by rememberSaveable { mutableStateOf("") }
                fun toggle(id: String) { open = if (open == id) "" else id }

                MenuCard(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.language),
                    subtitle = languageName(LocaleHelper.get(LocalContext.current)),
                    expanded = open == "language",
                    onToggle = { toggle("language") }
                ) { LanguageOptions(onLanguageChanged) }

                MenuCard(
                    icon = Icons.Rounded.SettingsRemote,
                    title = stringResource(R.string.remote_settings_title),
                    subtitle = stringResource(R.string.remote_settings_sub),
                    expanded = open == "remote",
                    onToggle = { toggle("remote") }
                ) { RemoteShortcutOptions() }

                MenuCard(
                    icon = Icons.Rounded.Security,
                    title = stringResource(R.string.perm_title),
                    subtitle = stringResource(R.string.perm_settings_sub),
                    expanded = false,
                    onToggle = onOpenPermissions
                ) { }

                MenuCard(
                    icon = Icons.Rounded.SystemUpdate,
                    title = stringResource(R.string.updates),
                    subtitle = state.update?.let { stringResource(R.string.update_available, it.version) }
                        ?: stringResource(R.string.installed_version, state.installedVersion.ifBlank { "-" }),
                    highlight = state.update != null,
                    expanded = open == "updates",
                    onToggle = { toggle("updates") }
                ) { UpdatesContent(vm, state) }

                MenuCard(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.about),
                    subtitle = stringResource(R.string.about_subtitle),
                    expanded = open == "about",
                    onToggle = { toggle("about") }
                ) { AboutContent(state.installedVersion) }
            }
        }
    }
}

/** Controle: bloco na central de blocos e atalho na tela inicial. */
@Composable
private fun RemoteShortcutOptions() {
    val context = LocalContext.current
    var tileAdded by remember { mutableStateOf(RemoteShortcuts.tileAdded(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    val tileOk = stringResource(R.string.remote_tile_added)
    val tileNo = stringResource(R.string.remote_tile_failed)
    val pinOk = stringResource(R.string.remote_pin_done)
    val pinNo = stringResource(R.string.remote_pin_failed)

    Text(stringResource(R.string.remote_settings_desc), color = TextMid, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    if (RemoteShortcuts.isTv(context)) {
        Text(stringResource(R.string.remote_settings_tv), color = TextLow, style = MaterialTheme.typography.bodySmall)
        return
    }
    if (RemoteShortcuts.canRequestTile(context)) {
        GlassButton(
            stringResource(if (tileAdded) R.string.remote_tile_again else R.string.remote_tile_add),
            {
                RemoteShortcuts.requestTile(context) { ok ->
                    tileAdded = ok
                    message = if (ok) tileOk else tileNo
                }
            },
            icon = Icons.Rounded.SettingsRemote, style = ButtonStyle.Primary, modifier = Modifier.fillMaxWidth()
        )
    } else {
        Text(stringResource(R.string.remote_tile_manual), color = TextMid, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(10.dp))
    GlassButton(
        stringResource(R.string.remote_pin_add),
        { message = if (RemoteShortcuts.pinShortcut(context)) pinOk else pinNo },
        icon = Icons.Rounded.AddToHomeScreen, modifier = Modifier.fillMaxWidth()
    )
    message?.let {
        Spacer(Modifier.height(10.dp))
        Text(it, color = Mint, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(10.dp))
    Text(stringResource(R.string.remote_settings_bg), color = TextLow, style = MaterialTheme.typography.bodySmall)
}

/** Cartao que abre e fecha ao tocar (com o controle da TV tambem). */
@Composable
private fun MenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    highlight: Boolean = false,
    content: @Composable () -> Unit
) {
    GlassCard(tint = if (highlight) Amber else Color.White) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onToggle).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Indigo, Cyan))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextHigh)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (highlight) Amber else TextMid)
            }
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = TextMid)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 14.dp)) { content() }
        }
    }
}

@Composable
private fun languageName(tag: String): String = when (tag) {
    LocaleHelper.AUTO -> stringResource(R.string.language_auto)
    "pt-BR" -> "Português (Brasil)"
    "en" -> "English"
    "es" -> "Español"
    else -> tag
}

// ---------------- Idioma ----------------

@Composable
private fun LanguageOptions(onLanguageChanged: (String) -> Unit) {
    val context = LocalContext.current
    val current = remember { LocaleHelper.get(context) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Nome de cada idioma escrito nele mesmo, para achar mesmo sem entender o atual.
        LocaleHelper.SUPPORTED.forEach { tag ->
            OptionRow(languageName(tag), selected = tag == current) {
                if (tag != current) onLanguageChanged(tag)
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Cyan.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Cyan.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.15f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextHigh, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(50))
                .border(2.dp, if (selected) Cyan else TextLow, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(Cyan))
        }
    }
}

// ---------------- Atualizacoes ----------------

@Composable
private fun UpdatesContent(vm: MainViewModel, state: UiState) {
    Text(stringResource(R.string.installed_version, state.installedVersion.ifBlank { "-" }), color = TextHigh, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(6.dp))
    Text(stringResource(R.string.update_auto_note), color = TextMid, style = MaterialTheme.typography.bodySmall)
    when (val s = state.updateStatus) {
        UpdateStatus.UpToDate -> Notice(stringResource(R.string.update_uptodate), Mint)
        is UpdateStatus.Failed -> Notice(s.message, Coral)
        else -> Unit
    }
    Spacer(Modifier.height(14.dp))
    val info = state.update
    if (info != null) {
        UpdateCard(vm, info.version, info.notes)
    } else {
        GlassButton(
            if (state.updateStatus == UpdateStatus.Checking) stringResource(R.string.update_checking) else stringResource(R.string.check_update),
            vm::checkForUpdate,
            icon = Icons.Rounded.SystemUpdate,
            style = ButtonStyle.Primary,
            loading = state.updateStatus == UpdateStatus.Checking,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------- Sobre ----------------

@Composable
private fun AboutContent(version: String) {
    val context = LocalContext.current
    fun open(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    var privacyOpen by rememberSaveable { mutableStateOf(false) }

    Text("${stringResource(R.string.app_name)} v$version", color = TextHigh, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(6.dp))
    Text(stringResource(R.string.about_text), color = TextMid, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(10.dp))
    Text(stringResource(R.string.made_by_full), color = TextHigh, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    GlassButton(
        stringResource(R.string.youtube_channel), { open("https://www.youtube.com/@odorizzioficial") },
        icon = Icons.Rounded.PlayCircle, style = ButtonStyle.YouTube, modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    GlassButton(
        stringResource(R.string.project_github), { open("https://github.com/odorizzioficial/tvotimizada") },
        icon = Icons.Rounded.Code, height = 46.dp, modifier = Modifier.fillMaxWidth()
    )

    // Privacidade e seguranca: abre ao tocar.
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .clickable { privacyOpen = !privacyOpen }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Mint)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.privacy), color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(if (privacyOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = TextMid)
    }
    AnimatedVisibility(privacyOpen) {
        Column(Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    R.string.privacy_1, R.string.privacy_2, R.string.privacy_3, R.string.privacy_4,
                    R.string.privacy_5, R.string.privacy_6
                ).forEach { id -> Bullet(stringResource(id), Mint) }
                Bullet(stringResource(R.string.privacy_7), Amber)
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.permissions_title), color = TextHigh, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.permissions_text), color = TextMid, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.open_source), color = TextLow, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Bullet(text: String, color: Color) {
    Row {
        Box(Modifier.padding(top = 7.dp).size(8.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.width(12.dp))
        Text(text, color = TextMid, style = MaterialTheme.typography.bodyMedium)
    }
}
