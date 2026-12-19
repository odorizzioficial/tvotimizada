package com.odorizzioficial.tvotimizada.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.adb.AppLabels
import com.odorizzioficial.tvotimizada.adb.TvApp
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid

private enum class AppFilter { MINE, SYSTEM, DISABLED, ALL }

/** Aba Apps: todos os apps da TV, com abrir, parar, desinstalar e desativar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsTab(vm: MainViewModel, state: UiState) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    var showInstall by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<TvApp, AppAction>?>(null) }

    val apps = state.apps.orEmpty()
    val shown = apps.filter { app ->
        when (filter) {
            AppFilter.MINE -> !app.system
            AppFilter.SYSTEM -> app.system
            AppFilter.DISABLED -> !app.enabled
            AppFilter.ALL -> true
        }
    }.filter { app ->
        query.isBlank() || app.label.contains(query, true) || app.pkg.contains(query, true)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = NavSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Instalar app novo (APK do celular ou link).
        item {
            val installing = state.apk != null || state.install !is Task.Idle
            if (showInstall || installing) {
                InstallCard(vm, state)
                if (!installing) {
                    Text(
                        stringResource(R.string.close), color = Cyan, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { showInstall = false }.padding(10.dp)
                    )
                }
            } else {
                GlassButton(
                    stringResource(R.string.install_new_app), { showInstall = true }, icon = Icons.Rounded.Add,
                    style = ButtonStyle.Primary, modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.apps_title), color = TextHigh, style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (state.apps == null || state.appsLoading) stringResource(R.string.apps_loading)
                            else stringResource(R.string.apps_count, apps.count { !it.system }, apps.count { it.system }),
                            color = TextMid, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (state.appsLoading) {
                        CircularProgressIndicator(Modifier.size(26.dp), color = Cyan, strokeWidth = 2.dp)
                    } else {
                        GlassIconButton(Icons.Rounded.Refresh, stringResource(R.string.refresh_list)) { vm.loadApps() }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassTextField(
                    value = query, onChange = { query = it }, label = stringResource(R.string.apps_search),
                    keyboard = KeyboardType.Text, placeholderOnly = true,
                    trailing = {
                        if (query.isEmpty()) Icon(Icons.Rounded.Search, null, tint = TextMid)
                        else Icon(
                            Icons.Rounded.Close, stringResource(R.string.clear_field), tint = TextMid,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { query = "" }.padding(6.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(stringResource(R.string.apps_filter_mine), filter == AppFilter.MINE) { filter = AppFilter.MINE }
                    FilterChip(stringResource(R.string.apps_filter_system), filter == AppFilter.SYSTEM) { filter = AppFilter.SYSTEM }
                    FilterChip(stringResource(R.string.apps_filter_disabled), filter == AppFilter.DISABLED) { filter = AppFilter.DISABLED }
                    FilterChip(stringResource(R.string.apps_filter_all), filter == AppFilter.ALL) { filter = AppFilter.ALL }
                }
                TaskStatus(state.appsTask)
                if (filter == AppFilter.SYSTEM) Notice(stringResource(R.string.apps_system_note), Amber)
            }
        }
        if (state.apps != null && shown.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.apps_none), color = TextMid, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        items(shown, key = { it.pkg }) { app ->
            AppRow(
                app = app,
                open = expanded == app.pkg,
                busy = state.busy,
                onToggle = { expanded = if (expanded == app.pkg) null else app.pkg },
                onAction = { action ->
                    if (action == AppAction.UNINSTALL || action == AppAction.DISABLE) confirm = app to action
                    else vm.appAction(app, action)
                }
            )
        }
    }

    confirm?.let { (app, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = {
                Text(stringResource(if (action == AppAction.UNINSTALL) R.string.app_uninstall_title else R.string.app_disable_title, app.label))
            },
            text = {
                Text(stringResource(if (action == AppAction.UNINSTALL) R.string.app_uninstall_text else R.string.app_disable_text))
            },
            confirmButton = {
                TextButton(onClick = { confirm = null; vm.appAction(app, action) }) {
                    Text(stringResource(if (action == AppAction.UNINSTALL) R.string.app_uninstall else R.string.app_disable))
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Cyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Cyan else Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected) Color.White else TextMid,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
    )
}

/** Icone redondo com as iniciais do app, na cor da marca. */
@Composable
internal fun AppAvatar(pkg: String, label: String, size: Int = 44) {
    val color = AppLabels.color(pkg)
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.32f).dp)).background(color.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Text(AppLabels.initials(label), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.36f).sp)
    }
}

@Composable
private fun AppRow(app: TvApp, open: Boolean, busy: Boolean, onToggle: () -> Unit, onAction: (AppAction) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (open) 0.11f else 0.06f))
            .border(1.dp, Color.White.copy(alpha = if (open) 0.25f else 0.10f), RoundedCornerShape(20.dp))
            .clickable { onToggle() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppAvatar(app.pkg, app.label)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, color = if (app.enabled) TextHigh else TextMid, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.pkg, color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!app.enabled) {
                Spacer(Modifier.width(6.dp))
                Pill(stringResource(R.string.state_disabled), Coral)
            } else if (app.protected) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Lock, stringResource(R.string.app_protected), tint = TextLow, modifier = Modifier.size(18.dp))
            }
        }
        AnimatedVisibility(open) {
            Column {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (app.enabled) {
                        GlassButton(
                            stringResource(R.string.app_open), { onAction(AppAction.OPEN) }, icon = Icons.Rounded.PlayArrow,
                            style = ButtonStyle.Primary, height = 44.dp, enabled = !busy, modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            stringResource(R.string.app_stop), { onAction(AppAction.STOP) }, icon = Icons.Rounded.Stop,
                            height = 44.dp, enabled = !busy, modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                when {
                    !app.enabled -> GlassButton(
                        stringResource(R.string.app_enable), { onAction(AppAction.ENABLE) }, icon = Icons.Rounded.Restore,
                        height = 44.dp, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    )
                    !app.system -> GlassButton(
                        stringResource(R.string.app_uninstall), { onAction(AppAction.UNINSTALL) }, icon = Icons.Rounded.Delete,
                        style = ButtonStyle.Danger, height = 44.dp, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    )
                    app.protected -> Text(
                        stringResource(R.string.app_protected_desc), color = TextLow, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    else -> GlassButton(
                        stringResource(R.string.app_disable), { onAction(AppAction.DISABLE) }, icon = Icons.Rounded.Block,
                        style = ButtonStyle.Danger, height = 44.dp, enabled = !busy, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
