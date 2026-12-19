package com.odorizzioficial.tvotimizada.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.odorizzioficial.tvotimizada.data.LocaleHelper
import com.odorizzioficial.tvotimizada.data.Prefs
import com.odorizzioficial.tvotimizada.ui.theme.TvOtimizadaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** Engrenagem aberta (fica aqui para o bloco do controle poder fechar). */
    private var showSettings by mutableStateOf(false)
    /** Tela das permissoes: no primeiro uso e por Configuracoes > Permissoes. */
    private var showPermissions by mutableStateOf(false)
    /** Aberto pelo bloco da central ou pelo atalho: so o controle, sem o resto do app. */
    private var remoteOnly by mutableStateOf(false)

    // Aplica o idioma escolhido em Configuracoes (ou o do aparelho).
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        if (savedInstanceState != null) {
            showSettings = savedInstanceState.getBoolean("settings", false)
            showPermissions = savedInstanceState.getBoolean("permissions", false)
            remoteOnly = savedInstanceState.getBoolean("remote_only", false)
        } else if (intent?.action == ACTION_REMOTE) {
            remoteOnly = true
            viewModel.openRemote()
        } else {
            showPermissions = !prefs.permissionsSeen
        }
        setContent {
            TvOtimizadaTheme {
                val state by viewModel.state.collectAsState()
                BackHandler(enabled = showSettings && !showPermissions) { showSettings = false }
                // Voltar no Inicio da TV: o app vai para segundo plano sem soltar a TV.
                BackHandler(enabled = !showSettings && state.inTv && state.tab == TvTab.HOME) { moveTaskToBack(true) }

                // Android 13+: pede para mostrar a notificacao "Conectado a ..." (uma vez so).
                val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                LaunchedEffect(state.inTv) {
                    if (state.inTv && Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        val sp = getSharedPreferences("tv", MODE_PRIVATE)
                        if (!sp.getBoolean("asked_notifications", false)) {
                            sp.edit().putBoolean("asked_notifications", true).apply()
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
                // So o controle: voltar manda o app para segundo plano (como fechar o controle).
                BackHandler(enabled = remoteOnly) { moveTaskToBack(true) }
                when {
                    remoteOnly -> RemoteOnlyScreen(viewModel, state, onOpenApp = {
                        remoteOnly = false
                        if (!prefs.permissionsSeen) showPermissions = true
                    })
                    showPermissions -> PermissionsScreen(onDone = {
                        prefs.permissionsSeen = true
                        showPermissions = false
                    })
                    showSettings -> SettingsScreen(
                        vm = viewModel,
                        onBack = { showSettings = false },
                        onOpenPermissions = { showPermissions = true },
                        onLanguageChanged = { tag ->
                            LocaleHelper.set(this, tag)
                            recreate()
                        }
                    )
                    // Conectado: entra na TV (Inicio, Apps, Controle, Layouts).
                    state.inTv -> TvScreen(viewModel, onOpenSettings = { showSettings = true })
                    else -> ConnectScreen(viewModel, onOpenSettings = { showSettings = true })
                }
            }
        }
    }

    // Bloco da central / atalho com o app ja aberto: vai direto para o Controle.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_REMOTE) {
            showSettings = false
            showPermissions = false
            remoteOnly = true
            viewModel.openRemote()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("settings", showSettings)
        outState.putBoolean("permissions", showPermissions)
        outState.putBoolean("remote_only", remoteOnly)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppVisible(true)
    }

    override fun onStop() {
        viewModel.onAppVisible(false)
        super.onStop()
    }

    companion object {
        const val ACTION_REMOTE = "com.odorizzioficial.tvotimizada.OPEN_REMOTE"
    }
}
