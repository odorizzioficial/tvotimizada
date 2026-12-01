package com.odorizzioficial.tvotimizada.adb

/** Um app que pode ser a tela inicial (categoria HOME) na TV. */
data class LauncherItem(
    val packageName: String,
    /** Activity no formato pacote/classe, quando o Android informou. */
    val component: String?,
    val label: String,
    val kind: Kind,
    val enabled: Boolean
) {
    enum class Kind {
        /** Tela inicial de fabrica que o app sabe desativar com seguranca. */
        STOCK,

        /** Outro app do sistema (ex.: Configuracoes): o app nao mexe. */
        SYSTEM,

        /** Launcher instalado pela pessoa (Aura, tvOS Launcher, Projectivy...). */
        NEW
    }
}

object Launchers {

    /** Telas iniciais de fabrica conhecidas, com o nome que aparece no app. */
    val STOCK: Map<String, String> = linkedMapOf(
        "com.google.android.apps.tv.launcherx" to "Google TV",
        "com.google.android.tvlauncher" to "Android TV",
        "com.google.android.leanbacklauncher" to "Android TV (Leanback)",

        "com.mitv.tvhome" to "PatchWall (Xiaomi)"
    )

    /**
     * Tela de "configuracao" que algumas Google TV abrem no lugar quando a
     * tela inicial e desativada.
     */
    const val SETUP_WRAITH = "com.google.android.tungsten.setupwraith"

    /** Tela inicial da Fire TV: a Amazon nao deixa desativar, entao so aparece como "Sistema". */
    const val FIRE_TV = "com.amazon.tv.launcher"

    /**
     * Pacotes que o app nunca desativa: sistema, Configuracoes, instalador, e o
     * launcher das placas CVTE (uma TV JVC travou na inicializacao sem ele).
     */
    private val PROTECTED = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.tv.settings",
        "com.android.providers.settings", "com.android.packageinstaller", "com.google.android.packageinstaller",
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.shell",
        "com.android.vending", "com.google.android.gms", "com.android.provision", FIRE_TV
    )

    fun isProtected(pkg: String): Boolean = pkg in PROTECTED || pkg.startsWith("com.cvte.tv.launcher")

    /** Nomes amigaveis de launchers conhecidos (o resto mostra o pacote). */
    private val FRIENDLY = mapOf(
        "com.spocky.projengmenu" to "Projectivy Launcher",
        "com.wolf.firelauncher" to "Wolf Launcher",
        "com.teslacoilsw.launcher" to "Nova Launcher",
        "nl.ndsc.flauncher" to "FLauncher",
        "me.efesser.flauncher" to "FLauncher",
        "com.google.android.tungsten.setupwraith" to "Google TV Setup",
        "com.amazon.tv.launcher" to "Fire TV",
        "com.google.android.tvrecommendations" to "Android TV Core"
    )

    fun labelFor(pkg: String): String =
        STOCK[pkg] ?: FRIENDLY[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }

    /** Para onde o botao Home vai agora (pacote/classe). */
    const val RESOLVE_HOME =
        "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"

    /** Comando que lista as telas iniciais (Android 7+). */
    const val QUERY_HOME =
        "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"

    private val COMPONENT = Regex("""^\s*([A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+)/([A-Za-z0-9_.$]+)\s*$""")

    /** Le a saida do query-activities e devolve "pacote/classe" de cada tela inicial. */
    fun parseComponents(output: String): List<String> =
        output.lineSequence()
            .mapNotNull { COMPONENT.matchEntire(it)?.let { m -> "${m.groupValues[1]}/${m.groupValues[2]}" } }
            .distinct()
            .toList()

    /** Le a saida de "pm list packages" (linhas "package:nome"). */
    fun parsePackages(output: String): Set<String> =
        output.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()
}
