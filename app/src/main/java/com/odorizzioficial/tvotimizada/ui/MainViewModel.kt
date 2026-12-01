package com.odorizzioficial.tvotimizada.ui

import android.app.Application
import androidx.annotation.StringRes
import com.odorizzioficial.tvotimizada.R
import com.odorizzioficial.tvotimizada.data.UserMessage
import com.odorizzioficial.tvotimizada.data.DownloadsBackup
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.odorizzioficial.tvotimizada.adb.LauncherItem
import com.odorizzioficial.tvotimizada.adb.Launchers
import com.odorizzioficial.tvotimizada.adb.TvClient
import com.odorizzioficial.tvotimizada.adb.TvInfo
import com.odorizzioficial.tvotimizada.adb.TvScanner
import com.odorizzioficial.tvotimizada.adb.FoundTv
import com.odorizzioficial.tvotimizada.adb.RestorePlan
import com.odorizzioficial.tvotimizada.adb.TvBackup
import com.odorizzioficial.tvotimizada.adb.TvBackups
import com.odorizzioficial.tvotimizada.data.ApkSource
import com.odorizzioficial.tvotimizada.data.PickedApk
import com.odorizzioficial.tvotimizada.data.Prefs
import com.odorizzioficial.tvotimizada.data.UpdateChecker
import com.odorizzioficial.tvotimizada.data.UpdateInfo
import com.odorizzioficial.tvotimizada.data.UpdateInstaller
import com.odorizzioficial.tvotimizada.data.UpdateResult
import com.odorizzioficial.tvotimizada.data.UpdateError
import com.odorizzioficial.tvotimizada.data.LocaleHelper
import dadb.AdbAuthException
import dadb.AdbConnectException
import dadb.InstallResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ConnState {
    data object Disconnected : ConnState
    data object Connecting : ConnState
    data class Connected(val info: TvInfo) : ConnState
    data class Error(val message: String) : ConnState
    /** A conexao caiu e nao deu para refazer sozinho: aviso laranja para reconectar. */
    data class Lost(val message: String) : ConnState
}

/** Campos da tela de pareamento (o que a TV mostra em "Parear dispositivo com codigo"). */
data class PairingForm(
    val open: Boolean = false,
    val host: String = "",
    val pairPort: String = "",
    val code: String = "",
    val connectPort: String = ""
)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data object Available : UpdateStatus
    data class Failed(val message: String) : UpdateStatus
}

/** Andamento de uma tarefa longa (instalar, ajustar a tela inicial...). */
sealed interface Task {
    data object Idle : Task
    data class Running(val label: String, val progress: Float = -1f) : Task
    data class Done(val message: String) : Task
    data class Failed(val message: String) : Task
}

data class UiState(
    val host: String = "",
    val port: String = "5555",
    val conn: ConnState = ConnState.Disconnected,
    val scanning: Boolean = false,
    val scanDone: Boolean = false,
    val found: List<FoundTv> = emptyList(),
    val apk: PickedApk? = null,
    val apkUrl: String = "",
    val install: Task = Task.Idle,
    val launchers: List<LauncherItem>? = null,
    val launcherTask: Task = Task.Idle,
    /** A tela de configuracao do Google TV existe nesta TV? */
    val wraithPresent: Boolean = false,
    val wraithDisabled: Boolean = false,
    val log: List<String> = emptyList(),
    /** Tela de pareamento da "Depuracao sem fio". */
    val pairing: PairingForm = PairingForm(),
    /** Backup desta TV (feito sozinho na primeira conexao, antes de qualquer mudanca). */
    val backup: TvBackup? = null,
    val backupTask: Task = Task.Idle,
    /** Pasta do celular onde a copia do backup foi salva (Download/...). */
    val backupSavedTo: String? = null,
    /** Resumo do que muda ao restaurar; aparece antes de confirmar. */
    val plan: RestorePlan? = null,
    val uninstallInstalledAfter: Boolean = false,
    val update: UpdateInfo? = null,
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val installedVersion: String = "",
    val runningOnTv: Boolean = false,
    /** Ultimo app instalado (pacote, nome) para o botao "Abrir na TV". */
    val lastInstalled: Pair<String, String>? = null
) {
    val connected: TvInfo? get() = (conn as? ConnState.Connected)?.info
    val busy: Boolean
        get() = conn is ConnState.Connecting || install is Task.Running || launcherTask is Task.Running ||
            backupTask is Task.Running
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context = app.applicationContext
    private val prefs = Prefs(context)
    private val updateChecker = UpdateChecker(context)

    private val _state = MutableStateFlow(
        UiState(
            host = prefs.lastHost,
            port = prefs.lastPort.toString(),
            installedVersion = updateChecker.installedVersion(),
            runningOnTv = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var client: TvClient? = null
    private val adbLock = Mutex()
    private var scanJob: Job? = null
    private var deviceKey: String? = null
    private var keepAliveJob: Job? = null

    init {
        checkForUpdate()
    }

    // ---------- Conexao ----------

    fun setHost(value: String) = _state.update { it.copy(host = value.trim()) }
    fun setPort(value: String) = _state.update { it.copy(port = value.filter(Char::isDigit).take(5)) }

    fun scan() {
        if (_state.value.scanning) return
        scanJob = viewModelScope.launch {
            _state.update { it.copy(scanning = true, scanDone = false, found = emptyList()) }
            val port = _state.value.port.toIntOrNull() ?: TvClient.DEFAULT_PORT
            val found = runCatching {
                TvScanner.scan(context, port) { raw ->
                    val tv = withKnownName(raw)
                    _state.update { s ->
                        s.copy(found = (s.found.filter { it.host != tv.host } + tv).sortedBy { lastOctet(it.host) })
                    }
                }
            }.getOrDefault(emptyList()).map { withKnownName(it) }
            _state.update { it.copy(scanning = false, scanDone = true, found = found) }
            val usable = found.filter { !it.wirelessOnly }
            if (usable.size == 1 && _state.value.connected == null) {
                setHost(usable.first().host)
            }
            log(
                if (found.isEmpty()) str(R.string.log_scan_none)
                else str(R.string.log_scan_found, found.joinToString { tv ->
                    listOfNotNull(tv.name, tv.host, if (tv.wirelessOnly) "wireless-only" else null).joinToString(" · ")
                })
            )
        }
    }

    /** Se a rede nao anunciou o nome, usa o nome salvo da ultima conexao com essa TV. */
    private fun withKnownName(tv: FoundTv): FoundTv =
        if (TvInfo.isRealName(tv.name)) tv.also { prefs.setTvName(it.host, it.name!!) }
        else tv.copy(name = prefs.tvName(tv.host))

    fun connect(hostOverride: String? = null) {
        val host = (hostOverride ?: _state.value.host).trim()
        val port = _state.value.port.toIntOrNull() ?: TvClient.DEFAULT_PORT
        if (host.isEmpty()) {
            _state.update { it.copy(conn = ConnState.Error(str(R.string.err_type_ip))) }
            return
        }
        viewModelScope.launch {
            disconnectSilently()
            _state.update {
                it.copy(
                    host = host, conn = ConnState.Connecting, launchers = null, launcherTask = Task.Idle,
                    backup = null, backupTask = Task.Idle, plan = null
                )
            }
            try {
                val c = openTv(host, port) ?: return@launch
                onConnected(c)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                _state.update { it.copy(conn = ConnState.Error(msg)) }
                log("⚠ $msg")
            }
        }
    }

    /** Depois de conectar (porta 5555 ou sem fio): backup, telas iniciais e conferencia periodica. */
    private suspend fun onConnected(c: TvClient) {
        client = c
        c.onReconnected = { log(str(R.string.log_reconnected)) }
        // Nome da TV: o que ela mesma informou, senao o anunciado na rede (Chromecast) ou o da ultima vez.
        if (!TvInfo.isRealName(c.info.name)) {
            val known = _state.value.found.firstOrNull { it.host == c.info.host }?.name ?: prefs.tvName(c.info.host)
            if (TvInfo.isRealName(known)) c.info = c.info.copy(name = known!!)
        }
        prefs.setTvName(c.info.host, c.info.title)
        prefs.lastHost = c.info.host
        if (c.info.wireless) prefs.setWirelessPort(c.info.host, c.info.port) else prefs.lastPort = c.info.port
        startKeepAlive(c)
        _state.update { it.copy(conn = ConnState.Connected(c.info), pairing = it.pairing.copy(open = false, code = "")) }
        log(str(R.string.log_connected, c.info.title, c.info.androidVersion))
        prepareBackup(c)
        refreshLaunchers()
    }

    /**
     * Abre a conexao: primeiro a porta 5555 (o jeito de sempre). Se a TV so tiver a
     * "Depuracao sem fio", usa ela: direto, se ja foi pareada (procurando a porta nova
     * se mudou), ou abre a tela de pareamento ja preenchida. Null = esperando o pareamento.
     */
    private suspend fun openTv(host: String, port: Int): TvClient? {
        val found = _state.value.found.firstOrNull { it.host == host }
        val saved = prefs.wirelessPort(host)
        if (found?.wirelessOnly != true) {
            log("adb connect $host:$port")
            try {
                return TvClient.connect(context, host, port)
            } catch (e: AdbConnectException) {
                // Porta 5555 fechada: se ja pareamos por "sem fio", tenta por la;
                // se nunca pareamos, ja deixa a tela de pareamento aberta.
                if (saved == null) {
                    if (e.cause is java.net.ConnectException) openPairing(host, null, null)
                    throw e
                }
            }
        }
        if (saved == null) {
            // Nunca pareada: abre o pareamento com o que a busca ja achou.
            openPairing(host, found?.pairPort, found?.tlsPort)
            _state.update { it.copy(conn = ConnState.Error(str(R.string.err_need_pairing))) }
            return null
        }
        val tried = mutableSetOf<Int>()
        for (p in listOfNotNull(found?.tlsPort, saved)) {
            if (!tried.add(p)) continue
            tryWireless(host, p)?.let { return it }
        }
        // A porta muda quando a depuracao sem fio e religada: procura a nova na rede.
        val (fresh, pairPort) = TvScanner.findWirelessPorts(context, host)
        if (fresh != null && tried.add(fresh)) tryWireless(host, fresh)?.let { return it }
        openPairing(host, pairPort, fresh)
        throw UserMessage(R.string.err_wireless_connect)
    }

    private suspend fun tryWireless(host: String, port: Int): TvClient? {
        log("adb connect $host:$port (wireless)")
        return try {
            TvClient.connectWireless(context, host, port)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("⚠ ${e.javaClass.simpleName}")
            null
        }
    }

    // ---------- Depuracao sem fio (pareamento com codigo) ----------

    fun togglePairing() = _state.update {
        it.copy(pairing = it.pairing.copy(open = !it.pairing.open, host = it.pairing.host.ifBlank { it.host }))
    }

    fun updatePairing(form: PairingForm) = _state.update { it.copy(pairing = form) }

    private fun openPairing(host: String, pairPort: Int?, connectPort: Int?) = _state.update {
        it.copy(
            pairing = it.pairing.copy(
                open = true,
                host = host,
                pairPort = pairPort?.toString() ?: it.pairing.pairPort,
                connectPort = connectPort?.toString() ?: it.pairing.connectPort
            )
        )
    }

    /** Pareia com o codigo da TV e ja conecta. */
    fun pairAndConnect() {
        val form = _state.value.pairing
        val host = form.host.trim()
        val pairPort = form.pairPort.trim().toIntOrNull()
        val code = form.code.filter { it.isDigit() }
        if (host.isEmpty() || pairPort == null || code.length != 6) {
            _state.update { it.copy(conn = ConnState.Error(str(R.string.err_pair_fields))) }
            return
        }
        viewModelScope.launch {
            disconnectSilently()
            _state.update {
                it.copy(host = host, conn = ConnState.Connecting, launchers = null, launcherTask = Task.Idle,
                    backup = null, backupTask = Task.Idle, plan = null)
            }
            try {
                log("adb pair $host:$pairPort")
                TvClient.pair(context, host, pairPort, code)
                log(str(R.string.log_paired))
                val connectPort = form.connectPort.trim().toIntOrNull()
                    ?: _state.value.found.firstOrNull { it.host == host }?.tlsPort
                    ?: TvScanner.findWirelessPorts(context, host).first
                    ?: throw UserMessage(R.string.err_need_connect_port)
                prefs.setWirelessPort(host, connectPort)
                val c = tryWireless(host, connectPort) ?: run {
                    val (fresh, _) = TvScanner.findWirelessPorts(context, host)
                    fresh?.takeIf { it != connectPort }?.let { tryWireless(host, it) }
                } ?: throw UserMessage(R.string.err_wireless_connect)
                onConnected(c)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                _state.update { it.copy(conn = ConnState.Error(msg)) }
                log("⚠ $msg")
            }
        }
    }

    fun disconnect() {
        disconnectSilently()
        _state.update {
            it.copy(conn = ConnState.Disconnected, launchers = null, launcherTask = Task.Idle, backup = null, backupTask = Task.Idle, plan = null)
        }
    }

    /**
     * A cada 20 s confere se a TV ainda responde. O [TvClient] ja refaz a
     * conexao sozinho; se nem assim der, mostra o aviso laranja para reconectar.
     */
    private fun startKeepAlive(c: TvClient) {
        keepAliveJob?.cancel()
        keepAliveJob = viewModelScope.launch {
            while (true) {
                delay(20_000)
                if (client !== c) return@launch
                if (_state.value.busy || adbLock.isLocked) continue
                val ok = adbLock.withLock { c.ping() }
                if (!ok && client === c) {
                    connectionLost()
                    return@launch
                }
            }
        }
    }

    private fun connectionLost() {
        client?.close()
        client = null
        deviceKey = null
        log("⚠ " + str(R.string.conn_lost_banner))
        _state.update { it.copy(conn = ConnState.Lost(str(R.string.conn_lost_banner)), launchers = null) }
    }

    fun reconnect() = connect(_state.value.host)

    private fun disconnectSilently() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        client?.close()
        client = null
        deviceKey = null
    }

    // ---------- Instalar APK ----------

    fun pickApk(uri: Uri) {
        _state.update { it.copy(apk = ApkSource.describe(context, uri), install = Task.Idle) }
    }

    fun setApkUrl(value: String) = _state.update { it.copy(apkUrl = value.trim()) }

    fun useUrl() {
        val url = ApkSource.normalizeUrl(_state.value.apkUrl) ?: run {
            _state.update { it.copy(install = Task.Failed(str(R.string.err_link_https))) }
            return
        }
        _state.update { it.copy(apk = ApkSource.fromUrl(url), install = Task.Idle) }
    }

    fun clearApk() = _state.update { it.copy(apk = null, install = Task.Idle) }

    fun clearApkUrl() = _state.update { it.copy(apkUrl = "", install = if (it.install is Task.Running) it.install else Task.Idle) }

    /** Abre a pasta do backup no app de arquivos do celular. False = nao deu. */
    fun openBackupFolder(): Boolean {
        val backup = _state.value.backup ?: return false
        val path = _state.value.backupSavedTo ?: DownloadsBackup.folderFor(backup)
        return DownloadsBackup.openFolder(context, path)
    }

    fun backupFolderPath(): String =
        _state.value.backupSavedTo ?: _state.value.backup?.let { DownloadsBackup.folderFor(it) }.orEmpty()

    fun installOnTv() {
        val apk = _state.value.apk ?: return
        val c = client ?: run {
            _state.update { it.copy(install = Task.Failed(str(R.string.err_connect_first))) }
            return
        }
        viewModelScope.launch {
            try {
                var label = str(if (apk.url != null) R.string.downloading_apk else R.string.preparing_apk)
                _state.update { it.copy(install = Task.Running(label)) }
                val abis = runCatching { adbLock.withLock { c.abis() } }.getOrDefault(emptyList())
                val file = ApkSource.materialize(
                    context, apk, abis,
                    onResolved = { asset ->
                        // Link do repositorio: mostra qual APK do release foi escolhido.
                        label = str(R.string.downloading_from_github, asset.name, asset.tag)
                        log("GitHub: ${asset.tag} → ${asset.name}")
                        _state.update { s ->
                            s.copy(apk = s.apk?.copy(name = asset.name, sizeBytes = asset.size), install = Task.Running(label))
                        }
                    }
                ) { p ->
                    _state.update { s -> s.copy(install = Task.Running(label, p)) }
                }
                _state.update { it.copy(install = Task.Running(str(R.string.installing_tv))) }
                log(if (file.isSplit) "adb install-multiple -r ${apk.name} (${file.apks.size} partes)" else "adb install -r ${apk.name}")
                val result = adbLock.withLock {
                    requireBackup(c)
                    installWithFixes(c, file)
                }
                ApkSource.cleanup(context)
                when (result) {
                    is InstallResult.Success -> {
                        log("Success")
                        val name = file.label ?: _state.value.apk?.name ?: apk.name
                        val pkg = file.packageName
                        // Confere na TV se o app esta mesmo la (e visivel); se nao, conserta.
                        val check = if (pkg != null) {
                            adbLock.withLock {
                                verifyInstalled(c, pkg).also { if (it != Verify.MISSING) allowBackground(c, pkg) }
                            }
                        } else Verify.OK
                        _state.update {
                            it.copy(
                                install = when (check) {
                                    Verify.OK -> Task.Done(str(R.string.installed_ok, name))
                                    Verify.FIXED -> Task.Done(str(R.string.install_fixed, name))
                                    Verify.MISSING -> Task.Failed(str(R.string.install_not_found, name))
                                },
                                lastInstalled = if (pkg != null && check != Verify.MISSING) pkg to name else null,
                                // Instalou: limpa o link para o proximo app.
                                apkUrl = if (check != Verify.MISSING) "" else it.apkUrl
                            )
                        }
                        refreshLaunchers()
                    }

                    is InstallResult.Failure -> {
                        val reason = result.reason.trim().ifBlank { str(R.string.unknown_error) }
                        _state.update { it.copy(install = Task.Failed(explainInstallError(reason))) }
                        log("⚠ $reason")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                ApkSource.cleanup(context)
                val msg = friendlyError(t)
                _state.update { it.copy(install = Task.Failed(msg)) }
                log("⚠ $msg")
                markLostIfClosed(t)
            }
        }
    }

    /**
     * Instala e corrige sozinho os dois erros mais comuns em TV:
     * pouco espaco (limpa o cache dos apps, que se refaz sozinho) e a verificacao
     * do Google que recusa APKs de fora (desliga so durante esta instalacao).
     */
    private suspend fun installWithFixes(c: TvClient, file: com.odorizzioficial.tvotimizada.data.PreparedApk): InstallResult {
        var result = c.install(file)
        val reason = (result as? InstallResult.Failure)?.reason.orEmpty()
        if ("INSUFFICIENT_STORAGE" in reason || reason.contains("not enough space", true)) {
            sh(c, "pm trim-caches 999G")
            result = c.install(file)
        } else if ("VERIFICATION_FAILURE" in reason) {
            val before = runCatching { c.shell("settings get global verifier_verify_adb_installs").allOutput.trim() }.getOrDefault("1")
            sh(c, "settings put global verifier_verify_adb_installs 0")
            try {
                result = c.install(file)
            } finally {
                sh(c, "settings put global verifier_verify_adb_installs ${if (before == "0") "0" else "1"}")
            }
        }
        return result
    }

    private enum class Verify { OK, FIXED, MISSING }

    /**
     * Depois do "Success": confere se o pacote existe para o usuario da TV e se
     * nao ficou desativado, escondido ou suspenso (por exemplo por outro app
     * administrador). Se ficou, reativa.
     */
    private suspend fun verifyInstalled(c: TvClient, pkg: String): Verify {
        suspend fun sh(cmd: String): String {
            log(cmd)
            val out = runCatching { c.shell(cmd).allOutput.trim() }.getOrElse { it.message.orEmpty() }
            if (out.isNotEmpty()) log(out.lines().take(6).joinToString(" | "))
            return out
        }
        fun installed(out: String) = Launchers.parsePackages(out).contains(pkg)

        var fixed = false
        if (!installed(sh("pm list packages $pkg"))) {
            // Instalado so para outro usuario/perfil da TV: traz para o usuario principal.
            sh("cmd package install-existing $pkg")
            if (!installed(sh("pm list packages $pkg"))) return Verify.MISSING
            fixed = true
        }
        if (installed(c.shell("pm list packages -d $pkg").output)) {
            sh("pm enable $pkg"); fixed = true
        }
        val dump = runCatching { c.shell("dumpsys package $pkg").output }.getOrDefault("")
        if (Regex("""hidden=true""").containsMatchIn(dump)) {
            sh("pm unhide $pkg"); fixed = true
        }
        if (Regex("""suspended=true""").containsMatchIn(dump)) {
            sh("pm unsuspend $pkg"); fixed = true
        }
        return if (fixed) Verify.FIXED else Verify.OK
    }

    /**
     * Libera o app para rodar em segundo plano, em qualquer marca: as travas de
     * inicio automatico de fabricantes (TCL, Xiaomi e outras usam AUTO_START /
     * APP_AUTO_START), a restricao de segundo plano do Android, a economia de
     * bateria (Doze) e o grupo de espera do app. Cada TV so aceita parte dessas
     * opcoes; as que ela nao conhece sao ignoradas sem erro.
     */
    private suspend fun allowBackground(c: TvClient, pkg: String) {
        val commands = listOf(
            "appops set $pkg AUTO_START allow",
            "appops set $pkg APP_AUTO_START allow",
            "appops set $pkg RUN_IN_BACKGROUND allow",
            "appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "cmd deviceidle whitelist +$pkg",
            "am set-standby-bucket $pkg active"
        )
        var accepted = 0
        for (cmd in commands) {
            val out = runCatching { c.shell(cmd).allOutput.trim() }.getOrElse { it.message.orEmpty() }
            val ok = !out.contains("Unknown", true) && !out.contains("Error", true) &&
                !out.contains("Exception", true) && !out.contains("not found", true)
            if (ok) {
                accepted++
                log(cmd)
            }
        }
        log(str(R.string.log_background, pkg, accepted, commands.size))
    }

    /** Abre o ultimo app instalado na TV (pelo icone da TV, do celular ou como tela inicial). */
    fun openOnTv() {
        val c = client ?: return
        val (pkg, name) = _state.value.lastInstalled ?: return
        viewModelScope.launch {
            try {
                val opened = adbLock.withLock {
                    var ok = false
                    for (category in listOf("android.intent.category.LEANBACK_LAUNCHER", "android.intent.category.LAUNCHER")) {
                        val cmd = "monkey -p $pkg -c $category 1"
                        log(cmd)
                        val out = c.shell(cmd).allOutput
                        if (!out.contains("No activities found", true) && !out.contains("aborted", true)) { ok = true; break }
                    }
                    if (!ok) {
                        // Launcher sem icone: abre a tela inicial dele direto.
                        _state.value.launchers?.firstOrNull { it.packageName == pkg }?.component?.let { comp ->
                            log("am start -n $comp")
                            ok = !c.shell("am start -n $comp").allOutput.contains("Error", true)
                        }
                    }
                    ok
                }
                if (!opened) _state.update { it.copy(install = Task.Failed(str(R.string.open_failed, name))) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(install = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    // ---------- Tela inicial ----------


    fun refreshLaunchers() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(launcherTask = Task.Running(str(R.string.reading_launchers))) }
            try {
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update { it.copy(launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, launcherTask = Task.Idle) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                _state.update { it.copy(launcherTask = Task.Failed(msg)) }
                markLostIfClosed(t)
            }
        }
    }

    private data class LauncherScan(val items: List<LauncherItem>, val wraithPresent: Boolean, val wraithDisabled: Boolean)

    private suspend fun readLaunchers(c: TvClient): LauncherScan {
        val home = Launchers.parseComponents(c.shell(Launchers.QUERY_HOME).allOutput)
        val all = Launchers.parsePackages(c.shell("pm list packages").output)
        val system = Launchers.parsePackages(c.shell("pm list packages -s").output)
        val disabled = Launchers.parsePackages(c.shell("pm list packages -d").output)
        val ours = prefs.disabledBy(c.info.host)

        val enabledHome = home.associateBy { it.substringBefore('/') }
        val packages = LinkedHashSet<String>()
        packages += enabledHome.keys
        // Telas iniciais desativadas nao aparecem no query-activities: inclui as conhecidas e as que o app desativou.
        packages += (Launchers.STOCK.keys + ours).filter { it in all && it != Launchers.SETUP_WRAITH }
        // Android antigo sem query-activities: ao menos mostra as de fabrica instaladas.
        if (home.isEmpty()) packages += Launchers.STOCK.keys.filter { it in all }

        val items = packages.map { pkg ->
            val kind = when {
                pkg in Launchers.STOCK -> LauncherItem.Kind.STOCK
                pkg == Launchers.SETUP_WRAITH -> LauncherItem.Kind.SYSTEM
                pkg in system -> LauncherItem.Kind.SYSTEM
                else -> LauncherItem.Kind.NEW
            }
            LauncherItem(
                packageName = pkg,
                component = enabledHome[pkg],
                label = Launchers.labelFor(pkg),
                kind = kind,
                enabled = pkg !in disabled
            )
        }.sortedWith(compareBy<LauncherItem>({ it.kind.ordinal }, { it.label }))

        return LauncherScan(items, Launchers.SETUP_WRAITH in all, Launchers.SETUP_WRAITH in disabled)
    }

    /**
     * Deixa [target] como tela inicial, na ordem mais segura (a mesma do TidyTV,
     * testada em centenas de modelos):
     *  1. abre o launcher novo e confere que ele funciona, antes de mudar qualquer coisa;
     *  2. se a tela "Configurar Google TV" tambem disputa o Home, desativa ela antes,
     *     mas so se for seguro (ela nao pode ser dona do Wi-Fi nem a TV estar em configuracao);
     *  3. define o Home (no Android 10 a 13 tambem pelo "papel" de tela inicial),
     *     desativa a tela de fabrica e define o Home de novo;
     *  4. confere de verdade: abre as Configuracoes, aperta Home e ve qual app abriu.
     *     Se nao for o launcher novo, desfaz tudo sozinho.
     */
    fun makeHome(target: LauncherItem) {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(launcherTask = Task.Running(str(R.string.setting_home, target.label))) }
            try {
                val outcome = adbLock.withLock { handover(c, target) }
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update {
                    it.copy(
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled,
                        launcherTask = outcome
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                _state.update { it.copy(launcherTask = Task.Failed(msg)) }
                markLostIfClosed(t)
            }
        }
    }

    private suspend fun sh(c: TvClient, cmd: String): String {
        log(cmd)
        val out = runCatching { c.shell(cmd).allOutput.trim() }.getOrElse { throw it }
        if (out.isNotEmpty()) log(out.lines().take(4).joinToString(" | "))
        return out
    }

    private suspend fun handover(c: TvClient, target: LauncherItem): Task {
        requireBackup(c)
        val ours = prefs.disabledBy(c.info.host).toMutableSet()
        val pkg = target.packageName
        val sdk = c.info.sdk
        allowBackground(c, pkg)

        val comp = target.component
            ?: Launchers.parseComponents(sh(c, "${Launchers.RESOLVE_HOME} $pkg")).lastOrNull { it.startsWith("$pkg/") }
            ?: return Task.Failed(str(R.string.home_start_failed, target.label))
        val homeBefore = Launchers.parseComponents(sh(c, Launchers.RESOLVE_HOME)).lastOrNull()

        // 1) Abre o launcher novo antes de mexer em qualquer coisa.
        var start = sh(c, "am start -W -n $comp")
        if (start.contains("does not exist")) {
            // Instalado, mas nao para o usuario principal da TV (visto no Google TV 11 e 12).
            sh(c, "cmd package install-existing $pkg")
            start = sh(c, "am start -W -n $comp")
        }
        if (!start.contains("Status: ok") || start.lines().any { it.trim().startsWith("Error") }) {
            return Task.Failed(str(R.string.home_start_failed, target.label))
        }

        val items = _state.value.launchers.orEmpty()
        val stocks = items.filter {
            it.kind == LauncherItem.Kind.STOCK && it.enabled && it.packageName != pkg && !isPersistent(c, it.packageName)
        }.map { it.packageName }
        val disabledNow = mutableListOf<String>()

        // 2) A tela "Configurar Google TV" disputa o Home? Desativa antes, se for seguro.
        val claimants = Launchers.parseComponents(sh(c, Launchers.QUERY_HOME)).map { it.substringBefore('/') }
        if (stocks.isNotEmpty() && Launchers.SETUP_WRAITH in claimants) {
            val reason = wraithUnsafeReason(c)
            if (reason != null) return Task.Failed(str(R.string.wraith_unsafe, reason))
            disable(c, Launchers.SETUP_WRAITH, ours)
            disabledNow += Launchers.SETUP_WRAITH
            delay(2_000)
        }

        // 3) Home -> launcher novo, desativa a tela de fabrica, Home de novo.
        setHome(c, pkg, comp, sdk)
        for (stock in stocks) {
            disable(c, stock, ours)
            disabledNow += stock
        }
        prefs.setDisabledBy(c.info.host, ours)
        if (stocks.isNotEmpty()) {
            delay(5_000) // o Android leva uns segundos para salvar
            setHome(c, pkg, comp, sdk)
        }

        // 4) Confere onde o Home cai de verdade.
        val homeNow = Launchers.parseComponents(sh(c, Launchers.RESOLVE_HOME)).lastOrNull()
        val resolvesToUs = homeNow?.substringBefore('/') == pkg
        val pressOpens = if (resolvesToUs) homeKeyOpens(c) else null
        log("Home → ${pressOpens ?: homeNow ?: "?"}")
        if (resolvesToUs && (pressOpens == null || pressOpens == pkg)) {
            return Task.Done(str(R.string.home_done, target.label))
        }

        // Nao caiu no launcher novo: desfaz o que este passo mudou.
        for (p in disabledNow) enable(c, p, ours)
        prefs.setDisabledBy(c.info.host, ours)
        homeBefore?.let { before -> setHome(c, before.substringBefore('/'), before, sdk) }
        runCatching { c.shell("input keyevent KEYCODE_HOME") }
        val landed = (if (resolvesToUs) pressOpens else homeNow)?.substringBefore('/')
        return Task.Failed(
            if (landed == "android") str(R.string.home_chooser, target.label)
            else str(R.string.home_rolled_back, target.label, landed?.let { Launchers.labelFor(it) } ?: "?")
        )
    }

    /** Android 10 a 13 tambem usam o "papel" de tela inicial; no 14 esse comando trava algumas TVs. */
    private suspend fun setHome(c: TvClient, pkg: String, comp: String, sdk: Int) {
        if (sdk in 29..33) runCatching { sh(c, "cmd role add-role-holder --user 0 android.app.role.HOME $pkg") }
        runCatching { sh(c, "cmd package set-home-activity --user 0 $comp") }
    }

    /** O que o botao Home abre de verdade: sai para as Configuracoes, aperta Home e le o app na tela. */
    private suspend fun homeKeyOpens(c: TvClient): String? {
        runCatching { c.shell("am start -a android.settings.SETTINGS") }
        delay(1_500)
        runCatching { c.shell("input keyevent KEYCODE_HOME") }
        delay(2_500)
        val out = runCatching { c.shell("dumpsys activity activities | grep mFocusedApp | head -1").allOutput }.getOrDefault("")
        return Regex("""mFocusedApp=\S*\{[^}]*\bu\d+\s+([A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/""").find(out)?.groupValues?.get(1)
    }

    /** App "persistente" do sistema: desativar nao funciona ou e arriscado, entao fica ligado. */
    private suspend fun isPersistent(c: TvClient, pkg: String): Boolean {
        val flags = runCatching { c.shell("dumpsys package $pkg | grep -m1 pkgFlags").allOutput }.getOrDefault("")
        return flags.contains("PERSISTENT")
    }

    /**
     * Quando NAO e seguro desativar a tela "Configurar Google TV": se ela guarda a
     * rede Wi-Fi (a TV perderia a internet e a conexao com o celular) ou se a TV
     * ainda nao terminou a configuracao inicial. Null = seguro.
     */
    private suspend fun wraithUnsafeReason(c: TvClient): String? {
        val wifi = runCatching { c.shell("dumpsys wifi | grep -o 'cname=[^ ]*'").allOutput }.getOrDefault("")
        if (wifi.contains("setupwraith")) return str(R.string.wraith_owns_wifi)
        val provisioned = runCatching { c.shell("settings get global device_provisioned").allOutput.trim() }.getOrDefault("1")
        val setupDone = runCatching { c.shell("settings get secure user_setup_complete").allOutput.trim() }.getOrDefault("1")
        if (provisioned != "1" || setupDone != "1") return str(R.string.wraith_setup_incomplete)
        if (isPersistent(c, Launchers.SETUP_WRAITH)) return str(R.string.wraith_persistent)
        return null
    }

    /** Liga/desliga uma tela inicial de fabrica especifica. */
    fun toggle(item: LauncherItem) {
        if (item.kind != LauncherItem.Kind.STOCK) return
        val c = client ?: return
        val items = _state.value.launchers.orEmpty()
        if (item.enabled) {
            val others = items.any { it.packageName != item.packageName && it.enabled && it.kind == LauncherItem.Kind.NEW }
            if (!others) {
                _state.update { it.copy(launcherTask = Task.Failed(str(R.string.need_other_launcher))) }
                return
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(launcherTask = Task.Running(str(if (item.enabled) R.string.disabling_x else R.string.enabling_x, item.label))) }
            try {
                adbLock.withLock {
                    requireBackup(c)
                    val ours = prefs.disabledBy(c.info.host).toMutableSet()
                    if (item.enabled) disable(c, item.packageName, ours) else enable(c, item.packageName, ours)
                    prefs.setDisabledBy(c.info.host, ours)
                }
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update { it.copy(launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, launcherTask = Task.Idle) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(launcherTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Reativa tudo o que o app (ou o Termux) desativou: a TV volta como era. */
    fun restore() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(launcherTask = Task.Running(str(R.string.restoring_original))) }
            try {
                adbLock.withLock {
                    val ours = prefs.disabledBy(c.info.host).toMutableSet()
                    val disabled = Launchers.parsePackages(c.shell("pm list packages -d").output)
                    val toEnable = (ours + Launchers.STOCK.keys + Launchers.SETUP_WRAITH).filter { it in disabled }
                    for (pkg in toEnable) enable(c, pkg, ours)
                    ours.clear()
                    prefs.setDisabledBy(c.info.host, ours)
                    runCatching { c.shell("input keyevent KEYCODE_HOME") }
                }
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update {
                    it.copy(
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled,
                        launcherTask = Task.Done(str(R.string.restored_original))
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(launcherTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    fun rebootTv() {
        val c = client ?: return
        viewModelScope.launch {
            log("adb reboot")
            adbLock.withLock { c.reboot() }
            disconnectSilently()
            _state.update {
                it.copy(conn = ConnState.Error(str(R.string.tv_rebooting)), launchers = null, launcherTask = Task.Idle)
            }
        }
    }

    private suspend fun disable(c: TvClient, pkg: String, ours: MutableSet<String>) {
        // Nunca desliga o que deixa a TV sem funcionar (Configuracoes, sistema, launcher de placas CVTE...).
        if (Launchers.isProtected(pkg)) throw UserMessage(R.string.err_cant_disable, Launchers.labelFor(pkg))
        val cmd = "pm disable-user --user 0 $pkg"
        log(cmd)
        val out = c.shell(cmd).allOutput.trim()
        if (out.isNotEmpty()) log(out)
        if (out.contains("new state: disabled", ignoreCase = true) || out.contains("disabled-user", ignoreCase = true)) {
            ours += pkg
        } else if (out.contains("Exception", ignoreCase = true) || out.contains("Error", ignoreCase = true) || out.contains("cannot", ignoreCase = true)) {
            throw UserMessage(R.string.err_cant_disable, Launchers.labelFor(pkg))
        } else {
            ours += pkg
        }
    }

    private suspend fun enable(c: TvClient, pkg: String, ours: MutableSet<String>) {
        val cmd = "pm enable $pkg"
        log(cmd)
        val out = c.shell(cmd).allOutput.trim()
        if (out.isNotEmpty()) log(out)
        ours -= pkg
    }


    // ---------- Backup geral da TV ----------

    /** Na conexao: carrega o backup desta TV ou cria um, antes de qualquer mudanca. */
    private suspend fun prepareBackup(c: TvClient) {
        _state.update { it.copy(backupTask = Task.Running(str(R.string.backup_making))) }
        try {
            adbLock.withLock { requireBackup(c) }
            _state.update { it.copy(backupTask = Task.Idle) }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            _state.update { it.copy(backupTask = Task.Failed(friendlyError(t))) }
            markLostIfClosed(t)
        }
    }

    /**
     * Garante que existe backup desta TV. Chamado (com o [adbLock]) antes de
     * qualquer mudanca: se o backup falhar, a mudanca nao acontece.
     */
    private suspend fun requireBackup(c: TvClient) {
        if (_state.value.backup != null) return
        val key = deviceKey ?: TvBackups.deviceKey(c).also { deviceKey = it }
        TvBackups.load(context, key)?.let { existing ->
            _state.update { it.copy(backup = existing) }
            log(str(R.string.log_backup_found, formatDate(existing.createdAt)))
            return
        }
        log(str(R.string.log_backup_creating))
        val backup = try {
            TvBackups.capture(c, key)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            throw UserMessage(R.string.err_backup_failed, friendlyError(t))
        }
        TvBackups.save(context, backup)
        val savedTo = saveCopyToDownloads(backup)
        _state.update { it.copy(backup = backup, backupSavedTo = savedTo) }
        log(str(R.string.log_backup_created, backup.installed.size, backup.disabled.size))
    }

    /** Substitui o backup pelo estado atual da TV. */
    fun newBackup() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(backupTask = Task.Running(str(R.string.backup_making_new)), plan = null) }
            try {
                val backup = adbLock.withLock {
                    val key = deviceKey ?: TvBackups.deviceKey(c).also { deviceKey = it }
                    TvBackups.capture(c, key)
                }
                TvBackups.save(context, backup)
                val savedTo = saveCopyToDownloads(backup)
                _state.update { it.copy(backup = backup, backupSavedTo = savedTo, backupTask = Task.Done(str(R.string.backup_new_saved))) }
                log(str(R.string.log_backup_created, backup.installed.size, backup.disabled.size))
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(backupTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Compara a TV com o backup e mostra o que vai mudar (nada e alterado ainda). */
    fun prepareRestore() {
        val c = client ?: return
        val backup = _state.value.backup ?: return
        viewModelScope.launch {
            _state.update { it.copy(backupTask = Task.Running(str(R.string.comparing)), plan = null) }
            try {
                val plan = adbLock.withLock { TvBackups.plan(c, backup, context.packageName) }
                val nothing = plan.isEmpty && plan.installedAfter.isEmpty()
                _state.update {
                    it.copy(
                        plan = if (nothing) null else plan,
                        uninstallInstalledAfter = false,
                        backupTask = if (nothing) Task.Done(str(R.string.nothing_to_restore)) else Task.Idle
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(backupTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    fun setUninstallInstalledAfter(value: Boolean) = _state.update { it.copy(uninstallInstalledAfter = value) }

    fun cancelRestore() = _state.update { it.copy(plan = null, backupTask = Task.Idle) }

    fun applyRestore() {
        val c = client ?: return
        val plan = _state.value.plan ?: return
        val uninstall = _state.value.uninstallInstalledAfter
        viewModelScope.launch {
            _state.update { it.copy(backupTask = Task.Running(str(R.string.restoring))) }
            try {
                val result = adbLock.withLock {
                    TvBackups.apply(c, plan, uninstall) { line -> log(line) }
                }
                val failures = result.failures
                prefs.setDisabledBy(c.info.host, emptySet())
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update {
                    it.copy(
                        plan = null,
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled,
                        backupTask = if (result.adminBlocked.isNotEmpty()) {
                            Task.Failed(
                                str(R.string.restore_admin_blocked, result.adminBlocked.joinToString { p -> Launchers.labelFor(p) }) +
                                    if (failures.isNotEmpty()) "\n\n" + str(R.string.restore_partial, failures.joinToString()) else ""
                            )
                        } else if (failures.isEmpty()) {
                            Task.Done(str(R.string.restore_done))
                        } else {
                            Task.Failed(
                                str(
                                    R.string.restore_partial,
                                    failures.take(4).joinToString() + if (failures.size > 4) " (+${failures.size - 4})" else ""
                                )
                            )
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(backupTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Salva o backup num arquivo escolhido pela pessoa (para guardar ou trocar de celular). */
    fun exportBackup(uri: Uri) {
        val backup = _state.value.backup ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(TvBackups.encode(backup).toByteArray()) }
                        ?: throw UserMessage(R.string.err_export)
                }.isSuccess
            }
            _state.update {
                it.copy(backupTask = if (ok) Task.Done(str(R.string.backup_exported)) else Task.Failed(str(R.string.err_export)))
            }
        }
    }

    /** Carrega um backup exportado antes (precisa ser desta mesma TV). */
    fun importBackup(uri: Uri) {
        val c = client ?: run {
            _state.update { it.copy(backupTask = Task.Failed(str(R.string.err_import_connect))) }
            return
        }
        viewModelScope.launch {
            try {
                val backup = withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                        ?: throw UserMessage(R.string.err_open_file)
                    runCatching { TvBackups.decode(text) }.getOrElse { throw UserMessage(R.string.err_not_backup) }
                }
                val key = adbLock.withLock { deviceKey ?: TvBackups.deviceKey(c).also { deviceKey = it } }
                if (backup.deviceKey != key) {
                    _state.update { it.copy(backupTask = Task.Failed(str(R.string.err_other_tv, backup.title))) }
                    return@launch
                }
                TvBackups.save(context, backup)
                _state.update { it.copy(backup = backup, plan = null, backupTask = Task.Done(str(R.string.backup_loaded, formatDate(backup.createdAt)))) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(backupTask = Task.Failed(friendlyError(t))) }
            }
        }
    }

    /** Copia o backup para Download/TV Otimizada Backup/<TV>/ no celular. */
    private suspend fun saveCopyToDownloads(backup: TvBackup): String? = withContext(Dispatchers.IO) {
        DownloadsBackup.save(context, backup, backupFileName(backup))?.also { log(str(R.string.backup_saved_phone, it)) }
    }

    fun backupFileName(): String = backupFileName(_state.value.backup)

    private fun backupFileName(b: TvBackup?): String {
        val model = b?.model?.replace(Regex("[^A-Za-z0-9]+"), "-")?.trim('-').orEmpty().ifBlank { "TV" }
        val date = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date(b?.createdAt ?: System.currentTimeMillis()))
        return "backup-$model-$date.json"
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat(str(R.string.date_format), LocaleHelper.current(context)).format(Date(millis))

    // ---------- Atualizacao do proprio app ----------

    fun checkForUpdate() {
        if (_state.value.updateStatus == UpdateStatus.Checking) return
        viewModelScope.launch {
            _state.update { it.copy(updateStatus = UpdateStatus.Checking) }
            when (val r = updateChecker.check()) {
                is UpdateResult.Available -> _state.update { it.copy(update = r.info, updateStatus = UpdateStatus.Available) }
                UpdateResult.UpToDate -> _state.update { it.copy(update = null, updateStatus = UpdateStatus.UpToDate) }
                is UpdateResult.Failure -> _state.update {
                    it.copy(updateStatus = UpdateStatus.Failed(str(if (r.error == UpdateError.NETWORK) R.string.update_err_network else R.string.update_err_other)))
                }
            }
        }
    }

    fun installUpdate() {
        val info = _state.value.update ?: return
        viewModelScope.launch { UpdateInstaller.install(context, info) }
    }

    fun dismissUpdate() = _state.update { it.copy(update = null) }

    // ---------- Apoio ----------

    private fun log(line: String) {
        _state.update { it.copy(log = (it.log + line).takeLast(300)) }
    }

    private fun markLostIfClosed(t: Throwable) {
        if (t is dadb.AdbConnectionClosedException || t is java.net.SocketException || t is dadb.AdbConnectException) {
            keepAliveJob?.cancel()
            connectionLost()
        }
    }

    private fun friendlyError(t: Throwable): String = when (t) {
        is UserMessage -> str(t.res, *t.args)
        is AdbAuthException -> str(R.string.err_auth)
        is AdbConnectException ->
            // Porta fechada (recusou na hora) = depuracao desligada ou TV so com "Depuracao sem fio".
            if (t.cause is java.net.ConnectException) str(R.string.err_port_closed) else str(R.string.err_connect)
        is SocketTimeoutException -> str(R.string.err_timeout)
        is IOException -> t.message?.takeIf { it.isNotBlank() } ?: str(R.string.err_comm)
        else -> t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
    }

    private fun explainInstallError(reason: String): String = when {
        "INSUFFICIENT_STORAGE" in reason -> str(R.string.inst_storage)
        "UPDATE_INCOMPATIBLE" in reason || "SIGNATURES" in reason ->
            str(R.string.inst_signature)
        "OLDER_SDK" in reason -> str(R.string.inst_sdk)
        "NO_MATCHING_ABIS" in reason -> str(R.string.inst_abi)
        "VERSION_DOWNGRADE" in reason -> str(R.string.inst_downgrade)
        else -> str(R.string.inst_refused, reason)
    }

    /**
     * Relatorio para pedir ajuda (copiar ou enviar para o Claude): versao do app,
     * celular, TV (modelo, Android, IP), backup, telas iniciais, ultimos avisos e
     * todos os comandos executados.
     */
    fun buildReport(): String {
        val s = _state.value
        val tv = s.connected
        val b = s.backup
        fun task(t: Task): String = when (t) {
            Task.Idle -> "-"
            is Task.Running -> "running: ${t.label}"
            is Task.Done -> "ok: ${t.message}"
            is Task.Failed -> "ERROR: ${t.message}"
        }
        return buildString {
            appendLine(str(R.string.report_intro))
            appendLine()
            appendLine("App: TV Otimizada ${s.installedVersion} (${context.packageName})")
            appendLine("Phone: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
            if (tv != null) {
                appendLine("TV: ${tv.title} · Android ${tv.androidVersion} (SDK ${tv.sdk}) · ${tv.host}:${tv.port}" + if (tv.wireless) " · wireless debugging" else "")
            } else {
                appendLine("TV: not connected · last IP ${s.host}:${s.port}")
            }
            val conn = s.conn
            if (conn is ConnState.Error) appendLine("Connection error: ${conn.message}")
            if (conn is ConnState.Lost) appendLine("Connection lost: ${conn.message}")
            if (b != null) {
                appendLine("Backup: ${formatDate(b.createdAt)} · ${b.installed.size} apps · ${b.disabled.size} disabled · home=${b.home ?: "-"}")
            }
            s.launchers?.let { list ->
                appendLine("Home apps: " + list.joinToString { "${it.packageName} [${it.kind}${if (it.enabled) "" else ", disabled"}]" })
            }
            appendLine("Install: ${task(s.install)}")
            appendLine("Launcher: ${task(s.launcherTask)}")
            appendLine("Backup task: ${task(s.backupTask)}")
            appendLine()
            appendLine("Commands:")
            s.log.forEach { appendLine("$ $it") }
        }.trim()
    }

    /** Texto traduzido conforme o idioma do aparelho. */
    private fun str(@StringRes id: Int, vararg args: Any): String = localized().getString(id, *args)

    private var localizedCache: Pair<String, android.content.Context>? = null

    /** Contexto no idioma escolhido em Configuracoes (muda sem reiniciar o app). */
    private fun localized(): android.content.Context {
        val tag = LocaleHelper.get(context)
        localizedCache?.let { (cachedTag, ctx) -> if (cachedTag == tag) return ctx }
        return LocaleHelper.wrap(context).also { localizedCache = tag to it }
    }

    private fun lastOctet(host: String): Int = host.substringAfterLast('.').toIntOrNull() ?: 0

    override fun onCleared() {
        scanJob?.cancel()
        disconnectSilently()
        super.onCleared()
    }
}
