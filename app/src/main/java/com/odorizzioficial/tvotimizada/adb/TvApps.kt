package com.odorizzioficial.tvotimizada.adb

/** Um app instalado na TV (aba Apps). */
data class TvApp(
    val pkg: String,
    val label: String,
    /** Veio com a TV (nao pode ser desinstalado, so desativado). */
    val system: Boolean,
    val enabled: Boolean,
    /** O app nunca desativa (sistema, controle, entradas de TV...). */
    val protected: Boolean
)

object TvApps {

    /** Le os apps da TV em tres listas rapidas do pm. */
    const val LIST_ALL = "pm list packages"
    const val LIST_SYSTEM = "pm list packages -s"
    const val LIST_DISABLED = "pm list packages -d"

    fun build(
        all: Set<String>,
        system: Set<String>,
        disabled: Set<String>,
        live: Set<String>,
        names: Map<String, String> = emptyMap()
    ): List<TvApp> =
        all.filter { CleanPlanner.isValidPackage(it) }.map { pkg ->
            TvApp(
                pkg = pkg,
                // O nome que a TV mostra; sem ele, o nome conhecido pelo app.
                label = names[pkg] ?: AppLabels.label(pkg),
                system = pkg in system,
                enabled = pkg !in disabled,
                protected = CleanProtection.isProtected(pkg, live)
            )
        }.sortedWith(compareBy({ it.system }, { !AppLabels.known(it.pkg) }, { it.label.lowercase() }))
}

/** Apps de TV ao vivo (antena/canais) de cada marca, para o botao CH. */
object LiveTv {
    val PACKAGES = listOf(
        "com.tcl.tv",                   // TCL
        "com.mediatek.wwtv.tvcenter",   // TVs com MediaTek (Philips, Sharp, TCL...)
        "com.sony.dtv.tvx",             // Sony
        "com.xiaomi.mitv.tvplayer",     // Xiaomi
        "com.google.android.tv",        // Live Channels do Google
        "com.android.tv"                // TV do Android (padrao)
    )

    /** O primeiro que a TV tem, ou null (ai o CH usa a tecla TV). */
    fun find(installed: Set<String>): String? = PACKAGES.firstOrNull { it in installed }
}

/** Teclas do controle (codigos do "input keyevent" do Android). */
object RemoteKey {
    const val UP = 19
    const val DOWN = 20
    const val LEFT = 21
    const val RIGHT = 22
    const val OK = 23
    const val BACK = 4
    const val HOME = 3
    const val MENU = 82
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val MUTE = 164
    const val POWER = 26
    const val PLAY_PAUSE = 85
    const val REWIND = 89
    const val FAST_FORWARD = 90
    const val PREVIOUS = 88
    const val NEXT = 87
    const val SETTINGS = 176
    const val INPUT = 178
    const val SEARCH = 84
    /** Botao "TV": volta para a TV ao vivo (antena/canais). */
    const val TV = 170
    const val CHANNEL_UP = 166
    const val CHANNEL_DOWN = 167
    const val DELETE = 67
    const val ENTER = 66

    /**
     * Texto para o "input text": espacos viram %s e o resto vai escapado, para
     * nada ser interpretado pelo shell da TV.
     */
    fun textCommand(text: String): String? {
        val clean = text.filter { it.code in 32..126 }
        if (clean.isEmpty()) return null
        val escaped = buildString {
            for (ch in clean) {
                when {
                    ch == ' ' -> append("%s")
                    ch.isLetterOrDigit() -> append(ch)
                    else -> append('\\').append(ch)
                }
            }
        }
        return "input text $escaped"
    }
}

/** Atalho de app no controle (abre direto na TV). */
data class AppShortcut(val name: String, val packages: List<String>)

object Shortcuts {
    /** Nome trocado pela tradução de "Configurações" na tela. */
    const val SETTINGS_NAME = "@settings"

    val ALL: List<AppShortcut> = listOf(
        AppShortcut("Netflix", listOf("com.netflix.ninja")),
        AppShortcut("YouTube", listOf("com.google.android.youtube.tv", "com.amazon.firetv.youtube", "com.liskovsoft.smarttubetv", "com.teamsmart.videomanager.tv")),
        AppShortcut("Prime Video", listOf("com.amazon.amazonvideo.livingroom", "com.amazon.amazonvideo.livingroom.nvidia", "com.amazon.firebat")),
        AppShortcut("Disney+", listOf("com.disney.disneyplus")),
        AppShortcut("Max", listOf("com.wbd.stream", "com.hbo.hbonow")),
        AppShortcut("Globoplay", listOf("com.globo.globotv")),
        AppShortcut("Apple TV", listOf("com.apple.atve.androidtv.appletv", "com.apple.atve.amazon.appletv")),
        AppShortcut("Paramount+", listOf("com.cbs.ott")),
        AppShortcut("Crunchyroll", listOf("com.crunchyroll.crunchyroid")),
        AppShortcut("Spotify", listOf("com.spotify.tv.android")),
        AppShortcut("YouTube Music", listOf("com.google.android.youtube.tvmusic")),
        AppShortcut("Twitch", listOf("tv.twitch.android.app", "tv.twitch.android.viewer")),
        AppShortcut("Pluto TV", listOf("tv.pluto.android")),
        AppShortcut("Plex", listOf("com.plexapp.android")),
        AppShortcut("Kodi", listOf("org.xbmc.kodi")),
        AppShortcut("Stremio", listOf("com.stremio.one")),
        AppShortcut("Claro tv+", listOf("br.com.claro.now", "com.claro.tvmais")),
        AppShortcut("VLC", listOf("org.videolan.vlc")),
        AppShortcut("Play Store", listOf("com.android.vending")),
        AppShortcut(SETTINGS_NAME, listOf("com.android.tv.settings", "com.android.settings"))
    )

    /** Atalhos que sempre ficam (nao da para apagar): Configuracoes e Play Store. */
    val FIXED_PACKAGES = setOf("com.android.vending", "com.android.tv.settings", "com.android.settings")

    /** Nome do atalho: o conhecido (ex.: "Netflix") ou o nome do app. */
    fun nameFor(pkg: String): String =
        ALL.firstOrNull { pkg in it.packages }?.name ?: AppLabels.label(pkg)

    /** Atalhos dos apps que existem na TV, com o pacote certo de cada um. */
    fun available(installed: Set<String>): List<Pair<AppShortcut, String>> =
        ALL.mapNotNull { s -> s.packages.firstOrNull { it in installed }?.let { s to it } }
}
