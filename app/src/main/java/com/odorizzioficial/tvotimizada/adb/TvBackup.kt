package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Foto do estado da TV tirada antes de o app mexer em qualquer coisa.
 * Com ela o "Restaurar backup" devolve a TV exatamente como estava:
 * apps ativos/desativados, apps do sistema removidos, tela inicial padrao
 * e as configuracoes que launchers e otimizadores costumam alterar.
 */
@Serializable
data class TvBackup(
    val format: Int = 1,
    val deviceKey: String,
    val createdAt: Long,
    val brand: String = "",
    val model: String = "",
    val androidVersion: String = "",
    /** Todos os pacotes instalados para o usuario. */
    val installed: List<String> = emptyList(),
    /** Pacotes instalados pela pessoa (nao sao do sistema). */
    val thirdParty: List<String> = emptyList(),
    val disabled: List<String> = emptyList(),
    /** Tela inicial padrao (pacote/classe), se o Android informou. */
    val home: String? = null,
    /** Copia completa das configuracoes: namespace -> (chave -> valor). */
    val settings: Map<String, Map<String, String>> = emptyMap(),
    /** Usuarios/perfis da TV (id -> nome). Vazio em backups antigos. */
    val users: Map<Int, String> = emptyMap(),
    /** Nome da TV (ex.: "TV da Sala"). Vazio em backups antigos. */
    val name: String = ""
) {
    val title: String
        get() = name.takeIf { TvInfo.isRealName(it) } ?: listOf(brand.replaceFirstChar { it.uppercase() }, model)
            .filter { it.isNotBlank() }.distinct().joinToString(" ").ifBlank { "Android TV" }
}

/** Resultado do restaurar: o que a TV recusou e os apps presos como administrador. */
data class RestoreResult(val failures: List<String>, val adminBlocked: List<String>)

data class SettingChange(val namespace: String, val key: String, val from: String?, val to: String?)

/** O que muda na TV para ela voltar ao estado do backup. */
data class RestorePlan(
    val reEnable: List<String>,
    val reDisable: List<String>,
    val reinstall: List<String>,
    val settings: List<SettingChange>,
    val home: String?,
    /** Apps instalados depois do backup (so remove se a pessoa marcar). */
    val installedAfter: List<String>,
    /**
     * Perfis criados depois do backup (id -> nome), como o "perfil de trabalho"
     * que alguns launchers criam (os apps dele aparecem com uma maleta).
     */
    val removeUsers: Map<Int, String> = emptyMap()
) {
    val isEmpty: Boolean
        get() = reEnable.isEmpty() && reDisable.isEmpty() && reinstall.isEmpty() && settings.isEmpty() &&
            removeUsers.isEmpty()
}

object TvBackups {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    /**
     * Configuracoes que o restaurar devolve. A copia guarda todas, mas so estas
     * sao reescritas: as demais o proprio sistema muda o tempo todo (contadores,
     * datas, estado do Wi-Fi) e reescrever poderia atrapalhar.
     */
    private val RESTORABLE = mapOf(
        "secure" to listOf(
            "enabled_accessibility_services", "accessibility_enabled",
            "enabled_notification_listeners", "default_input_method", "enabled_input_methods",
            "screensaver_enabled", "screensaver_components", "screensaver_activate_on_sleep",
            "screensaver_activate_on_dock", "sleep_timeout"
        ),
        "global" to listOf(
            "window_animation_scale", "transition_animation_scale", "animator_duration_scale",
            "stay_on_while_plugged_in"
        ),
        "system" to listOf("screen_off_timeout")
    )

    // ---------- Arquivo ----------

    private fun dir(context: Context) = File(context.filesDir, "backups").apply { mkdirs() }

    private fun fileFor(context: Context, key: String) =
        File(dir(context), key.replace(Regex("[^A-Za-z0-9_.-]"), "_") + ".json")

    fun load(context: Context, key: String): TvBackup? =
        runCatching { decode(fileFor(context, key).readText()) }.getOrNull()

    fun save(context: Context, backup: TvBackup) {
        val file = fileFor(context, backup.deviceKey)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(encode(backup))
        tmp.renameTo(file)
    }

    fun encode(backup: TvBackup): String = json.encodeToString(TvBackup.serializer(), backup)

    fun decode(text: String): TvBackup = json.decodeFromString(TvBackup.serializer(), text)

    // ---------- Na TV ----------

    /** Identidade da TV que nao muda quando o IP muda. */
    suspend fun deviceKey(c: TvClient): String {
        val androidId = c.shell("settings get secure android_id").output.trim()
        if (androidId.isNotBlank() && androidId != "null") return "id_$androidId"
        val serial = c.shell("getprop ro.serialno").output.trim()
        if (serial.isNotBlank() && serial != "unknown") return "sn_$serial"
        return "ip_${c.info.host}"
    }

    suspend fun capture(c: TvClient, key: String): TvBackup {
        val settings = listOf("global", "secure", "system").associateWith { ns ->
            parseSettings(c.shell("settings list $ns").output)
        }
        val homeOut = runCatching {
            c.shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME").allOutput
        }.getOrDefault("")
        return TvBackup(
            deviceKey = key,
            createdAt = System.currentTimeMillis(),
            brand = c.info.brand,
            model = c.info.model,
            androidVersion = c.info.androidVersion,
            installed = Launchers.parsePackages(c.shell("pm list packages").output).sorted(),
            thirdParty = Launchers.parsePackages(c.shell("pm list packages -3").output).sorted(),
            disabled = Launchers.parsePackages(c.shell("pm list packages -d").output).sorted(),
            home = Launchers.parseComponents(homeOut).lastOrNull(),
            settings = settings,
            users = users(c),
            name = c.info.title
        )
    }

    /** Compara a TV de agora com o backup. [selfPackage] nunca e mexido. */
    suspend fun plan(c: TvClient, backup: TvBackup, selfPackage: String): RestorePlan {
        val installedNow = Launchers.parsePackages(c.shell("pm list packages").output)
        val disabledNow = Launchers.parsePackages(c.shell("pm list packages -d").output)
        val thirdNow = Launchers.parsePackages(c.shell("pm list packages -3").output)
        // Apps do sistema removidos so para o usuario (pm uninstall --user 0) continuam no aparelho.
        val removedForUser = Launchers.parsePackages(c.shell("pm list packages -u").output) - installedNow

        val wasInstalled = backup.installed.toSet()
        val wasDisabled = backup.disabled.toSet()

        val reinstall = (wasInstalled - installedNow).filter { it in removedForUser && it != selfPackage }.sorted()
        val reEnable = (disabledNow - wasDisabled).filter { it != selfPackage }.sorted()
        val reDisable = wasDisabled.filter { (it in installedNow || it in reinstall) && it !in disabledNow && it != selfPackage }.sorted()
        val installedAfter = (thirdNow - wasInstalled).filter { it != selfPackage }.sorted()

        val changes = mutableListOf<SettingChange>()
        for ((ns, keys) in RESTORABLE) {
            val now = parseSettings(c.shell("settings list $ns").output)
            val before = backup.settings[ns].orEmpty()
            for (key in keys) {
                val a = before[key]?.takeIf { it != "null" }
                val b = now[key]?.takeIf { it != "null" }
                if (a != b) changes += SettingChange(ns, key, from = b, to = a)
            }
        }

        val home = backup.home?.takeIf { comp -> comp.substringBefore('/') in (installedNow + reinstall) }
        // So compara perfis se o backup os registrou (backups antigos nao tem). O usuario 0 nunca sai.
        val removeUsers = if (backup.users.isEmpty()) emptyMap() else {
            users(c).filterKeys { it != 0 && it !in backup.users.keys }
        }
        return RestorePlan(reEnable, reDisable, reinstall, changes, home, installedAfter, removeUsers)
    }

    /** Usuarios e perfis da TV, de "pm list users" (UserInfo{0:Dono:c13} running). */
    private suspend fun users(c: TvClient): Map<Int, String> {
        val out = runCatching { c.shell("pm list users").output }.getOrDefault("")
        return Regex("""UserInfo\{(\d+):([^:}]*)""").findAll(out)
            .associate { it.groupValues[1].toInt() to it.groupValues[2].trim() }
    }

    /** Aplica o plano. [log] recebe cada comando executado. */
    suspend fun apply(
        c: TvClient,
        plan: RestorePlan,
        uninstallInstalledAfter: Boolean,
        log: (String) -> Unit
    ): RestoreResult {
        val failures = mutableListOf<String>()
        val adminBlocked = mutableListOf<String>()
        suspend fun exec(cmd: String, onFail: String) {
            log(cmd)
            val out = runCatching { c.shell(cmd).allOutput.trim() }.getOrElse { it.message.orEmpty() }
            if (out.isNotEmpty()) log(out)
            if (out.contains("Exception", true) || out.contains("Failure", true) || out.contains("Error:", true)) {
                failures += onFail
            }
        }

        // 0) Remove perfis criados depois do backup (com eles saem os apps "com maleta"
        //    e a permissao de administrador que impede desinstalar alguns launchers).
        for ((id, name) in plan.removeUsers) exec("pm remove-user $id", name.ifBlank { "user $id" })
        // 1) Volta os apps do sistema removidos e reativa o que estava ativo.
        for (pkg in plan.reinstall) exec("cmd package install-existing $pkg", pkg)
        for (pkg in plan.reEnable) exec("pm enable $pkg", pkg)
        // 2) Tela inicial padrao.
        plan.home?.let { exec("cmd package set-home-activity $it", it) }
        // 3) O que ja estava desativado antes volta a ficar desativado.
        for (pkg in plan.reDisable) exec("pm disable-user --user 0 $pkg", pkg)
        // 4) Configuracoes.
        for (s in plan.settings) {
            if (s.to == null) exec("settings delete ${s.namespace} ${s.key}", s.key)
            else exec("settings put ${s.namespace} ${s.key} ${quote(s.to)}", s.key)
        }
        // 5) Opcional: remove apps instalados depois do backup.
        if (uninstallInstalledAfter) {
            for (pkg in plan.installedAfter) {
                when (uninstall(c, pkg, log)) {
                    Uninstall.OK -> Unit
                    Uninstall.ADMIN -> adminBlocked += pkg
                    Uninstall.FAILED -> failures += pkg
                }
            }
        }
        runCatching { c.shell("input keyevent KEYCODE_HOME") }
        return RestoreResult(failures, adminBlocked)
    }

    private enum class Uninstall { OK, ADMIN, FAILED }

    /**
     * Desinstala um app. Se ele for administrador do dispositivo
     * (DELETE_FAILED_DEVICE_POLICY_MANAGER), tenta tirar a permissao de
     * administrador pelo dpm e desinstalar de novo. Alguns apps (como o Aura)
     * so podem ser removidos por eles mesmos: ai devolve ADMIN.
     */
    private suspend fun uninstall(c: TvClient, pkg: String, log: (String) -> Unit): Uninstall {
        suspend fun sh(cmd: String): String {
            log(cmd)
            val out = runCatching { c.shell(cmd).allOutput.trim() }.getOrElse { it.message.orEmpty() }
            if (out.isNotEmpty()) log(out)
            return out
        }

        var out = sh("pm uninstall $pkg")
        if (out.contains("Success")) return Uninstall.OK
        if (!out.contains("DEVICE_POLICY_MANAGER")) return Uninstall.FAILED

        val dump = runCatching { c.shell("dumpsys device_policy").output }.getOrDefault("")
        val admins = Regex(Regex.escape(pkg) + "/[A-Za-z0-9_.$]+").findAll(dump).map { it.value }.toSet()
        for (component in admins) sh("dpm remove-active-admin --user 0 $component")
        out = sh("pm uninstall $pkg")
        return if (out.contains("Success")) Uninstall.OK else Uninstall.ADMIN
    }

    private fun parseSettings(output: String): Map<String, String> =
        output.lineSequence()
            .mapNotNull { line ->
                val i = line.indexOf('=')
                if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1)
            }
            .toMap()

    /** Aspas simples para o shell da TV. */
    private fun quote(value: String) = "'" + value.replace("'", "'\\''") + "'"
}
