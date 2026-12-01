package com.odorizzioficial.tvotimizada.data

import android.content.Context

/** Ultima TV usada e o que o app desativou (para o botao "Restaurar TV"). */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("tv", Context.MODE_PRIVATE)

    var lastHost: String
        get() = sp.getString("last_host", "").orEmpty()
        set(value) = sp.edit().putString("last_host", value).apply()

    var lastPort: Int
        get() = sp.getInt("last_port", 5555)
        set(value) = sp.edit().putInt("last_port", value).apply()

    /** TVs ja pareadas pela "Depuracao sem fio" (IP -> ultima porta de conexao). */
    fun wirelessPort(host: String): Int? =
        sp.getInt("wireless_$host", -1).takeIf { it > 0 }

    fun setWirelessPort(host: String, port: Int) {
        sp.edit().putInt("wireless_$host", port).apply()
    }

    /** Nome da TV visto da ultima vez (IP -> nome), para mostrar na busca. */
    fun tvName(host: String): String? = sp.getString("name_$host", null)?.takeIf { it.isNotBlank() }

    fun setTvName(host: String, name: String) {
        sp.edit().putString("name_$host", name).apply()
    }

    /** Pacotes que o app desativou, por TV (chave = IP). */
    fun disabledBy(host: String): Set<String> =
        sp.getStringSet("disabled_$host", emptySet()).orEmpty().toSet()

    fun setDisabledBy(host: String, packages: Set<String>) {
        sp.edit().putStringSet("disabled_$host", packages.toSet()).apply()
    }
}
