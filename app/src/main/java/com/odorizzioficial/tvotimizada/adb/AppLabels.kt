package com.odorizzioficial.tvotimizada.adb

import androidx.compose.ui.graphics.Color

/**
 * Nomes legiveis para pacotes (a TV so informa o nome do pacote pelo ADB).
 * A maior parte dos nomes veio do TidyTV (github.com/jolan94/tidytv, MIT).
 */
object AppLabels {

    private val EXACT: Map<String, String> = mapOf(
        "com.globo.globotv" to "Globoplay",
        "br.com.claro.now" to "Claro tv+",
        "com.claro.tvmais" to "Claro tv+",
        "com.disney.starplus" to "Star+",
        "com.hbo.hbonow" to "HBO Max",
        "com.google.android.youtube.tvunplugged" to "YouTube TV",
        "org.xbmc.kodi" to "Kodi",
        "com.stremio.one" to "Stremio",
        "com.amazon.amazonvideo.livingroom.nvidia" to "Prime Video",
        "com.mxtech.videoplayer.ad" to "MX Player",
        "org.videolan.vlc" to "VLC",
        "com.spocky.projengmenu" to "Projectivy Launcher",
        "me.efesser.flauncher" to "FLauncher",
        "nl.ndsc.flauncher" to "FLauncher",
        "com.overdevs.at4k" to "AT4K Launcher",
        "com.klevico.monet" to "Monet Launcher",
        "com.odorizzioficial.tvotimizada" to "TV Otimizada",
        "com.android.vending" to "Google Play Store",
        "com.google.android.gms" to "Google Play services",
        "com.google.android.gsf" to "Google Services Framework",
        "com.google.android.webview" to "Android System WebView",
        "com.google.android.tts" to "Google Text-to-speech",
        "com.google.android.inputmethod.latin" to "Gboard keyboard",
        "com.google.android.tv.assistant" to "Google Assistant (TV)",
        "com.google.android.tv.remote.service" to "Remote control service",
        "com.google.android.partnersetup" to "Google partner setup",
        "com.google.android.onetimeinitializer" to "One-time setup",
        "com.google.android.syncadapters.calendar" to "Calendar sync",
        "com.google.android.apps.nbu.smartconnect.tv" to "Google TV phone connect",
        "com.google.android.packageinstaller" to "Package installer",
        "com.google.android.permissioncontroller" to "Permission controller",
        "com.google.android.ext.services" to "Android services",
        "com.google.android.sss.authbridge" to "Sign-in bridge",
        "com.google.android.tv.frameworkpackagestubs" to "Framework stubs",
        "android.autoinstalls.config.google.gtvpai" to "Partner app auto-installs",
        "com.android.tv.settings" to "TV Settings",
        "com.android.systemui" to "System UI",
        "com.android.bluetooth" to "Bluetooth",
        "com.android.printspooler" to "Print services",
        "com.android.providers.tv" to "TV channels storage",
        "com.android.providers.media.module" to "Media storage",
        "com.android.providers.calendar" to "Calendar storage",
        "com.android.providers.contacts" to "Contacts storage",
        "com.android.dreams.basic" to "Basic screensaver",
        "com.android.htmlviewer" to "HTML viewer",
        "com.android.captiveportallogin" to "Wi-Fi sign-in pages",
        "com.android.backupconfirm" to "Backup confirmation",
        "com.android.sharedstoragebackup" to "Shared storage backup",
        "com.android.wallpaperbackup" to "Wallpaper backup",
        "com.android.localtransport" to "Local backup transport",
        "com.android.cts.ctsshim" to "Test shim (CTS)",
        "com.android.cts.priv.ctsshim" to "Test shim (CTS)",
        "com.android.hotspot2.osulogin" to "Hotspot 2.0 sign-in",
        "com.android.pacprocessor" to "Proxy auto-config",
        "com.android.proxyhandler" to "Proxy handler",
        "com.android.statementservice" to "App link verifier",
        "com.android.vpndialogs" to "VPN dialogs",
        "com.android.companiondevicemanager" to "Companion device manager",
        "com.android.soundpicker" to "Sound picker",
        "com.android.se" to "Secure element",
        "com.android.settings.intelligence" to "Settings search",
        "com.dolby.android.audio.service" to "Dolby audio",
        "com.tcl.guard" to "TGuard (device-use tracking)",
        "com.tcl.ttvs" to "TCL analytics and updater",
        "com.tcl.usercenter" to "TCL account",
        "com.tcl.esticker" to "TCL retail sticker",
        "com.tcl.messagebox" to "TCL messages and promos",
        "com.tcl.partnercustomizer" to "TCL home rows",
        "com.tcl.useragreement" to "TCL user agreement",
        "com.tcl.waterfall.overseas" to "TCL content waterfall",
        "com.tcl.hotelmenu" to "TCL hotel mode",
        "com.tcl.dashboard" to "TCL home panel",
        "com.tcl.android.webview" to "TCL web view",
        "com.tcl.t_solo" to "T-Solo (Bluetooth listening)",
        "com.tcl.ui_mediaCenter" to "TCL media player",
        "com.tcl.smartalexa" to "TCL Alexa",
        "com.tcl.copydatatotv" to "TCL copy-data-to-TV",
        "com.tcl.common.shortcutmenu" to "TCL shortcut menu",
        "com.tcl.tv" to "TCL TV service",
        "com.tcl.settings" to "TCL settings",
        "com.tcl.system.server" to "TCL system server",
        "com.tcl.tvinput" to "TCL TV input",
        "com.tcl.inputmethod.international" to "TCL keyboard",
        "com.tcl.autopair" to "TCL remote pairing",
        "com.tcl.factory.view" to "TCL factory menu",
        "com.tcl.initsetup" to "TCL first setup",
        "com.tcl.keyhelp" to "TCL remote key helper",
        "com.tcl.micmanager" to "TCL mic manager",
        "com.tcl.providers.config" to "TCL config storage",
        "com.tcl.suspension" to "TCL floating button",
        "com.tcl.tcl_bt_rcu_service" to "TCL Bluetooth remote",
        "com.tcl.channelplus" to "TCL Live channels",
        "com.netflix.ninja" to "Netflix",
        "com.google.android.youtube.tv" to "YouTube",
        "com.google.android.youtube.tvmusic" to "YouTube Music",
        "com.google.android.youtube.tvkids" to "YouTube Kids",
        "com.amazon.amazonvideo.livingroom" to "Prime Video",
        "com.disney.disneyplus" to "Disney+",
        "com.hulu.livingroomplus" to "Hulu",
        "com.wbd.stream" to "Max",
        "in.startv.hotstar" to "JioHotstar",
        "com.spotify.tv.android" to "Spotify",
        "tv.twitch.android.app" to "Twitch",
        "tv.twitch.android.viewer" to "Twitch",
        "com.plexapp.android" to "Plex",
        "com.peacocktv.peacockandroid" to "Peacock",
        "com.cbs.ott" to "Paramount+",
        "com.tubitv" to "Tubi",
        "tv.pluto.android" to "Pluto TV",
        "com.crunchyroll.crunchyroid" to "Crunchyroll",
        "com.dazn" to "DAZN",
        "com.apple.atve.androidtv.appletv" to "Apple TV",
        "com.google.android.videos" to "Google TV store",
        "com.google.android.play.games" to "Play Games",
        "com.google.android.katniss" to "Google Assistant",
        "com.google.android.apps.mediashell" to "Chromecast built-in",
        "com.google.android.feedback" to "Google Feedback",
        "com.google.android.marvin.talkback" to "TalkBack",
        "com.google.android.apps.tv.dreamx" to "Ambient mode",
        "com.google.android.tvrecommendations" to "Google recommendations",
        "com.google.android.backdrop" to "Backdrop screensaver",
        "com.amazon.alexa.tv" to "Alexa",
        "com.facebook.katana" to "Facebook",
        "com.facebook.appmanager" to "Facebook App Manager",
        "com.facebook.system" to "Facebook services",
        "com.samba.tv" to "Samba TV",
        "com.google.android.apps.tv.launcherx" to "Google TV home screen",
        "com.google.android.tvlauncher" to "Android TV home screen",
        "com.google.android.leanbacklauncher" to "Android TV home screen",
        "com.google.android.tungsten.setupwraith" to "Google TV setup"
    )

    private val GENERIC = setOf("com", "org", "net", "tv", "android", "app", "google", "apps", "service", "services")

    /** Nome curto: o conhecido, senao a nota da lista, senao as ultimas palavras do pacote. */
    fun label(pkg: String, note: String = ""): String {
        EXACT[pkg]?.let { return it }
        Launchers.STOCK[pkg]?.let { return it }
        val fromNote = note.split(Regex("[,;(]| - | -- ")).first().trim()
        if (fromNote.length in 3..40 && !fromNote.contains("re-enable", ignoreCase = true)) {
            return fromNote.replaceFirstChar { it.uppercase() }
        }
        val parts = pkg.split('.').filterNot { it in GENERIC }
        val tail = parts.takeLast(2).joinToString(" ") { it.replace('_', ' ') }
        return tail.replaceFirstChar { it.uppercase() }.ifBlank { pkg }
    }

    fun known(pkg: String) = pkg in EXACT

    /** Duas letras para o icone redondo. */
    fun initials(label: String): String =
        label.split(Regex("[^\\p{L}\\p{N}+]+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

    /** Cor do icone: a da marca quando conhecida, senao uma cor fixa pelo nome do pacote. */
    fun color(pkg: String): Color {
        BRAND_COLORS.entries.firstOrNull { pkg.startsWith(it.key) }?.let { return it.value }
        val palette = listOf(
            Color(0xFF6366F1), Color(0xFF22D3EE), Color(0xFFA855F7), Color(0xFF34D399),
            Color(0xFFFB7185), Color(0xFFFBBF24), Color(0xFF60A5FA), Color(0xFFF472B6)
        )
        return palette[(pkg.hashCode() and 0x7fffffff) % palette.size]
    }

    private val BRAND_COLORS: Map<String, Color> = linkedMapOf(
        "com.netflix" to Color(0xFFE50914),
        "com.google.android.youtube" to Color(0xFFFF0000),
        "com.amazon.amazonvideo" to Color(0xFF00A8E1),
        "com.disney" to Color(0xFF113CCF),
        "com.wbd.stream" to Color(0xFF5822B4),
        "com.hbo" to Color(0xFF5822B4),
        "com.globo" to Color(0xFFFF4F1F),
        "com.spotify" to Color(0xFF1DB954),
        "tv.twitch" to Color(0xFF9146FF),
        "com.plexapp" to Color(0xFFE5A00D),
        "com.crunchyroll" to Color(0xFFF47521),
        "com.apple.atve" to Color(0xFF3A3A3C),
        "tv.pluto" to Color(0xFFFFF200),
        "com.cbs.ott" to Color(0xFF0064FF),
        "org.xbmc.kodi" to Color(0xFF17B2E7),
        "com.tcl." to Color(0xFFE4002B),
        "com.sony." to Color(0xFF5865F2),
        "com.mitv." to Color(0xFFFF6900),
        "com.xiaomi." to Color(0xFFFF6900),
        "com.google." to Color(0xFF4285F4),
        "com.android." to Color(0xFF3DDC84)
    )
}
