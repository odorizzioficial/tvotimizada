package com.odorizzioficial.tvotimizada.ui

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextMid

/**
 * Aberto pelo bloco da central ou pelo atalho "Controle TV": so o controle,
 * com "Abrir o app" no topo para ir ao app inteiro.
 */
@Composable
fun RemoteOnlyScreen(vm: MainViewModel, state: UiState, onOpenApp: () -> Unit) {
    GlassBackground {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.connected?.title ?: stringResource(R.string.tile_label),
                            color = TextHigh, style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(stringResource(R.string.tab_remote), color = TextMid, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassButton(
                        stringResource(R.string.remote_open_app), onOpenApp,
                        icon = Icons.Rounded.Apps, style = ButtonStyle.Primary, height = 44.dp
                    )
                }

                when (val conn = state.conn) {
                    is ConnState.Connected, is ConnState.Lost -> RemoteTab(vm, state)
                    ConnState.Connecting -> Waiting(stringResource(R.string.remote_only_connecting), loading = true, onRetry = null)
                    is ConnState.Error -> Waiting(conn.message, loading = false, onRetry = vm::openRemote)
                    ConnState.Disconnected -> Waiting(stringResource(R.string.remote_only_no_tv), loading = false, onRetry = null)
                }
            }
        }
    }
}

@Composable
private fun Waiting(message: String, loading: Boolean, onRetry: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (loading) CircularProgressIndicator(color = Cyan)
        Text(message, color = TextMid, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(4.dp))
            GlassButton(stringResource(R.string.remote_only_retry), onRetry, icon = Icons.Rounded.Refresh, height = 46.dp)
        }
    }
}
