package com.odorizzioficial.tvotimizada.ui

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.data.SavedTv
import com.odorizzioficial.tvotimizada.ui.theme.Amber
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextLow
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet

/** Entrada do app: as TVs ja usadas e o cartao para adicionar uma TV nova. */
@Composable
fun ConnectScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsState()
    var forget by remember { mutableStateOf<SavedTv?>(null) }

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
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = TextHigh)
                        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = TextMid)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box {
                        GlassIconButton(Icons.Rounded.Settings, stringResource(R.string.settings), onOpenSettings)
                        if (state.update != null) {
                            Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(RoundedCornerShape(50)).background(Amber))
                        }
                    }
                }

                state.update?.let { UpdateCard(vm, it.version, it.notes) }

                if (state.savedTvs.isNotEmpty()) {
                    GlassCard {
                        StepHeader("", stringResource(R.string.my_tvs), Icons.Rounded.Tv)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.my_tvs_hint), color = TextMid, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.savedTvs.forEach { tv ->
                                SavedTvRow(
                                    tv = tv,
                                    connecting = state.conn is ConnState.Connecting && state.host == tv.host,
                                    enabled = !state.busy,
                                    onClick = { vm.connectSaved(tv) },
                                    onForget = { forget = tv }
                                )
                            }
                        }
                    }
                }

                ConnectCard(vm, state)

                Text(
                    stringResource(R.string.made_by),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = TextLow,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    forget?.let { tv ->
        AlertDialog(
            onDismissRequest = { forget = null },
            title = { Text(stringResource(R.string.forget_tv_title)) },
            text = { Text(stringResource(R.string.forget_tv_text, tv.name)) },
            confirmButton = {
                TextButton(onClick = { vm.forgetTv(tv.host); forget = null }) { Text(stringResource(R.string.forget)) }
            },
            dismissButton = { TextButton(onClick = { forget = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun SavedTvRow(tv: SavedTv, connecting: Boolean, enabled: Boolean, onClick: () -> Unit, onForget: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Indigo, Violet))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Tv, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tv.name, color = TextHigh, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            val sub = listOf(tv.brandModel.takeIf { it.isNotBlank() && it != tv.name }, if (tv.wireless) stringResource(R.string.via_wireless) else null)
                .filterNotNull().joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, color = TextMid, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        if (connecting) {
            CircularProgressIndicator(Modifier.size(22.dp), color = Cyan, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Rounded.ChevronRight, null, tint = TextMid)
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Rounded.Close, stringResource(R.string.forget), tint = TextLow,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onForget() }.padding(6.dp)
        )
    }
}
