package com.odorizzioficial.tvotimizada.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Uma TV que ja foi conectada neste celular (aparece na tela de entrada). */
@Serializable
data class SavedTv(
    val host: String,
    val name: String,
    val brandModel: String = "",
    val wireless: Boolean = false,
    val lastUsed: Long = 0L
)

/** Ultima TV usada, TVs salvas e o que o app desativou (para desfazer depois). */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("tv", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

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

    /** Apps que o Modo Limpar desativou nesta TV (para "Desfazer limpeza"). */
    fun cleanedBy(host: String): Set<String> =
        sp.getStringSet("cleaned_$host", emptySet()).orEmpty().toSet()

    fun setCleanedBy(host: String, packages: Set<String>) {
        sp.edit().putStringSet("cleaned_$host", packages.toSet()).apply()
    }

    /** Valor de um ajuste da TV antes do Modo Limpar mudar (ex.: animacoes, DNS). */
    fun savedSetting(host: String, key: String): String? = sp.getString("setting_${host}_$key", null)

    fun saveSetting(host: String, key: String, value: String?) {
        sp.edit().apply { if (value == null) remove("setting_${host}_$key") else putString("setting_${host}_$key", value) }.apply()
    }

    /** Tela inicial de fabrica desta TV (vista antes de qualquer troca), ex.: "pkg/.Launcher". */
    fun factoryHome(host: String): String? = sp.getString("factory_home_$host", null)

    fun setFactoryHome(host: String, component: String) {
        sp.edit().putString("factory_home_$host", component).apply()
    }

    /** Atalhos do controle escolhidos para esta TV (null = os de sempre). */
    fun shortcuts(host: String): List<String>? =
        sp.getString("shortcuts_$host", null)?.split(',')?.filter { it.isNotBlank() }

    fun setShortcuts(host: String, packages: List<String>) {
        sp.edit().putString("shortcuts_$host", packages.joinToString(",")).apply()
    }

    /** Fire TV: layout que o botao Home abre (Modo Fire TV). */
    fun fireHome(host: String): String? = sp.getString("fire_home_$host", null)

    fun setFireHome(host: String, pkg: String?) {
        sp.edit().apply { if (pkg == null) remove("fire_home_$host") else putString("fire_home_$host", pkg) }.apply()
    }

    /** App que o botao CH abre nesta TV (null = tecla TV, a TV ao vivo). */
    fun chApp(host: String): String? = sp.getString("ch_app_$host", null)

    fun setChApp(host: String, pkg: String?) {
        sp.edit().apply { if (pkg == null) remove("ch_app_$host") else putString("ch_app_$host", pkg) }.apply()
    }

    /** Nomes dos apps como a TV mostra (guardados para a lista abrir ja com nomes). */
    fun appNames(host: String): Map<String, String> {
        val raw = sp.getString("app_names_$host", null) ?: return emptyMap()
        return raw.split('\n').mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1)
        }.toMap()
    }

    fun setAppNames(host: String, names: Map<String, String>) {
        sp.edit().putString("app_names_$host", names.entries.joinToString("\n") { "${it.key}\t${it.value}" }).apply()
    }

    /** A tela de permissoes do comeco ja foi vista. */
    var permissionsSeen: Boolean
        get() = sp.getBoolean("permissions_seen", false)
        set(value) = sp.edit().putBoolean("permissions_seen", value).apply()

    /** Telas iniciais que o app instalou nesta TV (saem ao voltar ao padrao de fabrica). */
    fun installedLayouts(host: String): Set<String> =
        sp.getStringSet("installed_layouts_$host", emptySet()).orEmpty().toSet()

    fun setInstalledLayouts(host: String, packages: Set<String>) {
        sp.edit().putStringSet("installed_layouts_$host", packages.toSet()).apply()
    }

    /** Pacote de um layout descoberto ao instalar (quando o catalogo nao informa). */
    fun layoutPkg(id: String): String? = sp.getString("layout_pkg_$id", null)

    fun setLayoutPkg(id: String, pkg: String) {
        sp.edit().putString("layout_pkg_$id", pkg).apply()
    }

    // ---------- TVs salvas ----------

    fun savedTvs(): List<SavedTv> = runCatching {
        json.decodeFromString<List<SavedTv>>(sp.getString("saved_tvs", "[]").orEmpty())
    }.getOrDefault(emptyList()).sortedByDescending { it.lastUsed }

    fun rememberTv(tv: SavedTv) {
        val list = savedTvs().filter { it.host != tv.host } + tv
        sp.edit().putString("saved_tvs", json.encodeToString(list)).apply()
    }

    fun forgetTv(host: String) {
        val list = savedTvs().filter { it.host != host }
        sp.edit().putString("saved_tvs", json.encodeToString(list)).apply()
        if (lastHost == host) lastHost = ""
    }
}
