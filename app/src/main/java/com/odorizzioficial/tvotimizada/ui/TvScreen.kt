package com.odorizzioficial.tvotimizada.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.Night
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextMid

/** Espaco no fim de cada aba para o conteudo nao ficar atras do menu flutuante. */
val NavSpace: Dp = 120.dp

/** Dentro da TV: topo com o nome dela, a aba escolhida e o menu flutuante embaixo. */
@Composable
fun TvScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsState()
    BackHandler(enabled = state.tab != TvTab.HOME) { vm.selectTab(TvTab.HOME) }

    GlassBackground {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                TopBar(vm, state, onOpenSettings)
                Box(Modifier.weight(1f).widthIn(max = 760.dp).fillMaxWidth()) {
                    AnimatedContent(targetState = state.tab, label = "tab") { tab ->
                        when (tab) {
                            TvTab.HOME -> HomeTab(vm, state)
                            TvTab.APPS -> AppsTab(vm, state)
                            TvTab.REMOTE -> RemoteTab(vm, state)
                            TvTab.LAYOUTS -> LayoutsTab(vm, state)
                            TvTab.RESTORE -> RestoreTab(vm, state)
                        }
                    }
                }
            }
            FloatingNav(
                selected = state.tab,
                onSelect = vm::selectTab,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun TopBar(vm: MainViewModel, state: UiState, onOpenSettings: () -> Unit) {
    val info = state.connected
    Row(
        Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(Icons.Rounded.SwapHoriz, stringResource(R.string.switch_tv), vm::disconnect)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                info?.title ?: state.savedTvs.firstOrNull { it.host == state.host }?.name ?: stringResource(R.string.app_name),
                color = TextHigh, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                when (state.tab) {
                    TvTab.HOME -> stringResource(R.string.tab_home)
                    TvTab.APPS -> stringResource(R.string.tab_apps)
                    TvTab.REMOTE -> stringResource(R.string.tab_remote)
                    TvTab.LAYOUTS -> stringResource(R.string.tab_layouts)
                    TvTab.RESTORE -> stringResource(R.string.tab_restore)
                },
                color = TextMid, style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.width(12.dp))
        Box {
            GlassIconButton(Icons.Rounded.Settings, stringResource(R.string.settings), onOpenSettings)
            if (state.update != null) {
                Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(RoundedCornerShape(50)).background(Amber))
            }
        }
    }
}

/** Menu flutuante de vidro com as quatro abas. */
@Composable
private fun FloatingNav(selected: TvTab, onSelect: (TvTab) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1B2140).copy(alpha = 0.92f), Night.copy(alpha = 0.94f)))
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.3f))),
                shape
            )
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItem(Icons.Rounded.Home, stringResource(R.string.tab_home), selected == TvTab.HOME) { onSelect(TvTab.HOME) }
        NavItem(Icons.Rounded.Apps, stringResource(R.string.tab_apps), selected == TvTab.APPS) { onSelect(TvTab.APPS) }
        NavItem(Icons.Rounded.SettingsRemote, stringResource(R.string.tab_remote), selected == TvTab.REMOTE) { onSelect(TvTab.REMOTE) }
        NavItem(Icons.Rounded.Dashboard, stringResource(R.string.tab_layouts), selected == TvTab.LAYOUTS) { onSelect(TvTab.LAYOUTS) }
        NavItem(Icons.Rounded.SettingsBackupRestore, stringResource(R.string.tab_restore), selected == TvTab.RESTORE) { onSelect(TvTab.RESTORE) }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val tint by animateColorAsState(if (selected) Color.White else TextMid, label = "navTint")
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .height(52.dp)
            .clip(shape)
            .background(
                if (selected) Brush.linearGradient(listOf(Indigo, Cyan))
                else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = if (selected) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
