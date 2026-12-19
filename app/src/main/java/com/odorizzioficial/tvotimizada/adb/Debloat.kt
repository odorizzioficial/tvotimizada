package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.data.UserMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.zip.GZIPInputStream

/*
 * Modo Limpar.
 *
 * As listas de apps que podem ser desativados vem do cleanyourtv
 * (github.com/Gathin23/cleanyourtv, MIT): cada uma foi testada numa TV de verdade.
 * As regras de seguranca (apps protegidos, como escolher a lista do modelo, os
 * grupos e o que vem marcado) foram portadas do TidyTV (github.com/jolan94/tidytv, MIT).
 * O arquivo assets/debloat_lists.json e gerado por scripts/gen_debloat.py.
 */

/** Grupos da tela de limpeza, na ordem em que aparecem. */
enum class CleanGroup(val onByDefault: Boolean) {
    ADS(true),
    PRELOADED(true),
    VOICE(false),
    CASTING(false),
    UPDATES(false),
    STREAMING(false)
}

data class DebloatEntry(
    val pkg: String,
    val group: CleanGroup,
    /** A lista marca este app para desativar (os outros ficam desmarcados). */
    val selected: Boolean,
    /** Linha comentada na lista: o dono da TV escolheu, entao vem desmarcado. */
    val optional: Boolean,
    val label: String
)

data class DebloatList(
    val id: String,
    val title: String,
    val header2: String,
    val keep: Set<String>,
    val fireOs: Boolean,
    val entries: List<DebloatEntry>
)

/** Um app que a limpeza pode desativar, como aparece na tela. */
data class CleanCandidate(
    val pkg: String,
    val label: String,
    val group: CleanGroup,
    val selected: Boolean,
    /** Veio de listas de outros modelos (nao da lista desta TV). */
    val extra: Boolean = false
)

/** O que a TV conta sobre ela (getprop), para achar a lista do modelo. */
data class DeviceProps(
    val model: String,
    val device: String,
    val product: String,
    val brand: String,
    val manufacturer: String,
    val release: String
)

data class ListMatch(val list: DebloatList, val score: Int, val overlap: Int) {
    /** Testada neste modelo (codinome ou numero do modelo no titulo da lista). */
    val exact: Boolean get() = score >= ModelMatcher.EXACT
}

object DebloatCatalog {
    @Volatile
    private var cache: List<DebloatList>? = null

    fun load(context: Context): List<DebloatList> {
        cache?.let { return it }
        // Lista em JSON puro (o Android Studio pode mexer em arquivos .gz dentro de assets).
        val text = runCatching {
            context.assets.open("debloat_lists.json").use { it.bufferedReader().readText() }
        }.recoverCatching {
            context.assets.open("debloat_lists.json.gz").use { raw -> GZIPInputStream(raw).bufferedReader().readText() }
        }.getOrElse { throw UserMessage(R.string.err_clean_lists) }
        val groups = CleanGroup.entries
        val lists = Json.parseToJsonElement(text).jsonObject["lists"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            DebloatList(
                id = o["id"]!!.jsonPrimitive.content,
                title = o["t"]?.jsonPrimitive?.content.orEmpty(),
                header2 = o["h"]?.jsonPrimitive?.content.orEmpty(),
                keep = (o["k"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }.toSet(),
                fireOs = o["f"]?.jsonPrimitive?.int == 1,
                entries = (o["e"] as? JsonArray).orEmpty().map { e ->
                    val a = e.jsonArray
                    DebloatEntry(
                        pkg = a[0].jsonPrimitive.content,
                        group = groups.getOrElse(a[1].jsonPrimitive.int) { CleanGroup.PRELOADED },
                        selected = a[2].jsonPrimitive.int == 1,
                        optional = a[3].jsonPrimitive.int == 1,
                        label = a[4].jsonPrimitive.content
                    )
                }
            )
        }
        cache = lists
        return lists
    }
}

/**
 * Escolhe a lista da TV (porta do ModelMatcher do TidyTV). O titulo da lista
 * traz o modelo, os codinomes e a versao do Android. Mesma marca com Android
 * parecido conta como "modelo parecido", nunca como exato.
 */
object ModelMatcher {
    const val EXACT = 90
    private const val SIMILAR = 20

    /** Nomes que muitas marcas usam (ex.: TCL diz so "Smart TV"): nunca bastam sozinhos. */
    private val GENERIC_MODELS = setOf(
        "tv", "smarttv", "smarttvpro", "androidtv", "googletv", "ledtv", "uhdtv", "hdtv", "4ktv", "atv", "tvbox", "box"
    )

    fun best(tv: DeviceProps, lists: List<DebloatList>, installed: Set<String>): ListMatch? =
        lists.asSequence()
            .map { l -> ListMatch(l, score(tv, l), l.entries.count { !it.optional && it.pkg in installed }) }
            .filter { it.score >= SIMILAR && it.overlap > 0 }
            .sortedWith(compareByDescending<ListMatch> { it.score }.thenByDescending { it.overlap }.thenBy { it.list.id })
            .firstOrNull()

    private fun score(tv: DeviceProps, list: DebloatList): Int {
        val titleTokens = tokens(list.title) + tokens(list.id.replace('-', ' '))
        val compactTitle = compact(list.title + " " + list.id)
        var score = 0

        val codenames = listOf(tv.device, tv.product).map { it.lowercase() }.filter { it.length >= 3 }
        if (codenames.any { it in titleTokens }) score = maxOf(score, 100)

        val brands = listOf(tv.brand, tv.manufacturer).map { it.lowercase() }.filter { it.length >= 2 }
        val brandHit = brands.any { b -> b in titleTokens || list.id.startsWith("$b-") }

        val model = compact(tv.model)
        val specific = model.length >= 4 && model !in GENERIC_MODELS && (brandHit || model.any { it.isDigit() })
        if (specific && (model in titleTokens || compactTitle.contains(model))) score = maxOf(score, 95)
        if (brandHit) {
            var similar = 40
            val major = tv.release.substringBefore('.')
            if (major.isNotEmpty() &&
                Regex("\\b(android|google) tv $major\\b|\\bandroid $major\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(list.title + " " + list.header2)
            ) similar += 20
            score = maxOf(score, similar)
        }
        return score
    }

    private fun tokens(s: String): Set<String> =
        s.lowercase().split(Regex("[^a-z0-9_]+")).filter { it.length >= 3 }.toSet()

    private fun compact(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")
}

/**
 * Apps que a limpeza nunca desativa, diga a lista o que disser (porta do
 * Protected do TidyTV): sistema, Play Store, servicos do Google, entradas de
 * TV/HDMI, controle remoto, Bluetooth, teclado, USB e telas iniciais.
 */
object CleanProtection {
    private val EXACT: Set<String> = setOf(
        "android", "com.android.vending", "com.google.android.gms", "com.google.android.gsf",
        "com.google.android.gsf.login", "com.android.systemui", "com.android.settings", "com.android.tv.settings",
        "com.android.providers.settings", "com.android.providers.tv", "com.android.providers.media",
        "com.android.providers.downloads", "com.android.externalstorage", "com.android.packageinstaller",
        "com.google.android.packageinstaller", "com.android.permissioncontroller",
        "com.google.android.permissioncontroller", "com.android.shell", "com.android.bluetooth",
        "com.android.bluetoothmidiservice", "com.android.inputdevices", "com.android.webview",
        "com.google.android.webview", "com.android.location.fused", "com.google.android.ext.services",
        "com.android.networkstack", "com.google.android.networkstack", "com.android.wifi.resources",
        "com.android.provision", "com.android.keychain", "com.android.certinstaller",
        "com.android.ext.services", "com.android.ext.shared", "com.google.android.ext.shared",
        "com.android.modulemetadata", "com.google.android.modulemetadata", "com.android.phone",
        "com.odorizzioficial.tvotimizada"
    )

    /** Assistente e atalhos do controle: podem sair, mas a limpeza nunca marca sozinha. */
    val REMOTE_ESSENTIALS: Set<String> = setOf(
        "com.google.android.katniss", "com.google.android.tv.assistant",
        "com.google.android.tv.remote.service", "com.tcl.keyhelp", "com.tcl.micmanager",
        // Abas Filmes e Programas do Google TV (sem ele ficam vazias).
        "com.google.android.videos"
    )

    private val PATTERNS = listOf(
        "tvinput", "tv.input", "tvcenter", "hdmi", "tuner", "tvsystem", "tv.framework", "tvserver",
        "inputmethod", ".ime", "leanback.ime", "keyboard",
        "bluetooth", "bt_rcu", "btrcu", "rcuservice", "autopair", "remotepair",
        "networkstack", "permissioncontroller", "packageinstaller",
        "documentsui", "android.mtp", "mtpservice", "usbstorage", "externalstorage",
        "hotkey", "globalkey", "keyhandler", "keyservice", "keymanager", "keyreceiver", "remotekey"
    )

    private val SPARE_PROVIDERS = setOf("calendar", "contacts", "userdictionary", "blockednumber")

    private fun isCore(pkg: String) =
        pkg.startsWith("com.google.android.overlay.modules") ||
            (pkg.startsWith("com.android.providers.") &&
                pkg.removePrefix("com.android.providers.").substringBefore('.') !in SPARE_PROVIDERS)

    /** Telas iniciais e a tela de configuracao do Google TV: so a troca de tela inicial mexe nelas. */
    private fun isHomeApp(pkg: String) =
        pkg in Launchers.STOCK || pkg == Launchers.SETUP_WRAITH || pkg == Launchers.FIRE_TV ||
            pkg.startsWith("com.cvte.tv.launcher")

    fun isProtected(pkg: String, live: Set<String> = emptySet(), keep: Set<String> = emptySet()): Boolean {
        val lower = pkg.lowercase()
        return pkg in EXACT || isCore(pkg) || pkg in live || pkg in keep || isHomeApp(pkg) ||
            Launchers.isProtected(pkg) || PATTERNS.any { lower.contains(it) }
    }
}

object CleanPlanner {

    private val PKG = Regex("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    /** Nome do pacote seguro para ir num comando na TV. */
    fun isValidPackage(name: String) = PKG.matches(name)

    /**
     * Apps para a tela de limpeza: os da lista desta TV (ja marcados como a lista
     * manda) e, depois, os que listas de outros modelos desativam e que existem
     * nesta TV (desmarcados, a pessoa escolhe). Sem lista do modelo, os de
     * anuncios e rastreamento que varias listas desativam ja vem marcados.
     */
    fun candidates(
        match: ListMatch?,
        catalog: List<DebloatList>,
        installed: Set<String>,
        live: Set<String>
    ): List<CleanCandidate> {
        val keepAnywhere = catalog.flatMap { it.keep }.toSet()
        val keep = match?.list?.keep.orEmpty()
        val out = LinkedHashMap<String, CleanCandidate>()

        match?.list?.entries?.forEach { e ->
            if (e.pkg !in installed || !isValidPackage(e.pkg)) return@forEach
            if (CleanProtection.isProtected(e.pkg, live, keep)) return@forEach
            val selected = e.selected && !e.optional && e.pkg !in CleanProtection.REMOTE_ESSENTIALS
            out[e.pkg] = CleanCandidate(e.pkg, AppLabels.label(e.pkg, e.label), e.group, selected)
        }

        // Quantas listas desativam cada app (para escolher os mais seguros sem lista do modelo).
        val votes = HashMap<String, Int>()
        val sample = HashMap<String, DebloatEntry>()
        for (l in catalog) for (e in l.entries) {
            if (e.optional || e.pkg !in installed) continue
            votes[e.pkg] = (votes[e.pkg] ?: 0) + 1
            if (e.pkg !in sample) sample[e.pkg] = e
        }
        for ((pkg, e) in sample) {
            if (pkg in out || pkg in keepAnywhere || !isValidPackage(pkg)) continue
            if (CleanProtection.isProtected(pkg, live, keep)) continue
            val autoPick = match == null && e.group == CleanGroup.ADS && (votes[pkg] ?: 0) >= 3 &&
                pkg !in CleanProtection.REMOTE_ESSENTIALS
            out[pkg] = CleanCandidate(pkg, AppLabels.label(pkg, e.label), e.group, autoPick, extra = match != null)
        }
        return out.values.sortedWith(compareBy({ it.extra }, { it.group.ordinal }, { it.label.lowercase() }))
    }
}
