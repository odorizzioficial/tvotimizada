package com.odorizzioficial.tvotimizada.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.odorizzioficial.tvotimizada.data.LocaleHelper
import com.odorizzioficial.tvotimizada.ui.theme.TvOtimizadaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    // Aplica o idioma escolhido em Configuracoes (ou o do aparelho).
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TvOtimizadaTheme {
                var showSettings by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = showSettings) { showSettings = false }
                if (showSettings) {
                    SettingsScreen(
                        vm = viewModel,
                        onBack = { showSettings = false },
                        onLanguageChanged = { tag ->
                            LocaleHelper.set(this, tag)
                            recreate()
                        }
                    )
                } else {
                    HomeScreen(viewModel, onOpenSettings = { showSettings = true })
                }
            }
        }
    }
}
