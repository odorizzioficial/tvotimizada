package com.odorizzioficial.tvotimizada.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextMid

/**
 * Aba Restaurar: tudo para voltar a TV como estava, num lugar so. Backup
 * automatico, tela inicial de fabrica, apps desativados, telas iniciais
 * instaladas e ferramentas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestoreTab(vm: MainViewModel, state: UiState) {
    var confirmHome by remember { mutableStateOf(false) }
    var confirmApps by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 4.dp, bottom = NavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        (state.conn as? ConnState.Lost)?.let { lost -> LostBanner(vm, lost.message) }

        // Resumo: como a TV esta agora.
        GlassCard(tint = Cyan) {
            StepHeader("", stringResource(R.string.restore_title), Icons.Rounded.SettingsBackupRestore)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.restore_intro), color = TextMid, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    if (state.backup != null) stringResource(R.string.restore_chip_backup_ok) else stringResource(R.string.restore_chip_backup_wait),
                    if (state.backup != null) Mint else Amber
                )
                Pill(stringResource(R.string.restore_chip_apps, state.clean.cleanedCount), if (state.clean.cleanedCount > 0) Amber else Mint)
            }
        }

        // 1. Backup (automatico).
        SectionLabel(stringResource(R.string.section_backup))
        BackupCard(vm, state)

        // 2. Voltar ao padrao de fabrica.
        SectionLabel(stringResource(R.string.section_factory))
        GlassCard(tint = Amber) {
            StepHeader("", stringResource(R.string.layouts_restore_title), Icons.Rounded.Restore)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.original_home_desc), color = TextMid, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            GlassButton(
                stringResource(R.string.original_home), { confirmHome = true }, icon = Icons.Rounded.Restore,
                style = ButtonStyle.Danger, enabled = !state.busy && state.connected != null, modifier = Modifier.fillMaxWidth()
            )
            TaskStatus(state.launcherTask)
        }

        // 3. Apps desativados pelo app.
        GlassCard(tint = Mint) {
            StepHeader("", stringResource(R.string.restore_apps_title), Icons.Rounded.Apps)
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.clean.cleanedCount > 0) stringResource(R.string.restore_apps_desc, state.clean.cleanedCount)
                else stringResource(R.string.restore_apps_none),
                color = TextMid, style = MaterialTheme.typography.bodySmall
            )
            if (state.clean.cleanedCount > 0) {
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    stringResource(R.string.clean_undo, state.clean.cleanedCount), { confirmApps = true }, icon = Icons.Rounded.Restore,
                    style = ButtonStyle.Primary, enabled = !state.busy && state.connected != null, modifier = Modifier.fillMaxWidth()
                )
            }
            TaskStatus(state.clean.task)
        }

        // 4. Telas iniciais instaladas.
        SectionLabel(stringResource(R.string.section_homes))
        LauncherCard(vm, state)

        // 5. Ferramentas e comandos.
        SectionLabel(stringResource(R.string.section_tools))
        ToolsCard(vm, state)
        LogCard(vm, state.log)
    }

    if (confirmHome) {
        AlertDialog(
            onDismissRequest = { confirmHome = false },
            title = { Text(stringResource(R.string.original_home)) },
            text = { Text(stringResource(R.string.layouts_restore_confirm)) },
            confirmButton = { TextButton(onClick = { confirmHome = false; vm.restore() }) { Text(stringResource(R.string.layouts_restore_yes)) } },
            dismissButton = { TextButton(onClick = { confirmHome = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (confirmApps) {
        AlertDialog(
            onDismissRequest = { confirmApps = false },
            title = { Text(stringResource(R.string.restore_apps_title)) },
            text = { Text(stringResource(R.string.restore_apps_confirm, state.clean.cleanedCount)) },
            confirmButton = { TextButton(onClick = { confirmApps = false; vm.undoClean() }) { Text(stringResource(R.string.app_enable)) } },
            dismissButton = { TextButton(onClick = { confirmApps = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

/** Titulo pequeno que separa os blocos da aba. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = TextMid,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp)
    )
}
