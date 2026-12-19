package com.odorizzioficial.tvotimizada.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.odorizzioficial.tvotimizada.adb.AppLabels
import com.odorizzioficial.tvotimizada.adb.TvApp
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Mint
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.adb.RemoteKey
import com.odorizzioficial.tvotimizada.adb.LiveTv
import com.odorizzioficial.tvotimizada.adb.Shortcuts
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet

/** Aba Controle: controle remoto completo e atalhos dos apps da TV. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteTab(vm: MainViewModel, state: UiState) {
    var text by rememberSaveable { mutableStateOf("") }
    var pickingCh by remember { mutableStateOf(false) }
    val key: (Int) -> Unit = { vm.sendKey(it) }
    val ready = state.connected != null && !state.busy

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 4.dp, bottom = NavSpace),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        (state.conn as? ConnState.Lost)?.let { lost -> LostBanner(vm, lost.message) }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tab_remote), color = TextHigh, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (state.fastRemote) Pill(stringResource(R.string.remote_fast), Mint)
                else Pill(stringResource(R.string.remote_starting), Amber)
            }
            Spacer(Modifier.height(16.dp))
            // Liga/desliga, entrada e configuracoes.
            KeyRow {
                Slot { RoundKey(Icons.Rounded.PowerSettingsNew, stringResource(R.string.key_power), color = Coral) { key(RemoteKey.POWER) } }
                Slot { RoundKey(Icons.Rounded.Input, stringResource(R.string.key_input)) { key(RemoteKey.INPUT) } }
                Slot { RoundKey(Icons.Rounded.Search, stringResource(R.string.key_search)) { key(RemoteKey.SEARCH) } }
                Slot { RoundKey(Icons.Rounded.Settings, stringResource(R.string.key_settings)) { key(RemoteKey.SETTINGS) } }
            }
            Spacer(Modifier.height(22.dp))

            // Direcional com OK no meio.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                DPad(onKey = key)
            }
            Spacer(Modifier.height(22.dp))

            KeyRow {
                Slot { RoundKey(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.key_back)) { key(RemoteKey.BACK) } }
                Slot { RoundKey(Icons.Rounded.Home, stringResource(R.string.key_home), size = 64.dp, color = Indigo) { key(RemoteKey.HOME) } }
                Slot { RoundKey(Icons.Rounded.Menu, stringResource(R.string.key_menu)) { key(RemoteKey.MENU) } }
                Slot { ChKey(onClick = vm::pressCh, onHold = { pickingCh = true; if (state.apps == null) vm.loadApps() }) }
            }
            Spacer(Modifier.height(8.dp))
            val chTarget = vm.chTarget(state)
            Text(
                chTarget?.let { pkg ->
                    stringResource(R.string.remote_ch_app, state.apps?.firstOrNull { it.pkg == pkg }?.label ?: AppLabels.label(pkg))
                } ?: stringResource(R.string.remote_ch_hint),
                color = TextMid, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))

            KeyRow {
                Slot { RoundKey(Icons.AutoMirrored.Rounded.VolumeDown, stringResource(R.string.key_vol_down), repeat = true) { key(RemoteKey.VOLUME_DOWN) } }
                Slot { RoundKey(Icons.AutoMirrored.Rounded.VolumeOff, stringResource(R.string.key_mute)) { key(RemoteKey.MUTE) } }
                Slot { RoundKey(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.key_vol_up), repeat = true) { key(RemoteKey.VOLUME_UP) } }
            }
            Spacer(Modifier.height(18.dp))

            KeyRow {
                Slot { RoundKey(Icons.Rounded.SkipPrevious, stringResource(R.string.key_previous), size = 48.dp) { key(RemoteKey.PREVIOUS) } }
                Slot { RoundKey(Icons.Rounded.FastRewind, stringResource(R.string.key_rewind), size = 48.dp) { key(RemoteKey.REWIND) } }
                Slot { RoundKey(Icons.Rounded.PlayArrow, stringResource(R.string.key_play_pause), size = 56.dp, color = Violet) { key(RemoteKey.PLAY_PAUSE) } }
                Slot { RoundKey(Icons.Rounded.FastForward, stringResource(R.string.key_forward), size = 48.dp) { key(RemoteKey.FAST_FORWARD) } }
                Slot { RoundKey(Icons.Rounded.SkipNext, stringResource(R.string.key_next), size = 48.dp) { key(RemoteKey.NEXT) } }
            }
            Spacer(Modifier.height(18.dp))

            // Fechar apps e Limpar cache: no controle fazem tudo de uma vez (a lista fica no Inicio).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickKey(
                    Icons.Rounded.Close, stringResource(R.string.quick_close_title), Amber,
                    working = state.quickBusy == "close", enabled = ready, modifier = Modifier.weight(1f)
                ) { vm.quickCloseAll() }
                QuickKey(
                    Icons.Rounded.DeleteSweep, stringResource(R.string.quick_cache_title), Mint,
                    working = state.quickBusy == "cache", enabled = ready, modifier = Modifier.weight(1f)
                ) { vm.closeQuickPanel(); vm.clearCaches() }
            }
            // Resultado: quanto de memoria / cache foi liberado.
            if (state.quickTask !is Task.Idle && state.quickPanel == null) TaskStatus(state.quickTask)
        }

        // Digitar na TV.
        GlassCard {
            Text(stringResource(R.string.remote_type_title), color = TextHigh, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.remote_type_hint), color = TextMid, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassTextField(
                    value = text, onChange = { text = it }, label = stringResource(R.string.remote_type_field),
                    keyboard = KeyboardType.Text, placeholderOnly = true, modifier = Modifier.weight(1f).height(56.dp)
                )
                Spacer(Modifier.width(10.dp))
                GlassButton(
                    stringResource(R.string.remote_send), { vm.sendText(text); text = "" },
                    icon = Icons.AutoMirrored.Rounded.Send, style = ButtonStyle.Primary, enabled = text.isNotBlank(), height = 56.dp
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    stringResource(R.string.key_delete), { key(RemoteKey.DELETE) }, icon = Icons.AutoMirrored.Rounded.Backspace,
                    height = 44.dp, modifier = Modifier.weight(1f)
                )
                GlassButton(
                    stringResource(R.string.key_enter), { key(RemoteKey.ENTER) }, icon = Icons.AutoMirrored.Rounded.KeyboardReturn,
                    height = 44.dp, modifier = Modifier.weight(1f)
                )
            }
        }

        // Atalhos dos apps (a pessoa escolhe; Configuracoes e Play Store ficam sempre).
        ShortcutsCard(vm, state)
    }

    // Segurou o CH: escolhe o app dele (ou volta para a TV ao vivo).
    if (pickingCh) {
        AppPickerDialog(
            apps = state.apps.orEmpty().filter { it.enabled },
            loading = state.apps == null,
            selected = state.chApp,
            title = stringResource(R.string.remote_ch_pick_title),
            onPick = { pkg -> vm.setChApp(pkg); pickingCh = false },
            onDismiss = { pickingCh = false },
            header = {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (state.chApp == null) Cyan.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { vm.setChApp(null); pickingCh = false }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Indigo), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.LiveTv, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.remote_ch_default), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        Text(LiveTv.find(state.installedPkgs)?.let { tv -> stringResource(R.string.remote_ch_default_app, state.apps?.firstOrNull { it.pkg == tv }?.label ?: tv) }
                            ?: stringResource(R.string.remote_ch_default_sub), color = TextMid, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        )
    }
}

/**
 * Botao CH: toque abre a TV ao vivo (ou o app escolhido). Segurando 3
 * segundos (o anel enche) abre a lista para trocar o app dele.
 */
@Composable
private fun ChKey(onClick: () -> Unit, onHold: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onClick)
    val hold by rememberUpdatedState(onHold)
    Box(
        Modifier
            .size(64.dp)
            .drawBehind {
                if (progress.value > 0f) {
                    drawArc(
                        Cyan, -90f, 360f * progress.value, useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            .padding(4.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = if (pressed) 0.30f else 0.16f), Color.White.copy(alpha = 0.05f)))
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressed = true
                    val ring = scope.launch {
                        delay(250)
                        progress.animateTo(1f, tween(2750, easing = LinearEasing))
                    }
                    var timedOut = true
                    val released = withTimeoutOrNull(3000L) {
                        val r = tryAwaitRelease()
                        timedOut = false
                        r
                    }
                    ring.cancel()
                    scope.launch { progress.snapTo(0f) }
                    if (timedOut) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                        tryAwaitRelease()
                    } else if (released == true) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        tap()
                    }
                    pressed = false
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text("CH", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/** Botao largo e colorido do controle (Fechar apps, Limpar cache). */
@Composable
private fun QuickKey(
    icon: ImageVector,
    label: String,
    color: Color,
    working: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.22f))))
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable(enabled = enabled && !working) { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (working) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        // Texto inteiro: se nao couber numa linha, quebra em duas (nunca corta).
        Text(
            label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 17.sp,
            maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/** Linha do controle: cada botao num espaco igual, todos centralizados (nada torto). */
@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
private fun RowScope.Slot(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutsCard(vm: MainViewModel, state: UiState) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val fixed = Shortcuts.available(state.installedPkgs).map { it.second }.filter { it in Shortcuts.FIXED_PACKAGES }
        .distinctBy { if (it == "com.android.vending") it else "settings" }
    val custom = vm.customShortcuts(state).filter { it !in fixed }
    val labels = state.apps.orEmpty().associate { it.pkg to it.label }

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.remote_apps_title), color = TextHigh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                stringResource(if (editing) R.string.done else R.string.edit),
                color = Cyan, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { editing = !editing }.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Text(
            stringResource(if (editing) R.string.remote_apps_edit_hint else R.string.remote_apps_hint),
            color = TextMid, style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fixed.forEach { pkg ->
                val name = if (pkg == "com.android.vending") "Play Store" else stringResource(R.string.key_settings)
                ShortcutChip(pkg, name, removable = false, editing = editing) { vm.openApp(pkg) }
            }
            custom.forEach { pkg ->
                val name = Shortcuts.ALL.firstOrNull { sc -> pkg in sc.packages }?.name?.takeIf { it != Shortcuts.SETTINGS_NAME }
                    ?: labels[pkg] ?: AppLabels.label(pkg)
                ShortcutChip(pkg, name, removable = true, editing = editing) {
                    if (editing) vm.removeShortcut(pkg) else vm.openApp(pkg)
                }
            }
            if (editing) AddChip { picking = true; if (state.apps == null) vm.loadApps() }
        }
    }

    if (picking) {
        AppPickerDialog(
            apps = state.apps.orEmpty().filter { it.enabled && it.pkg !in custom && it.pkg !in Shortcuts.FIXED_PACKAGES },
            loading = state.apps == null,
            title = stringResource(R.string.remote_pick_title),
            onPick = { pkg -> vm.addShortcut(pkg); picking = false },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, Cyan, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Add, null, tint = Cyan, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.remote_add_app), color = Cyan, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Lista de apps da TV para escolher um atalho (com busca). */
@Composable
private fun AppPickerDialog(
    apps: List<TvApp>,
    loading: Boolean,
    title: String,
    selected: String? = null,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    header: (@Composable () -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
        .sortedWith(compareBy({ it.pkg != selected }, { it.system && !AppLabels.known(it.pkg) }, { it.label.lowercase() }))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                GlassTextField(
                    value = query, onChange = { query = it }, label = stringResource(R.string.apps_search),
                    keyboard = KeyboardType.Text, placeholderOnly = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                header?.invoke()
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Cyan) }
                } else {
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(shown, key = { it.pkg }) { app ->
                            val isSelected = app.pkg == selected
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Cyan.copy(alpha = 0.16f) else Color.Transparent)
                                    .clickable { onPick(app.pkg) }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppAvatar(app.pkg, app.label, size = 36)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                    Text(app.pkg, color = TextMid, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                if (isSelected) Icon(Icons.Rounded.Check, stringResource(R.string.selected), tint = Cyan, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun DPad(onKey: (Int) -> Unit) {
    val ring = 232.dp
    Box(
        Modifier
            .size(ring)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f))))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
    ) {
        PadArrow(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.key_up), Modifier.align(Alignment.TopCenter)) { onKey(RemoteKey.UP) }
        PadArrow(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.key_down), Modifier.align(Alignment.BottomCenter)) { onKey(RemoteKey.DOWN) }
        PadArrow(Icons.Rounded.KeyboardArrowLeft, stringResource(R.string.key_left), Modifier.align(Alignment.CenterStart)) { onKey(RemoteKey.LEFT) }
        PadArrow(Icons.Rounded.KeyboardArrowRight, stringResource(R.string.key_right), Modifier.align(Alignment.CenterEnd)) { onKey(RemoteKey.RIGHT) }
        val haptic = LocalHapticFeedback.current
        Box(
            Modifier
                .align(Alignment.Center)
                .size(96.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Indigo, Cyan)))
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onKey(RemoteKey.OK)
                },
            contentAlignment = Alignment.Center
        ) {
            Text("OK", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun PadArrow(icon: ImageVector, description: String, modifier: Modifier, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(if (pressed) Color.White.copy(alpha = 0.18f) else Color.Transparent)
            .repeatingPress(onPressedChange = { pressed = it }, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(42.dp))
    }
}

/**
 * Toque aperta a tecla uma vez; segurando, ela repete (como no controle de
 * verdade), bom para volume e para andar nas listas.
 */
@Composable
private fun Modifier.repeatingPress(onPressedChange: (Boolean) -> Unit, onClick: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val action by rememberUpdatedState(onClick)
    return this.pointerInput(Unit) {
        detectTapGestures(onPress = {
            onPressedChange(true)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            action()
            val repeater = scope.launch {
                delay(450)
                while (true) {
                    action()
                    delay(110)
                }
            }
            tryAwaitRelease()
            repeater.cancel()
            onPressedChange(false)
        })
    }
}

/** Botao redondo do controle (vibra de leve ao tocar). */
@Composable
private fun RoundKey(
    icon: ImageVector,
    description: String,
    size: Dp = 56.dp,
    color: Color? = null,
    repeat: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val clickPressed by interaction.collectIsPressedAsState()
    var holdPressed by remember { mutableStateOf(false) }
    val pressed = clickPressed || holdPressed
    val press = if (repeat) Modifier.repeatingPress(onPressedChange = { holdPressed = it }, onClick = onClick)
    else Modifier.clickable(interactionSource = interaction, indication = LocalIndication.current) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (color != null) Brush.linearGradient(listOf(color.copy(alpha = if (pressed) 1f else 0.75f), color.copy(alpha = 0.45f)))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = if (pressed) 0.30f else 0.16f), Color.White.copy(alpha = 0.05f)))
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .then(press),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
private fun ShortcutChip(pkg: String, name: String, removable: Boolean, editing: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (editing && removable) Coral.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
            .clickable(enabled = !editing || removable) { onClick() }
            .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppAvatar(pkg, name, size = 34)
        Spacer(Modifier.width(10.dp))
        Text(name, color = TextHigh, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (editing) {
            Spacer(Modifier.width(8.dp))
            if (removable) Icon(Icons.Rounded.Close, stringResource(R.string.remote_remove_app), tint = Coral, modifier = Modifier.size(18.dp))
            else Icon(Icons.Rounded.Lock, null, tint = TextMid, modifier = Modifier.size(16.dp))
        }
    }
}
