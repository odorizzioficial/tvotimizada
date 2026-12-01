package com.odorizzioficial.tvotimizada.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.adb.LauncherItem
import com.odorizzioficial.tvotimizada.adb.Launchers
import com.odorizzioficial.tvotimizada.data.GithubApk
import com.odorizzioficial.tvotimizada.data.InstallState
import com.odorizzioficial.tvotimizada.data.UpdateInstaller
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet

@Composable
fun HomeScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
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
                Header(state, onOpenSettings)
                (state.conn as? ConnState.Lost)?.let { lost -> LostBanner(vm, lost.message) }
                state.update?.let { UpdateCard(vm, it.version, it.notes) }
                ConnectCard(vm, state)
                BackupCard(vm, state)
                InstallCard(vm, state)
                LauncherCard(vm, state)
                if (state.log.isNotEmpty()) LogCard(vm, state.log)
                Text(
                    stringResource(R.string.made_by),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = TextLow,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

/** Aviso laranja no topo quando a conexao com a TV cai. */
@Composable
private fun LostBanner(vm: MainViewModel, message: String) {
    GlassCard(tint = Amber) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LinkOff, null, tint = Amber)
            Spacer(Modifier.width(10.dp))
            Text(message, color = TextHigh, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        GlassButton(
            stringResource(R.string.reconnect), vm::reconnect,
            icon = Icons.Rounded.Link, style = ButtonStyle.Primary, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Header(state: UiState, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = TextHigh)
            Text(
                stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMid
            )
        }
        Spacer(Modifier.width(12.dp))
        // Engrenagem: idioma, atualizacoes, sobre, privacidade.
        Box {
            GlassIconButton(Icons.Rounded.Settings, stringResource(R.string.settings), onOpenSettings)
            if (state.update != null) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(12.dp).clip(RoundedCornerShape(50)).background(Amber)
                )
            }
        }
    }
}

// ---------------- Atualizacao ----------------

@Composable
fun UpdateCard(vm: MainViewModel, version: String, notes: String) {
    val context = LocalContext.current
    val install by UpdateInstaller.state.collectAsState()
    GlassCard(tint = Amber) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.update_available, version), style = MaterialTheme.typography.titleMedium, color = TextHigh, modifier = Modifier.weight(1f))
            Icon(
                Icons.Rounded.Close, stringResource(R.string.close), tint = TextMid,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.dismissUpdate() }.padding(6.dp)
            )
        }
        if (notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(notes.take(400), style = MaterialTheme.typography.bodySmall, color = TextMid)
        }
        Spacer(Modifier.height(14.dp))
        when (val s = install) {
            is InstallState.Downloading -> {
                val p = if (s.total > 0) s.downloaded.toFloat() / s.total else -1f
                TaskStatus(Task.Running(stringResource(R.string.update_downloading), p))
            }

            is InstallState.AwaitingConfirmation -> {
                if (s.shown) {
                    Text(stringResource(R.string.update_confirm), color = TextMid)
                } else {
                    GlassButton(stringResource(R.string.update_continue), { UpdateInstaller.resumeConfirmation(context) }, style = ButtonStyle.Primary)
                }
            }

            is InstallState.Failed -> {
                Notice(stringResource(R.string.update_failed, s.kind.name.lowercase()), Coral)
                Spacer(Modifier.height(10.dp))
                GlassButton(stringResource(R.string.try_again), { UpdateInstaller.reset(); vm.installUpdate() }, icon = Icons.Rounded.Refresh)
            }

            InstallState.Idle -> GlassButton(
                stringResource(R.string.update_now),
                onClick = {
                    if (UpdateInstaller.canInstall(context)) {
                        vm.installUpdate()
                    } else {
                        // Primeira vez: o Android pede para liberar "instalar apps desconhecidos".
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                },
                icon = Icons.Rounded.SystemUpdate,
                style = ButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------- 1. Conectar ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectCard(vm: MainViewModel, state: UiState) {
    var showHelp by rememberSaveable { mutableStateOf(false) }
    GlassCard {
        StepHeader(stringResource(R.string.step_n, 1), stringResource(R.string.connect_title), Icons.Rounded.Tv)
        Spacer(Modifier.height(14.dp))

        when (val c = state.conn) {
            is ConnState.Connected -> {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Mint.copy(alpha = 0.12f)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Mint)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.connected_to, c.info.title), color = TextHigh, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Android ${c.info.androidVersion} · ${c.info.host}:${c.info.port}" +
                                if (c.info.wireless) " · " + stringResource(R.string.via_wireless) else "",
                            color = TextMid, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassButton(stringResource(R.string.disconnect), vm::disconnect, icon = Icons.Rounded.LinkOff)
                return@GlassCard
            }

            ConnState.Connecting -> Notice(
                stringResource(R.string.connecting_hint),
                Amber
            )

            is ConnState.Error -> Notice(c.message, Coral)
            is ConnState.Lost -> Notice(c.message, Amber)
            ConnState.Disconnected -> Text(
                stringResource(R.string.connect_intro),
                color = TextMid, style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassTextField(
                value = state.host,
                onChange = vm::setHost,
                label = stringResource(R.string.tv_ip_hint),
                keyboard = KeyboardType.Uri,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            GlassTextField(
                value = state.port,
                onChange = vm::setPort,
                label = stringResource(R.string.port),
                keyboard = KeyboardType.Number,
                modifier = Modifier.width(96.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                stringResource(R.string.search_tv), vm::scan, icon = Icons.Rounded.Search,
                loading = state.scanning, modifier = Modifier.weight(1f)
            )
            GlassButton(
                stringResource(R.string.connect), { vm.connect() }, icon = Icons.Rounded.Link, style = ButtonStyle.Primary,
                loading = state.conn is ConnState.Connecting, enabled = !state.busy, modifier = Modifier.weight(1f)
            )
        }

        if (state.found.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.tvs_found), color = TextMid, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.found.forEach { tv ->
                    val label = tv.name?.let { "$it · ${tv.host}" } ?: tv.host
                    GlassButton(
                        if (tv.wirelessOnly) "$label · " + stringResource(R.string.via_wireless) else label,
                        { vm.connect(tv.host) }, icon = Icons.Rounded.Wifi, height = 44.dp
                    )
                }
            }
            if (state.found.any { it.wirelessOnly }) {
                Notice(stringResource(R.string.wireless_only_note), Amber)
            }
        } else if (state.scanDone && !state.scanning) {
            Notice(
                stringResource(R.string.no_tv_found),
                Amber
            )
        }

        PairingSection(vm, state)

        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showHelp = !showHelp }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.help_title), color = Cyan, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(if (showHelp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Cyan)
        }
        AnimatedVisibility(showHelp) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HelpLine("1", stringResource(R.string.help_1))
                HelpLine("2", stringResource(R.string.help_2))
                HelpLine("3", stringResource(R.string.help_3))
                HelpLine("4", stringResource(R.string.help_4))
                HelpLine("5", stringResource(R.string.help_5))
            }
        }
    }
}

/**
 * "Minha TV so tem Depuracao sem fio": pareamento com o codigo de 6 digitos que a
 * TV mostra. So precisa uma vez; depois o app conecta sozinho.
 */
@Composable
private fun PairingSection(vm: MainViewModel, state: UiState) {
    val form = state.pairing
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.togglePairing() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.wireless_toggle), color = Cyan, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(if (form.open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Cyan)
    }
    AnimatedVisibility(form.open) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HelpLine("1", stringResource(R.string.wireless_help_1))
                HelpLine("2", stringResource(R.string.wireless_help_2))
                HelpLine("3", stringResource(R.string.wireless_help_3))
            }
            GlassTextField(
                value = form.host, onChange = { vm.updatePairing(form.copy(host = it.trim())) },
                label = stringResource(R.string.tv_ip_hint), keyboard = KeyboardType.Uri, modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassTextField(
                    value = form.code, onChange = { vm.updatePairing(form.copy(code = it.filter(Char::isDigit).take(6))) },
                    label = stringResource(R.string.pair_code), keyboard = KeyboardType.Number, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                GlassTextField(
                    value = form.pairPort, onChange = { vm.updatePairing(form.copy(pairPort = it.filter(Char::isDigit).take(5))) },
                    label = stringResource(R.string.pair_port), keyboard = KeyboardType.Number, modifier = Modifier.weight(1f)
                )
            }
            GlassTextField(
                value = form.connectPort, onChange = { vm.updatePairing(form.copy(connectPort = it.filter(Char::isDigit).take(5))) },
                label = stringResource(R.string.connect_port_optional), keyboard = KeyboardType.Number, modifier = Modifier.fillMaxWidth()
            )
            GlassButton(
                stringResource(R.string.pair_and_connect), vm::pairAndConnect, icon = Icons.Rounded.Link,
                style = ButtonStyle.Primary, enabled = !state.busy, loading = state.conn is ConnState.Connecting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HelpLine(n: String, text: String) {
    Row {
        Text("$n.", color = Cyan, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(22.dp))
        Text(text, color = TextMid, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------- Backup ----------------

@Composable
private fun BackupCard(vm: MainViewModel, state: UiState) {
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }
    var confirmNew by remember { mutableStateOf(false) }
    var noFiles by remember { mutableStateOf(false) }

    GlassCard {
        StepHeader(stringResource(R.string.safety), stringResource(R.string.backup_title), Icons.Rounded.Shield)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.backup_intro),
            color = TextMid, style = MaterialTheme.typography.bodyMedium
        )

        val backup = state.backup
        if (state.connected == null) {
            Notice(stringResource(R.string.backup_auto_note), Cyan)
            return@GlassCard
        }

        if (backup != null) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Mint.copy(alpha = 0.12f)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Mint)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_from, vm.formatDate(backup.createdAt)), color = TextHigh, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.backup_summary, backup.title, backup.installed.size, backup.disabled.size),
                        color = TextMid, style = MaterialTheme.typography.bodySmall
                    )
                    state.backupSavedTo?.let { folder ->
                        Text(stringResource(R.string.backup_saved_phone, folder), color = TextMid, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            var folderFailed by remember { mutableStateOf(false) }
            GlassButton(
                stringResource(R.string.open_backup_folder), { folderFailed = !vm.openBackupFolder() },
                icon = Icons.Rounded.FolderOpen, height = 46.dp, modifier = Modifier.fillMaxWidth()
            )
            if (folderFailed) Notice(stringResource(R.string.no_folder_app, vm.backupFolderPath()), Amber)
        }

        val plan = state.plan
        if (plan != null) {
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.plan_title), color = TextHigh, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PlanLine(stringResource(R.string.plan_remove_profiles), plan.removeUsers.map { (id, name) -> "$name (#$id)" }) { it }
                PlanLine(stringResource(R.string.plan_reenable), plan.reEnable)
                PlanLine(stringResource(R.string.plan_reinstall), plan.reinstall)
                PlanLine(stringResource(R.string.plan_redisable), plan.reDisable)
                if (plan.settings.isNotEmpty()) {
                    PlanLine(stringResource(R.string.plan_settings), plan.settings.map { it.key }) { it }
                }
                plan.home?.let {
                    Text(stringResource(R.string.plan_home, Launchers.labelFor(it.substringBefore('/'))), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                }
                if (plan.isEmpty) {
                    Text(stringResource(R.string.plan_nothing), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (plan.installedAfter.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .clickable { vm.setUninstallInstalledAfter(!state.uninstallInstalledAfter) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.uninstallInstalledAfter,
                        onCheckedChange = vm::setUninstallInstalledAfter,
                        colors = CheckboxDefaults.colors(checkedColor = Coral, uncheckedColor = TextMid)
                    )
                    Column {
                        Text(
                            stringResource(R.string.plan_uninstall_after, plan.installedAfter.size),
                            color = TextHigh, style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            plan.installedAfter.take(6).joinToString { Launchers.labelFor(it) } +
                                if (plan.installedAfter.size > 6) "..." else "",
                            color = TextLow, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(stringResource(R.string.cancel), vm::cancelRestore, enabled = !state.busy, modifier = Modifier.weight(1f))
                GlassButton(
                    stringResource(R.string.restore_now), vm::applyRestore, icon = Icons.Rounded.SettingsBackupRestore,
                    style = ButtonStyle.Danger, enabled = !state.busy && (!plan.isEmpty || state.uninstallInstalledAfter),
                    loading = state.backupTask is Task.Running, modifier = Modifier.weight(1f)
                )
            }
        } else if (backup != null) {
            Spacer(Modifier.height(14.dp))
            GlassButton(
                stringResource(R.string.restore_as_was), vm::prepareRestore, icon = Icons.Rounded.SettingsBackupRestore,
                style = ButtonStyle.Primary, enabled = !state.busy, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    stringResource(R.string.export_backup), {
                        try { exporter.launch(vm.backupFileName()) } catch (ignored: ActivityNotFoundException) { noFiles = true }
                    },
                    icon = Icons.Rounded.FileDownload, enabled = !state.busy, height = 46.dp, modifier = Modifier.weight(1f)
                )
                GlassButton(
                    stringResource(R.string.import_backup), {
                        try { importer.launch(arrayOf("application/json", "*/*")) } catch (ignored: ActivityNotFoundException) { noFiles = true }
                    },
                    icon = Icons.Rounded.FileUpload, enabled = !state.busy, height = 46.dp, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(
                stringResource(R.string.new_backup), { confirmNew = true }, icon = Icons.Rounded.Backup,
                enabled = !state.busy, height = 46.dp, modifier = Modifier.fillMaxWidth()
            )
            if (noFiles) Notice(stringResource(R.string.no_file_manager), Amber)
        }

        TaskStatus(state.backupTask)
    }

    if (confirmNew) {
        AlertDialog(
            onDismissRequest = { confirmNew = false },
            title = { Text(stringResource(R.string.replace_backup_title)) },
            text = {
                Text(stringResource(R.string.replace_backup_text))
            },
            confirmButton = {
                TextButton(onClick = { confirmNew = false; vm.newBackup() }) { Text(stringResource(R.string.replace)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmNew = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun PlanLine(title: String, packages: List<String>, label: (String) -> String = { Launchers.labelFor(it) }) {
    if (packages.isEmpty()) return
    Column {
        Text("• $title: ${packages.size}", color = TextHigh, style = MaterialTheme.typography.bodyMedium)
        Text(
            packages.take(5).joinToString { label(it) } + if (packages.size > 5) "..." else "",
            color = TextLow, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

// ---------------- 2. Instalar APK ----------------

@Composable
private fun InstallCard(vm: MainViewModel, state: UiState) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickApk(uri)
    }
    var pickerMissing by remember { mutableStateOf(false) }

    GlassCard {
        StepHeader(stringResource(R.string.step_n, 2), stringResource(R.string.install_title), Icons.Rounded.InstallMobile)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.install_intro),
            color = TextMid, style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(14.dp))

        val apk = state.apk
        if (apk == null) {
            GlassButton(
                stringResource(R.string.choose_apk),
                onClick = {
                    try {
                        picker.launch(arrayOf("*/*"))
                    } catch (ignored: ActivityNotFoundException) {
                        pickerMissing = true
                    }
                },
                icon = Icons.Rounded.FolderOpen,
                modifier = Modifier.fillMaxWidth()
            )
            if (pickerMissing) Notice(stringResource(R.string.no_picker), Amber)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassTextField(
                    value = state.apkUrl,
                    onChange = vm::setApkUrl,
                    label = stringResource(R.string.paste_link),
                    keyboard = KeyboardType.Uri,
                    placeholderOnly = true,
                    trailing = if (state.apkUrl.isEmpty()) null else {
                        {
                            Icon(
                                Icons.Rounded.Close, stringResource(R.string.clear_field), tint = TextMid,
                                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.clearApkUrl() }.padding(6.dp)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).height(56.dp)
                )
                Spacer(Modifier.width(10.dp))
                GlassButton(
                    stringResource(R.string.use), vm::useUrl, icon = Icons.Rounded.Link,
                    enabled = state.apkUrl.isNotBlank(), height = 56.dp
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(apk.name, color = TextHigh, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(
                        when {
                            apk.url != null && GithubApk.isRepoLink(apk.url) -> stringResource(R.string.github_link_hint)
                            apk.url != null -> stringResource(R.string.from_link)
                            apk.isBundle && apk.sizeBytes > 0 -> stringResource(R.string.split_apk_size, formatSize(apk.sizeBytes))
                            apk.isBundle -> stringResource(R.string.split_apk)
                            apk.sizeBytes > 0 -> formatSize(apk.sizeBytes)
                            else -> stringResource(R.string.phone_file)
                        },
                        color = TextMid, style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    Icons.Rounded.Close, stringResource(R.string.change), tint = TextMid,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(enabled = state.install !is Task.Running) { vm.clearApk() }.padding(6.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            GlassButton(
                if (state.connected == null) stringResource(R.string.connect_first) else stringResource(R.string.install_on_tv),
                vm::installOnTv,
                icon = Icons.Rounded.InstallMobile,
                style = ButtonStyle.Primary,
                enabled = state.connected != null && !state.busy,
                loading = state.install is Task.Running,
                modifier = Modifier.fillMaxWidth()
            )
        }
        TaskStatus(state.install)
        val installed = state.lastInstalled
        if (installed != null && state.install is Task.Done && state.connected != null) {
            Spacer(Modifier.height(10.dp))
            GlassButton(
                stringResource(R.string.open_on_tv, installed.second), vm::openOnTv,
                icon = Icons.Rounded.Tv, enabled = !state.busy, height = 46.dp, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------- 3. Tela inicial ----------------

@Composable
private fun LauncherCard(vm: MainViewModel, state: UiState) {
    GlassCard {
        StepHeader(stringResource(R.string.step_n, 3), stringResource(R.string.launcher_title), Icons.Rounded.Home)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.launcher_intro),
            color = TextMid, style = MaterialTheme.typography.bodyMedium
        )

        if (state.connected == null) {
            Notice(stringResource(R.string.launcher_connect_first), Amber)
            return@GlassCard
        }

        val items = state.launchers
        if (items != null) {
            Spacer(Modifier.height(14.dp))
            if (items.any { it.packageName == Launchers.FIRE_TV }) {
                Notice(stringResource(R.string.fire_tv_note), Amber)
                Spacer(Modifier.height(10.dp))
            }
            if (items.none { it.kind == LauncherItem.Kind.NEW }) {
                Notice(stringResource(R.string.no_new_launcher), Amber)
                Spacer(Modifier.height(10.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Apps do sistema (Configuracoes, Setup) nao podem ser trocados: ficam fora da lista.
                items.filter { it.kind != LauncherItem.Kind.SYSTEM }.forEach { item -> LauncherRow(vm, item, state.busy) }
            }
        }

        TaskStatus(state.launcherTask)

        Spacer(Modifier.height(16.dp))
        GlassButton(
            stringResource(R.string.original_home), vm::restore, icon = Icons.Rounded.Restore,
            style = ButtonStyle.Danger, enabled = !state.busy, modifier = Modifier.fillMaxWidth()
        )
        Text(
            stringResource(R.string.original_home_desc), color = TextLow, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp)
        )
        Spacer(Modifier.height(12.dp))
        GlassButton(
            stringResource(R.string.refresh_list), vm::refreshLaunchers, icon = Icons.Rounded.Refresh,
            enabled = !state.busy, height = 46.dp, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        GlassButton(
            stringResource(R.string.reboot_tv), vm::rebootTv, icon = Icons.Rounded.RestartAlt,
            enabled = !state.busy, height = 46.dp, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LauncherRow(vm: MainViewModel, item: LauncherItem, busy: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.07f)).padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.label, color = TextHigh, style = MaterialTheme.typography.titleMedium)
                Text(item.packageName, color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            when (item.kind) {
                LauncherItem.Kind.STOCK -> Pill(stringResource(R.string.kind_original), Amber)
                LauncherItem.Kind.NEW -> Pill(stringResource(R.string.kind_new), Cyan)
                LauncherItem.Kind.SYSTEM -> Pill(stringResource(R.string.kind_system), TextMid)
            }
            Spacer(Modifier.width(6.dp))
            Pill(if (item.enabled) stringResource(R.string.state_enabled) else stringResource(R.string.state_disabled), if (item.enabled) Mint else Coral)
        }
        when (item.kind) {
            LauncherItem.Kind.NEW -> if (item.enabled) {
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    stringResource(R.string.use_as_home), { vm.makeHome(item) },
                    icon = Icons.Rounded.Home, style = ButtonStyle.Primary, enabled = !busy,
                    height = 46.dp, modifier = Modifier.fillMaxWidth()
                )
            }

            LauncherItem.Kind.STOCK -> {
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    if (item.enabled) stringResource(R.string.disable) else stringResource(R.string.enable_again), { vm.toggle(item) },
                    icon = if (item.enabled) Icons.Rounded.LinkOff else Icons.Rounded.Restore,
                    enabled = !busy, height = 44.dp, modifier = Modifier.fillMaxWidth()
                )
            }

            LauncherItem.Kind.SYSTEM -> Unit
        }
    }
}

// ---------------- Registro ----------------

@Composable
private fun LogCard(vm: MainViewModel, lines: List<String>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val copiedText = stringResource(R.string.copied)
    val shareTitle = stringResource(R.string.share_title)
    GlassCard {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Terminal, null, tint = Cyan)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.commands_run), color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = TextMid)
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.report_hint), color = TextMid, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                stringResource(R.string.copy),
                {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("TV Otimizada", vm.buildReport()))
                    Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                },
                icon = Icons.Rounded.ContentCopy, height = 46.dp, modifier = Modifier.weight(1f)
            )
            GlassButton(
                stringResource(R.string.send_to_claude),
                { shareReport(context, vm.buildReport(), shareTitle) },
                icon = Icons.Rounded.Send, style = ButtonStyle.Primary, height = 46.dp, modifier = Modifier.weight(1f)
            )
        }
        AnimatedVisibility(expanded) {
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.35f)).padding(12.dp)
            ) {
                lines.takeLast(40).forEach {
                    Text(
                        "$ $it", color = if (it.startsWith("⚠")) Coral else TextMid,
                        fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

/**
 * Abre o app do Claude com o relatorio pronto para enviar. Se o Claude nao
 * estiver instalado, mostra a lista normal de compartilhar.
 */
private fun shareReport(context: Context, text: String, title: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent(send).setPackage("com.anthropic.claude").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (notInstalled: ActivityNotFoundException) {
        runCatching {
            context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

// ---------------- Apoio ----------------

@Composable
private fun GlassTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    modifier: Modifier = Modifier,
    /** Texto de dica dentro do campo (sem rotulo em cima), para alinhar com um botao ao lado. */
    placeholderOnly: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = if (placeholderOnly) null else ({ Text(label, maxLines = 1) }),
        placeholder = if (placeholderOnly) ({ Text(label, maxLines = 1, color = TextMid) }) else null,
        trailingIcon = trailing,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextHigh,
            unfocusedTextColor = TextHigh,
            focusedContainerColor = Color.White.copy(alpha = 0.10f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
            focusedBorderColor = Cyan,
            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
            focusedLabelColor = Cyan,
            unfocusedLabelColor = TextMid,
            cursorColor = Cyan
        ),
        modifier = modifier
    )
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1) String.format(java.util.Locale.US, "%.1f MB", mb) else "${bytes / 1024} KB"
}
