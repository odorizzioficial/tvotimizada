package com.odorizzioficial.tvotimizada.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Porta de entrada do bloco da central e do atalho "Controle": abre o app
 * direto no Controle, aproveitando a conexao que ja esta em segundo plano.
 */
class RemoteLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(MainActivity.ACTION_REMOTE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }
}
