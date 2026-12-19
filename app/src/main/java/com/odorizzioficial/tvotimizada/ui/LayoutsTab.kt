package com.odorizzioficial.tvotimizada.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Link
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.adb.AppLabels
import com.odorizzioficial.tvotimizada.adb.Launchers
import com.odorizzioficial.tvotimizada.data.LayoutItem
import com.odorizzioficial.tvotimizada.data.Previews
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Voltas do carrossel para cada lado: na pratica, gira sem fim. */
private const val LAPS = 500

/** Aba Layouts: carrossel de telas iniciais prontas; o app instala e ja deixa como Home. */
@Composable
fun LayoutsTab(vm: MainViewModel, state: UiState) {
    val lang = LocalConfiguration.current.locales[0].language
    val fireTv = state.launchers.orEmpty().any { it.packageName == Launchers.FIRE_TV }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = NavSpace),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            (state.conn as? ConnState.Lost)?.let { lost -> LostBanner(vm, lost.message) }
            GlassCard {
                StepHeader("", stringResource(R.string.layouts_title), Icons.Rounded.Dashboard)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.layouts_intro), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Home, null, tint = Cyan)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.layouts_current, state.currentHome?.let { homeName(state, it) } ?: "…"),
                        color = TextHigh, style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (fireTv) Notice(stringResource(R.string.fire_tv_note), Amber)
            }
        }

        val layouts = state.layouts
        when {
            layouts == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Cyan)
            }
            layouts.isEmpty() -> GlassCard(Modifier.padding(horizontal = 18.dp)) {
                Text(stringResource(R.string.layouts_empty), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                GlassButton(stringResource(R.string.try_again), vm::loadLayouts, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
            }
            else -> LayoutCarousel(vm, state, layouts, lang, fireTv)
        }
    }
}

@Composable
private fun LayoutCarousel(vm: MainViewModel, state: UiState, layouts: List<LayoutItem>, lang: String, fireTv: Boolean) {
    val total = layouts.size * LAPS
    val middle = (total / 2) - ((total / 2) % layouts.size)
    // Ao voltar para a aba: o layout que esta instalando, senao o ultimo que estava na tela,
    // senao o que esta em uso.
    val busyIndex = layouts.indexOfFirst { it.id == state.layoutBusy }
    val lastIndex = layouts.indexOfFirst { it.id == vm.lastLayoutId }
    val homeIndex = layouts.indexOfFirst { it.pkg != null && it.pkg == state.currentHome }
    val start = listOf(busyIndex, lastIndex, homeIndex).firstOrNull { it >= 0 } ?: 0
    val pager = rememberPagerState(initialPage = middle + start) { total }
    LaunchedEffect(pager.currentPage) { vm.lastLayoutId = layouts[pager.currentPage % layouts.size].id }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // O layout do meio fica flutuando devagar (sobe e desce, com uma leve inclinacao).
    val floating = rememberInfiniteTransition(label = "float")
    val bob by floating.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val sway by floating.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 26.dp),
            pageSpacing = 0.dp,
            modifier = Modifier.fillMaxWidth().height(260.dp)
        ) { page ->
            val item = layouts[page % layouts.size]
            // Distancia desta pagina ate o centro, em "paginas".
            val distance = (pager.currentPage - page) + pager.currentPageOffsetFraction
            val near = 1f - abs(distance).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = lerp(0.86f, 1f, near)
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(0.5f, 1f, near)
                        rotationY = distance.coerceIn(-1f, 1f) * 22f + sway * 2.5f * near
                        translationY = bob * 7.dp.toPx() * near
                        rotationZ = sway * 0.6f * near
                        cameraDistance = 14f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                PreviewCard(
                    item = item,
                    inUse = item.pkg != null && item.pkg == state.currentHome,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { pager.animateScrollToPage(page) }
                    }
                )
            }
        }

        // Pontinhos: qual layout esta no meio.
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            layouts.indices.forEach { i ->
                val active = pager.currentPage % layouts.size == i
                Box(
                    Modifier
                        .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (active) Cyan else Color.White.copy(alpha = 0.3f))
                )
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TouchApp, null, tint = TextLow, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.layouts_swipe), color = TextLow, style = MaterialTheme.typography.bodySmall)
        }

        // Detalhes e botoes do layout que esta no meio.
        val current = layouts[pager.currentPage % layouts.size]
        AnimatedContent(targetState = current, label = "layout", modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) { item ->
            val installedPkg = item.pkg?.takeIf { it in state.installedPkgs }
            LayoutDetails(
                item = item,
                about = item.aboutFor(lang),
                installedPkg = installedPkg,
                inUse = installedPkg != null && installedPkg == state.currentHome,
                fireTv = fireTv,
                onOpen = { pkg -> vm.openApp(pkg) },
                working = state.layoutBusy == item.id,
                enabled = !state.busy && state.connected != null && !(fireTv && item.noFireTv),
                task = if (state.layoutBusy == item.id || state.layoutTask !is Task.Running) state.layoutTask else Task.Idle,
                update = state.layoutUpdates[item.id],
                onInstall = { vm.installLayout(item) },
                onUse = { pkg -> vm.useLayout(item, pkg) },
                onFactory = { vm.selectTab(TvTab.RESTORE) }
            )
        }
        Text(
            stringResource(R.string.layouts_more_soon), color = TextLow, style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
    }
}

/** Cartao do carrossel: a imagem de exemplo do layout (ou um desenho, sem imagem). */
@Composable
private fun PreviewCard(item: LayoutItem, inUse: Boolean, onClick: () -> Unit) {
    val color = parseColor(item.color) ?: Indigo
    val shape = RoundedCornerShape(24.dp)
    val image = rememberPreview(item.preview)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(Color(0xFF0E0D1A))
            .border(if (inUse) 2.dp else 1.dp, if (inUse) Mint else Color.White.copy(alpha = 0.25f), shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    ) {
        if (image != null) {
            Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            DrawnPreview(color)
        }
        // Nome embaixo, sobre um degrade escuro.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (inUse) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).clip(CircleShape).background(Mint),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, null, tint = Color(0xFF0E0D1A), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun rememberPreview(preview: String?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState(initialValue = preview?.let { Previews.cached(it) }, preview) {
        if (preview != null && value == null) value = Previews.load(context, preview)
    }
    return remember(bitmap) { bitmap?.asImageBitmap() }
}

/** Desenho de uma tela inicial de TV na cor do layout (quando nao tem imagem). */
@Composable
private fun DrawnPreview(color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.linearGradient(listOf(color.copy(alpha = 0.85f), Color(0xFF101429)), Offset.Zero, Offset(size.width, size.height)))
        val pad = size.width * 0.06f
        // "Relogio" e titulo.
        drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(pad, pad), Size(size.width * 0.22f, size.height * 0.06f), CornerRadius(20f))
        drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(pad, pad + size.height * 0.1f), Size(size.width * 0.14f, size.height * 0.04f), CornerRadius(20f))
        // Destaque grande.
        drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(pad, size.height * 0.3f), Size(size.width - pad * 2, size.height * 0.28f), CornerRadius(24f))
        // Fileira de apps.
        val count = 5
        val gap = size.width * 0.02f
        val w = (size.width - pad * 2 - gap * (count - 1)) / count
        for (i in 0 until count) {
            drawRoundRect(
                if (i == 0) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.28f),
                Offset(pad + i * (w + gap), size.height * 0.66f), Size(w, size.height * 0.16f), CornerRadius(16f)
            )
        }
    }
}

@Composable
private fun LayoutDetails(
    item: LayoutItem,
    about: String,
    installedPkg: String?,
    inUse: Boolean,
    working: Boolean,
    enabled: Boolean,
    task: Task,
    /** Versao nova no GitHub (null = esta em dia, sem botao Atualizar). */
    update: String?,
    onInstall: () -> Unit,
    onUse: (String) -> Unit,
    fireTv: Boolean = false,
    onOpen: (String) -> Unit = {},
    onFactory: () -> Unit
) {
    val color = parseColor(item.color) ?: Indigo
    GlassCard(tint = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.45f)))),
                contentAlignment = Alignment.Center
            ) {
                Text(AppLabels.initials(item.name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, color = TextHigh, style = MaterialTheme.typography.titleLarge)
                if (inUse) Text(stringResource(R.string.layout_in_use), color = Mint, style = MaterialTheme.typography.bodyMedium)
                else if (installedPkg != null) Text(stringResource(R.string.layout_installed), color = Cyan, style = MaterialTheme.typography.bodyMedium)
            }
            // Abre o projeto do layout no GitHub.
            item.projectUrl?.let { url ->
                val uri = LocalUriHandler.current
                Spacer(Modifier.width(8.dp))
                GlassIconButton(Icons.Rounded.Link, stringResource(R.string.layout_open_project)) {
                    runCatching { uri.openUri(url) }
                }
            }
        }
        if (about.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(about, color = TextMid, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(14.dp))
        when {
            // Fire TV: so instala; a pessoa abre o layout pela lista de apps (ou por aqui).
            fireTv && installedPkg != null -> GlassButton(
                stringResource(R.string.fire_layout_open), { onOpen(installedPkg) }, icon = Icons.Rounded.Home,
                style = ButtonStyle.Primary, enabled = enabled && !working, loading = working, modifier = Modifier.fillMaxWidth()
            )
            fireTv -> GlassButton(
                stringResource(R.string.fire_layout_install), onInstall, icon = Icons.Rounded.Download,
                style = ButtonStyle.Primary, enabled = enabled && !working, loading = working, modifier = Modifier.fillMaxWidth()
            )
            inUse -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Mint)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.layout_in_use_long), color = TextMid, style = MaterialTheme.typography.bodySmall)
                }
                // Atalho para voltar a tela de fabrica (aba Restaurar).
                GlassButton(
                    stringResource(R.string.layout_back_factory), onFactory, icon = Icons.Rounded.Restore,
                    enabled = !working, modifier = Modifier.fillMaxWidth()
                )
            }
            // Instalado mas nao em uso: baixa sempre a versao mais nova e ja usa.
            installedPkg != null -> GlassButton(
                stringResource(R.string.layout_use), onInstall, icon = Icons.Rounded.Home,
                style = ButtonStyle.Primary, enabled = enabled, loading = working, modifier = Modifier.fillMaxWidth()
            )
            else -> GlassButton(
                stringResource(R.string.layout_install), onInstall, icon = Icons.Rounded.Download,
                style = ButtonStyle.Primary, enabled = enabled, loading = working, modifier = Modifier.fillMaxWidth()
            )
        }
        // So aparece quando o GitHub tem uma versao mais nova que a da TV.
        if (inUse && update != null) {
            Spacer(Modifier.height(10.dp))
            GlassButton(
                stringResource(R.string.layout_update_to, update), onInstall, icon = Icons.Rounded.Download,
                style = ButtonStyle.Primary, enabled = enabled, loading = working, modifier = Modifier.fillMaxWidth()
            )
        }
        TaskStatus(task)
    }
}

private fun homeName(state: UiState, pkg: String): String =
    state.layouts.orEmpty().firstOrNull { it.pkg == pkg }?.name
        ?: state.launchers.orEmpty().firstOrNull { it.packageName == pkg }?.label?.takeIf { !it.contains('.') }
        ?: AppLabels.label(pkg)

private fun parseColor(hex: String?): Color? = runCatching {
    val clean = hex?.removePrefix("#") ?: return null
    if (clean.length != 6) return null
    Color(0xFF000000 or clean.toLong(16))
}.getOrNull()
