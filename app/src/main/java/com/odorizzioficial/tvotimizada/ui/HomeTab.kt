package com.odorizzioficial.tvotimizada.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.adb.TvStatsReader
import com.odorizzioficial.tvotimizada.adb.CleanCandidate
import com.odorizzioficial.tvotimizada.adb.CleanGroup
import com.odorizzioficial.tvotimizada.adb.TvInfo
import com.odorizzioficial.tvotimizada.adb.TvStats
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet
import java.util.Locale

/** Aba Inicio: a TV, os numeros dela e o Modo Limpar. */
@Composable
fun HomeTab(vm: MainViewModel, state: UiState) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 4.dp, bottom = NavSpace),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        (state.conn as? ConnState.Lost)?.let { lost -> LostBanner(vm, lost.message) }
        state.connected?.let { TvHeaderCard(it, state.stats) }
        state.update?.let { UpdateCard(vm, it.version, it.notes) }
        StatsGrid(vm, state.stats)
        QuickActions(vm, state)
    }
}

// ---------------- A TV ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvHeaderCard(info: TvInfo, stats: TvStats?) {
    // O IP comeca escondido toda vez que o app abre.
    var showIp by remember { mutableStateOf(false) }
    GlassCard(tint = Indigo) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Indigo, Cyan))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Tv, null, tint = Color.White, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(info.title, color = TextHigh, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        info.brandModel.takeIf { it != info.title },
                        info.androidVersion.takeIf { it.isNotBlank() }?.let { "Android $it" }
                    ).joinToString(" · "),
                    color = TextMid, style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.22f))
                .clickable { showIp = !showIp }.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.ip_label), color = TextMid, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(10.dp))
            Text(
                if (showIp) "${info.host}:${info.port}" else "•••.•••.•.•••",
                color = TextHigh, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (showIp) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                stringResource(if (showIp) R.string.hide_ip else R.string.show_ip), tint = Cyan
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(
                when {
                    info.wireless -> stringResource(R.string.via_wireless)
                    stats?.network == "ethernet" -> stringResource(R.string.net_ethernet)
                    else -> stringResource(R.string.net_wifi)
                },
                Mint
            )
            if (stats != null && stats.uptimeSeconds > 0) Pill(stringResource(R.string.on_for, formatUptime(stats.uptimeSeconds)), Cyan)
            if (stats != null && stats.resolution.isNotBlank()) {
                val name = TvStatsReader.resolutionName(stats.resolution)
                Pill(stats.resolution.replace("x", " × ") + (name?.let { " · $it" } ?: ""), Violet)
            }
        }
    }
}

// ---------------- Numeros ----------------

@Composable
private fun StatsGrid(vm: MainViewModel, stats: TvStats?) {
    val dash = "…"
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                icon = Icons.Rounded.SdStorage, color = Cyan, title = stringResource(R.string.stat_storage),
                value = stats?.takeIf { it.storageTotal > 0 }?.let { stringResource(R.string.stat_free, vm.formatBytes(it.storageFree)) } ?: dash,
                subtitle = stats?.takeIf { it.storageTotal > 0 }?.let { stringResource(R.string.stat_of, vm.formatBytes(it.storageTotal)) } ?: "",
                progress = stats?.takeIf { it.storageTotal > 0 }?.storageUsedFraction,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Rounded.Memory, color = Violet, title = stringResource(R.string.stat_memory),
                value = stats?.takeIf { it.memTotal > 0 }?.let { stringResource(R.string.stat_free, vm.formatBytes(it.memAvailable)) } ?: dash,
                subtitle = stats?.takeIf { it.memTotal > 0 }?.let { stringResource(R.string.stat_of, vm.formatBytes(it.memTotal)) } ?: "",
                progress = stats?.takeIf { it.memTotal > 0 }?.memUsedFraction,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                icon = Icons.Rounded.Speed, color = Amber, title = stringResource(R.string.stat_cpu),
                value = stats?.cpuPercent?.let { "$it" + "\u2009" + "%" } ?: dash,
                subtitle = listOfNotNull(
                    stats?.cpuCores?.takeIf { it > 0 }?.let { stringResource(R.string.stat_cores, it) },
                    stats?.cpuName?.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                progress = stats?.cpuPercent?.let { it / 100f },
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Rounded.NetworkCheck, color = Mint, title = stringResource(R.string.stat_network),
                value = stats?.rxRate?.let { "↓ " + formatRate(it) } ?: dash,
                subtitle = stats?.txRate?.let { "↑ " + formatRate(it) } ?: "",
                progress = null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    color: Color,
    title: String,
    value: String,
    subtitle: String,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, tint = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, color = TextMid, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, color = TextHigh, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle.ifBlank { " " }, color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        val track = Color.White.copy(alpha = 0.12f)
        LinearProgressIndicator(
            progress = { progress ?: 0f },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            color = if (progress != null && progress > 0.9f) Coral else color,
            trackColor = track
        )
    }
}

private fun formatRate(bytesPerSecond: Long): String {
    val kb = bytesPerSecond / 1024.0
    return when {
        kb >= 1024 -> String.format(Locale.getDefault(), "%.1f MB/s", kb / 1024)
        else -> String.format(Locale.getDefault(), "%.0f KB/s", kb)
    }
}

private fun formatUptime(seconds: Long): String {
    val days = seconds / 86_400
    val hours = (seconds % 86_400) / 3_600
    val minutes = (seconds % 3_600) / 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}min"
        else -> "${minutes}min"
    }
}

// ---------------- Blocos: Modo Limpar, Fechar apps, Limpar cache ----------------

@Composable
private fun QuickActions(vm: MainViewModel, state: UiState) {
    // Um painel aberto por vez embaixo dos blocos.
    var showClean by rememberSaveable { mutableStateOf(false) }
    val cleanOpen = showClean || state.clean.candidates != null || state.clean.task !is Task.Idle
    val panel = state.quickPanel
    val ready = state.connected != null && !state.busy
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.quick_title), color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(
                icon = Icons.Rounded.CleaningServices, color = Violet,
                title = stringResource(R.string.clean_title), subtitle = stringResource(R.string.quick_clean_sub),
                selected = cleanOpen, working = state.clean.analyzing, enabled = ready || cleanOpen,
                modifier = Modifier.weight(1f)
            ) {
                if (cleanOpen) {
                    showClean = false
                    vm.closeClean()
                } else {
                    vm.closeQuickPanel()
                    showClean = true
                    vm.analyzeClean()
                }
            }
            ActionTile(
                icon = Icons.Rounded.Close, color = Coral,
                title = stringResource(R.string.quick_close_title), subtitle = stringResource(R.string.quick_close_sub),
                selected = panel?.kind == QuickPanel.Kind.CLOSE, working = state.quickBusy == "close", enabled = ready,
                modifier = Modifier.weight(1f)
            ) {
                if (panel?.kind == QuickPanel.Kind.CLOSE) vm.closeQuickPanel()
                else { showClean = false; vm.closeClean(); vm.openClosePanel() }
            }
            ActionTile(
                icon = Icons.Rounded.DeleteSweep, color = Cyan,
                title = stringResource(R.string.quick_cache_title), subtitle = stringResource(R.string.quick_cache_sub),
                selected = panel?.kind == QuickPanel.Kind.CACHE, working = state.quickBusy == "cache", enabled = ready,
                modifier = Modifier.weight(1f)
            ) {
                if (panel?.kind == QuickPanel.Kind.CACHE) vm.closeQuickPanel()
                else { showClean = false; vm.closeClean(); vm.openCachePanel() }
            }
        }
        if (panel != null) {
            QuickPanelCard(vm, state, panel)
        } else if (state.quickTask !is Task.Idle) {
            GlassCard { TaskStatus(state.quickTask) }
        }
        AnimatedVisibility(cleanOpen && panel == null) { CleanCard(vm, state) }
    }
}

/**
 * Lista de Fechar apps / Limpar cache: cartoes lado a lado. Arrastar um cartao
 * para cima ou para baixo fecha o app (ou limpa o cache dele); o botao embaixo
 * faz com todos.
 */
@Composable
internal fun QuickPanelCard(vm: MainViewModel, state: UiState, panel: QuickPanel) {
    val close = panel.kind == QuickPanel.Kind.CLOSE
    val color = if (close) Coral else Cyan
    GlassCard(tint = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (close) R.string.quick_close_panel else R.string.quick_cache_panel),
                color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Rounded.Close, stringResource(R.string.close), tint = TextMid,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vm.closeQuickPanel() }.padding(6.dp)
            )
        }
        Text(
            when {
                panel.loading -> stringResource(R.string.quick_loading)
                panel.apps.isEmpty() -> stringResource(if (close) R.string.quick_close_none else R.string.quick_cache_none)
                close -> stringResource(R.string.quick_close_hint, panel.apps.size)
                panel.perApp -> stringResource(R.string.quick_cache_hint, panel.apps.size)
                else -> stringResource(R.string.quick_cache_hint_all, panel.apps.size)
            },
            color = TextMid, style = MaterialTheme.typography.bodySmall
        )
        if (panel.loading) {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = color)
            }
        } else if (panel.apps.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(vertical = 26.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(panel.apps, key = { it.pkg }) { app ->
                    val swipeable = close || panel.perApp
                    SwipeAwayCard(enabled = swipeable, onDismiss = { if (close) vm.closeOne(app.pkg) else vm.clearCacheOne(app) }) {
                        Column(
                            Modifier
                                .width(112.dp)
                                .height(150.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f))))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            AppAvatar(app.pkg, app.label, size = 52)
                            Text(
                                app.label, color = TextHigh, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                            )
                            if (!close && app.bytes > 0) Text(vm.formatBytes(app.bytes), color = color, style = MaterialTheme.typography.labelMedium)
                            else Icon(Icons.Rounded.UnfoldMore, null, tint = TextLow, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        GlassButton(
            stringResource(if (close) R.string.quick_close_all else R.string.quick_cache_all),
            { if (close) vm.closeAll() else vm.clearCaches() },
            icon = if (close) Icons.Rounded.Close else Icons.Rounded.DeleteSweep,
            style = ButtonStyle.Primary,
            enabled = !panel.loading && !state.busy && (panel.apps.isNotEmpty() || !close),
            loading = state.quickBusy != null,
            modifier = Modifier.fillMaxWidth()
        )
        TaskStatus(state.quickTask)
    }
}

/** Cartao que sai arrastando para cima ou para baixo (como os recentes do Android). */
@Composable
private fun SwipeAwayCard(enabled: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val dismiss by rememberUpdatedState(onDismiss)
    Box(
        Modifier
            .offset { IntOffset(0, offset.value.roundToInt()) }
            .graphicsLayer { alpha = 1f - (abs(offset.value) / 420f).coerceIn(0f, 0.85f) }
            .then(
                if (!enabled) Modifier else Modifier.pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (abs(offset.value) > 110f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offset.animateTo(if (offset.value < 0) -700f else 700f, tween(180))
                                    dismiss()
                                } else {
                                    offset.animateTo(0f, spring())
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f, spring()) } },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            scope.launch { offset.snapTo(offset.value + amount) }
                        }
                    )
                }
            )
    ) { content() }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
    working: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .height(150.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(color.copy(alpha = if (selected) 0.45f else 0.28f), Color.White.copy(alpha = 0.05f))
                )
            )
            .border(if (selected) 2.dp else 1.dp, if (selected) color else Color.White.copy(alpha = 0.18f), shape)
            .clickable(enabled = enabled && !working) { onClick() }
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center
        ) {
            if (working) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Column {
            Text(title, color = TextHigh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
            Text(subtitle, color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------- Modo Limpar ----------------

@Composable
private fun CleanCard(vm: MainViewModel, state: UiState) {
    val clean = state.clean
    var confirm by remember { mutableStateOf(false) }
    var showExtra by rememberSaveable { mutableStateOf(false) }

    GlassCard {
        StepHeader("", stringResource(R.string.clean_title), Icons.Rounded.CleaningServices)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.clean_intro), color = TextMid, style = MaterialTheme.typography.bodyMedium)

        val candidates = clean.candidates
        if (candidates == null) {
            Spacer(Modifier.height(14.dp))
            GlassButton(
                stringResource(R.string.clean_analyze), vm::analyzeClean, icon = Icons.Rounded.Search,
                style = ButtonStyle.Primary, enabled = !state.busy && state.connected != null, loading = clean.analyzing,
                modifier = Modifier.fillMaxWidth()
            )
            if (clean.cleanedCount > 0) {
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    stringResource(R.string.clean_undo, clean.cleanedCount), vm::undoClean, icon = Icons.Rounded.Restore,
                    enabled = !state.busy, height = 46.dp, modifier = Modifier.fillMaxWidth()
                )
            }
            TaskStatus(clean.task)
            return@GlassCard
        }

        // Qual lista foi usada.
        Notice(
            when {
                clean.listTitle != null && clean.exact -> stringResource(R.string.clean_list_exact, clean.listTitle.orEmpty())
                clean.listTitle != null -> stringResource(R.string.clean_list_similar, clean.listTitle.orEmpty())
                else -> stringResource(R.string.clean_list_none)
            },
            if (clean.exact) Mint else Amber
        )

        // O que mais limpar.
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.clean_also), color = TextHigh, style = MaterialTheme.typography.titleMedium)
        val o = clean.options
        CheckRow(stringResource(R.string.clean_opt_cache), stringResource(R.string.clean_opt_cache_desc), o.caches) {
            vm.setCleanOptions(o.copy(caches = it))
        }
        CheckRow(stringResource(R.string.clean_opt_background), stringResource(R.string.clean_opt_background_desc), o.background) {
            vm.setCleanOptions(o.copy(background = it))
        }
        CheckRow(stringResource(R.string.clean_opt_animations), stringResource(R.string.clean_opt_animations_desc), o.animations) {
            vm.setCleanOptions(o.copy(animations = it))
        }
        if ((state.connected?.sdk ?: 0) >= 28) {
            CheckRow(stringResource(R.string.clean_opt_dns), stringResource(R.string.clean_opt_dns_desc), o.adBlockDns) {
                vm.setCleanOptions(o.copy(adBlockDns = it))
            }
        }

        // Apps para desativar.
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.clean_apps_title, clean.selected.size),
            color = TextHigh, style = MaterialTheme.typography.titleMedium
        )
        Text(stringResource(R.string.clean_apps_hint), color = TextMid, style = MaterialTheme.typography.bodySmall)
        val main = candidates.filter { !it.extra }
        if (main.isEmpty()) {
            Notice(stringResource(R.string.clean_nothing), Mint)
        } else {
            CandidateGroups(vm, main, clean.selected, extra = false)
        }

        val extra = candidates.filter { it.extra }
        if (extra.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showExtra = !showExtra }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.clean_more, extra.size), color = Cyan, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(if (showExtra) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Cyan)
            }
            AnimatedVisibility(showExtra) {
                Column {
                    Text(stringResource(R.string.clean_more_hint), color = TextLow, style = MaterialTheme.typography.bodySmall)
                    CandidateGroups(vm, extra, clean.selected, extra = true)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(stringResource(R.string.cancel), vm::closeClean, enabled = !state.busy, modifier = Modifier.weight(1f))
            GlassButton(
                stringResource(R.string.clean_now), { confirm = true }, icon = Icons.Rounded.CleaningServices,
                style = ButtonStyle.Primary, enabled = !state.busy, loading = clean.task is Task.Running,
                modifier = Modifier.weight(1f)
            )
        }
        TaskStatus(clean.task)
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.clean_confirm_title)) },
            text = { Text(stringResource(R.string.clean_confirm_text, clean.selected.size)) },
            confirmButton = { TextButton(onClick = { confirm = false; vm.applyClean() }) { Text(stringResource(R.string.clean_now)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun CandidateGroups(vm: MainViewModel, items: List<CleanCandidate>, selected: Set<String>, extra: Boolean) {
    CleanGroup.entries.forEach { group ->
        val inGroup = items.filter { it.group == group }
        if (inGroup.isEmpty()) return@forEach
        val all = inGroup.all { it.pkg in selected }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f))
                .clickable { vm.setCleanGroup(group, extra, !all) }.padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = all, onCheckedChange = { vm.setCleanGroup(group, extra, it) },
                colors = CheckboxDefaults.colors(checkedColor = Cyan, uncheckedColor = TextMid)
            )
            Text(groupTitle(group), color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("${inGroup.count { it.pkg in selected }}/${inGroup.size}", color = TextMid, style = MaterialTheme.typography.bodySmall)
        }
        inGroup.forEach { app ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.toggleCleanApp(app.pkg) }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = app.pkg in selected, onCheckedChange = { vm.toggleCleanApp(app.pkg) },
                    colors = CheckboxDefaults.colors(checkedColor = Cyan, uncheckedColor = TextMid)
                )
                Column(Modifier.weight(1f)) {
                    Text(app.label, color = TextHigh, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.pkg, color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun groupTitle(group: CleanGroup): String = when (group) {
    CleanGroup.ADS -> stringResource(R.string.group_ads)
    CleanGroup.PRELOADED -> stringResource(R.string.group_preloaded)
    CleanGroup.VOICE -> stringResource(R.string.group_voice)
    CleanGroup.CASTING -> stringResource(R.string.group_casting)
    CleanGroup.UPDATES -> stringResource(R.string.group_updates)
    CleanGroup.STREAMING -> stringResource(R.string.group_streaming)
}

@Composable
internal fun CheckRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked, onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(checkedColor = Cyan, uncheckedColor = TextMid)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = TextHigh, style = MaterialTheme.typography.bodyLarge)
            Text(description, color = TextLow, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---------------- Ferramentas ----------------

@Composable
internal fun ToolsCard(vm: MainViewModel, state: UiState) {
    var confirmReboot by remember { mutableStateOf(false) }
    GlassCard {
        StepHeader("", stringResource(R.string.tools_title), Icons.Rounded.RestartAlt)
        Spacer(Modifier.height(14.dp))
        GlassButton(
            stringResource(R.string.reboot_tv), { confirmReboot = true }, icon = Icons.Rounded.RestartAlt,
            enabled = !state.busy && state.connected != null, height = 46.dp, modifier = Modifier.fillMaxWidth()
        )
    }
    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            title = { Text(stringResource(R.string.reboot_tv)) },
            text = { Text(stringResource(R.string.reboot_confirm)) },
            confirmButton = { TextButton(onClick = { confirmReboot = false; vm.rebootTv() }) { Text(stringResource(R.string.reboot_tv)) } },
            dismissButton = { TextButton(onClick = { confirmReboot = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
