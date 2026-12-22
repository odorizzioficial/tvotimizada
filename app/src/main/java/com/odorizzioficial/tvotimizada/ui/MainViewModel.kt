package com.odorizzioficial.tvotimizada.ui

import android.app.Application
import androidx.annotation.StringRes
import com.odorizzioficial.tvotimizada.BuildConfig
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
import com.odorizzioficial.tvotimizada.data.LayoutCatalog
import com.odorizzioficial.tvotimizada.data.LayoutItem
import com.odorizzioficial.tvotimizada.data.SavedTv
import com.odorizzioficial.tvotimizada.data.TvConnectionService
import com.odorizzioficial.tvotimizada.data.ConnectionEvents
import com.odorizzioficial.tvotimizada.adb.AppLabels
import com.odorizzioficial.tvotimizada.adb.KeyHelper
import kotlinx.coroutines.channels.Channel
import com.odorizzioficial.tvotimizada.adb.CleanCandidate
import com.odorizzioficial.tvotimizada.adb.CleanGroup
import com.odorizzioficial.tvotimizada.adb.CleanPlanner
import com.odorizzioficial.tvotimizada.adb.CleanProtection
import com.odorizzioficial.tvotimizada.adb.DebloatCatalog
import com.odorizzioficial.tvotimizada.adb.DeviceProps
import com.odorizzioficial.tvotimizada.adb.ModelMatcher
import com.odorizzioficial.tvotimizada.adb.RemoteKey
import com.odorizzioficial.tvotimizada.adb.LiveTv
import com.odorizzioficial.tvotimizada.adb.Shortcuts
import com.odorizzioficial.tvotimizada.adb.StatsSample
import com.odorizzioficial.tvotimizada.adb.TvApp
import com.odorizzioficial.tvotimizada.adb.TvApps
import com.odorizzioficial.tvotimizada.adb.TvStats
import com.odorizzioficial.tvotimizada.adb.TvStatsReader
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
import kotlinx.coroutines.withTimeoutOrNull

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

/** Abas do menu flutuante dentro da TV. */
enum class TvTab { HOME, APPS, REMOTE, LAYOUTS, RESTORE }

/** O que o Modo Limpar faz alem de desativar apps. */
data class CleanOptions(
    val caches: Boolean = true,
    val background: Boolean = true,
    val animations: Boolean = false,
    val adBlockDns: Boolean = false
)

data class CleanState(
    val analyzing: Boolean = false,
    /** Null = ainda nao analisou a TV. */
    val candidates: List<CleanCandidate>? = null,
    val selected: Set<String> = emptySet(),
    /** Nome da lista testada usada (null = nenhuma lista do modelo). */
    val listTitle: String? = null,
    val exact: Boolean = false,
    val options: CleanOptions = CleanOptions(),
    val task: Task = Task.Idle,
    /** Apps que a limpeza desativou nesta TV (para desfazer). */
    val cleanedCount: Int = 0
)

/** Um app na lista de Fechar apps / Limpar cache. */
data class QuickApp(val pkg: String, val label: String, val bytes: Long = 0L)

/** Painel aberto no Inicio: apps abertos (CLOSE) ou cache dos apps (CACHE). */
data class QuickPanel(
    val kind: Kind,
    val loading: Boolean = true,
    val apps: List<QuickApp> = emptyList(),
    /** A TV deixa limpar o cache de um app so (Android 14+). */
    val perApp: Boolean = true
) {
    enum class Kind { CLOSE, CACHE }
}

/** Acoes da aba Apps. */
enum class AppAction { OPEN, STOP, UNINSTALL, DISABLE, ENABLE }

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
    val lastInstalled: Pair<String, String>? = null,
    /** TVs ja conectadas neste celular (tela de entrada). */
    val savedTvs: List<SavedTv> = emptyList(),
    val tab: TvTab = TvTab.HOME,
    val stats: TvStats? = null,
    val clean: CleanState = CleanState(),
    val apps: List<TvApp>? = null,
    /** Lendo a lista de apps (nao trava o resto do app). */
    val appsLoading: Boolean = false,
    val appsTask: Task = Task.Idle,
    /** Pacotes ativos na TV (atalhos do controle e layouts ja instalados). */
    val installedPkgs: Set<String> = emptySet(),
    val layouts: List<LayoutItem>? = null,
    val layoutTask: Task = Task.Idle,
    /** Layout sendo instalado agora. */
    val layoutBusy: String? = null,
    /** Pacote da tela inicial atual da TV. */
    val currentHome: String? = null,
    /** Controle rapido ligado na TV (teclas na hora). */
    val fastRemote: Boolean = false,
    /** Layouts instalados com versao nova no GitHub (id -> versao nova). */
    val layoutUpdates: Map<String, String> = emptyMap(),
    /** Atalhos do controle escolhidos pela pessoa (null = os de sempre). */
    val shortcuts: List<String>? = null,
    /** Fechar apps / Limpar cache, no Inicio. */
    val quickTask: Task = Task.Idle,
    /** Qual acao rapida esta rodando ("close" ou "cache"). */
    val quickBusy: String? = null,
    val quickPanel: QuickPanel? = null,
    /** App que o botao CH do controle abre (null = TV ao vivo). */
    val chApp: String? = null
) {
    val connected: TvInfo? get() = (conn as? ConnState.Connected)?.info
    val busy: Boolean
        get() = conn is ConnState.Connecting || install is Task.Running || launcherTask is Task.Running ||
            backupTask is Task.Running || clean.task is Task.Running || clean.analyzing ||
            appsTask is Task.Running || layoutTask is Task.Running || quickBusy != null

    /** Dentro da TV (conectada ou com a conexao caida esperando reconectar). */
    val inTv: Boolean get() = conn is ConnState.Connected || conn is ConnState.Lost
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
            runningOnTv = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
            savedTvs = prefs.savedTvs()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var client: TvClient? = null

    /** Nomes dos apps como a TV mostra (pacote -> nome). */
    private var tvNames: Map<String, String> = emptyMap()
    /** Conexao em que os nomes ja foram lidos (uma vez por conexao). */
    private var namesReadFor: TvClient? = null
    /** Aberto pelo bloco da central ou pelo atalho: vai direto para o Controle. */
    private var pendingRemote = false
    private val adbLock = Mutex()
    private var scanJob: Job? = null
    private var deviceKey: String? = null
    private var keepAliveJob: Job? = null

    private var statsJob: Job? = null
    private var statsSample: StatsSample? = null
    /** Conexao automatica com a ultima TV ao abrir o app (erro mais suave). */
    private var autoConnecting = false

    /** O app esta na tela (o servico de segundo plano so pode comecar assim). */
    private var appVisible = true

    init {
        checkForUpdate()
        // "Desconectar" na notificacao (ou o app fechado pela lista de recentes).
        viewModelScope.launch { ConnectionEvents.disconnect.collect { disconnect() } }
        // Deixa pronto o arquivo do controle rapido (fica mais rapido na hora de usar).
        viewModelScope.launch(Dispatchers.IO) { KeyHelper.prepare(context) }
        // Ao abrir o app, entra sozinho na ultima TV usada.
        val last = prefs.lastHost
        if (last.isNotBlank() && _state.value.savedTvs.any { it.host == last }) {
            autoConnecting = true
            connect(last)
        }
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
            val auto = autoConnecting
            autoConnecting = false
            try {
                val c = openTv(host, port) ?: return@launch
                onConnected(c)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                val shown = if (auto) str(R.string.auto_connect_failed, prefs.tvName(host) ?: host) else msg
                _state.update { it.copy(conn = ConnState.Error(shown)) }
                log("⚠ $msg")
            }
        }
    }

    /** Toque numa TV salva: conecta nela (pela porta que ela usou da ultima vez). */
    fun connectSaved(tv: SavedTv) {
        if (!tv.wireless) _state.update { it.copy(port = prefs.lastPort.toString()) }
        connect(tv.host)
    }

    fun forgetTv(host: String) {
        prefs.forgetTv(host)
        _state.update { it.copy(savedTvs = prefs.savedTvs()) }
    }

    fun selectTab(tab: TvTab) {
        _state.update { it.copy(tab = tab) }
        when (tab) {
            TvTab.HOME -> startStats()
            TvTab.APPS -> { stopStats(); if (_state.value.apps == null && !_state.value.appsLoading) loadApps() }
            TvTab.REMOTE -> { stopStats(); startKeyHelper(); if (_state.value.installedPkgs.isEmpty()) loadInstalled() }
            TvTab.LAYOUTS -> { stopStats(); refreshLayouts() }
            TvTab.RESTORE -> { stopStats(); if (_state.value.launchers == null) refreshLaunchers() }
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
        prefs.rememberTv(SavedTv(c.info.host, c.info.title, c.info.brandModel, c.info.wireless, System.currentTimeMillis()))
        startKeepAlive(c)
        statsSample = null
        tvNames = prefs.appNames(c.info.host)
        panelResolution = null
        namesReadFor = null
        val toRemote = pendingRemote
        pendingRemote = false
        _state.update {
            it.copy(
                conn = ConnState.Connected(c.info), pairing = it.pairing.copy(open = false, code = ""),
                savedTvs = prefs.savedTvs(), tab = if (toRemote) TvTab.REMOTE else TvTab.HOME, stats = null,
                chApp = prefs.chApp(c.info.host),
                clean = CleanState(cleanedCount = prefs.cleanedBy(c.info.host).size),
                apps = null, appsLoading = false, appsTask = Task.Idle, installedPkgs = emptySet(), layoutTask = Task.Idle, currentHome = null,
                shortcuts = prefs.shortcuts(c.info.host), quickTask = Task.Idle, quickBusy = null, quickPanel = null
            )
        }
        log(str(R.string.log_connected, c.info.title, c.info.androidVersion))
        if (appVisible) TvConnectionService.start(context, c.info.title)
        // Tudo que deixa o app pronto comeca na hora, sem esperar o backup.
        startKeyHelper()
        viewModelScope.launch(Dispatchers.IO) { runCatching { cleanupOldFireMode(c) } }
        if (!toRemote) {
            startStats()
            loadApps()
            prepareBackup(c)
            refreshLaunchers()
        } else {
            // Aberto so para o controle: o controle rapido sai primeiro, o resto vem logo depois.
            viewModelScope.launch {
                withTimeoutOrNull(5_000) { keyHelperJob?.join() }
                if (client !== c) return@launch
                loadApps()
                prepareBackup(c)
                refreshLaunchers()
            }
        }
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
                return try {
                    TvClient.connect(context, host, port)
                } catch (e: AdbConnectException) {
                    if (e.cause is java.net.ConnectException) throw e
                    // A TV achou o celular mas fechou a conexao: muitas TVs fazem isso logo
                    // depois de aceitar o "Permitir depuracao". Na segunda vez ja entra.
                    log("⚠ ${e.cause?.javaClass?.simpleName ?: e.javaClass.simpleName}: tentando de novo")
                    delay(2_500)
                    log("adb connect $host:$port")
                    TvClient.connect(context, host, port)
                }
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
        TvConnectionService.stop(context)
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
        stopKeyHelper()
        client?.close()
        client = null
        deviceKey = null
        stopStats()
        log("⚠ " + str(R.string.conn_lost_banner))
        _state.update { it.copy(conn = ConnState.Lost(str(R.string.conn_lost_banner)), launchers = null) }
    }

    fun reconnect() = connect(_state.value.host)

    private fun disconnectSilently() {
        TvConnectionService.stop(context)
        stopStats()
        stopKeyHelper()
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
                _state.update { it.copy(launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home, launcherTask = Task.Idle) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = friendlyError(t)
                _state.update { it.copy(launcherTask = Task.Failed(msg)) }
                markLostIfClosed(t)
            }
        }
    }

    private data class LauncherScan(
        val items: List<LauncherItem>,
        val wraithPresent: Boolean,
        val wraithDisabled: Boolean,
        val home: String? = null
    )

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

        val homeComp = runCatching { Launchers.parseComponents(c.shell(Launchers.RESOLVE_HOME).allOutput).lastOrNull() }.getOrNull()
        val homeNow = homeComp?.substringBefore('/')
        // Guarda a tela inicial de fabrica na primeira vez que ela aparece (antes de qualquer troca).
        if (homeComp != null && homeComp.contains('/') && homeNow in system && homeNow != Launchers.SETUP_WRAITH &&
            homeNow != "com.android.settings" && prefs.factoryHome(c.info.host) == null
        ) {
            prefs.setFactoryHome(c.info.host, homeComp)
        }
        return LauncherScan(items, Launchers.SETUP_WRAITH in all, Launchers.SETUP_WRAITH in disabled, homeNow)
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
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home,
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

        /** Onde o Home cai de verdade: true = no launcher novo. */
        suspend fun homeIsOurs(): Boolean {
            val homeNow = Launchers.parseComponents(sh(c, Launchers.RESOLVE_HOME)).lastOrNull()
            if (homeNow?.substringBefore('/') != pkg) {
                log("Home → ${homeNow ?: "?"}")
                return false
            }
            val pressOpens = homeKeyOpens(c)
            log("Home → ${pressOpens ?: homeNow}")
            return pressOpens == null || pressOpens == pkg
        }

        // 2) Como sempre: a tela "Configurar Google TV" tambem disputa o Home? Desativa antes, se for seguro.
        val claimants = Launchers.parseComponents(sh(c, Launchers.QUERY_HOME)).map { it.substringBefore('/') }
        var wraithReason: String? = null
        if (stocks.isNotEmpty() && Launchers.SETUP_WRAITH in claimants) {
            wraithReason = wraithUnsafeReason(c)
            if (wraithReason == null) {
                disable(c, Launchers.SETUP_WRAITH, ours)
                disabledNow += Launchers.SETUP_WRAITH
                delay(2_000)
            }
        }

        // 3) Define o Home, desativa a tela de fabrica e define o Home de novo.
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
        delay(1_500)
        if (homeIsOurs()) return Task.Done(str(R.string.home_done, target.label))

        // 4) Ultima tentativa (quando a tela "Configurar Google TV" nao pode sair): religa a
        //    tela de fabrica e so define o Home, sem desativar nada. Em algumas TVs isso basta.
        if (disabledNow.isNotEmpty()) {
            for (p in disabledNow) enable(c, p, ours)
            prefs.setDisabledBy(c.info.host, ours)
            disabledNow.clear()
            delay(2_000)
            setHome(c, pkg, comp, sdk)
            delay(1_500)
            if (homeIsOurs()) return Task.Done(str(R.string.home_done_kept, target.label))
        }

        // Nao caiu no launcher novo: desfaz tudo que este passo mudou.
        val landedComp = Launchers.parseComponents(sh(c, Launchers.RESOLVE_HOME)).lastOrNull()
        for (p in disabledNow) enable(c, p, ours)
        prefs.setDisabledBy(c.info.host, ours)
        homeBefore?.let { before -> setHome(c, before.substringBefore('/'), before, sdk) }
        runCatching { c.shell("input keyevent KEYCODE_HOME") }
        if (wraithReason != null) return Task.Failed(str(R.string.wraith_unsafe, wraithReason) + "\n\n" + str(R.string.home_override_tip))
        val landed = landedComp?.substringBefore('/')
        return Task.Failed(
            if (landed == "android") str(R.string.home_chooser, target.label)
            else str(R.string.home_rolled_back, target.label, landed?.let { Launchers.labelFor(it) } ?: "?") + "\n\n" + str(R.string.home_override_tip)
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
                _state.update { it.copy(launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home, launcherTask = Task.Idle) }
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
            // Fire TV: so desliga o Modo Fire TV (a tela da Amazon nunca saiu).
            if (isFire()) {
                runCatching { cleanupOldFireMode(c) }
                runCatching { c.shell("input keyevent KEYCODE_HOME") }
                val removed = runCatching { removeInstalledLayouts(c, keep = Launchers.FIRE_TV, homeBefore = null) }.getOrDefault(emptyList())
                _state.update {
                    it.copy(launcherTask = Task.Done(
                        if (removed.isEmpty()) str(R.string.fire_restore_done) else str(R.string.restored_and_removed, removed.joinToString())
                    ))
                }
                refreshLaunchers()
                loadApps()
                return@launch
            }
            try {
                // Tela inicial antes de voltar (o layout que estava em uso).
                val homeBefore = runCatching {
                    Launchers.parseComponents(c.shell(Launchers.RESOLVE_HOME).allOutput).lastOrNull()?.substringBefore('/')
                }.getOrNull()
                val outcome = adbLock.withLock {
                    // 1) Reativa as telas de fabrica (e a do Google TV) que o app desativou.
                    val ours = prefs.disabledBy(c.info.host).toMutableSet()
                    val disabled = Launchers.parsePackages(c.shell("pm list packages -d").output)
                    val toEnable = (ours + Launchers.STOCK.keys + Launchers.SETUP_WRAITH).filter { it in disabled }
                    for (pkg in toEnable) enable(c, pkg, ours)
                    ours.clear()
                    prefs.setDisabledBy(c.info.host, ours)
                    if (toEnable.isNotEmpty()) delay(1_500)

                    // 2) Devolve o Home para a tela de fabrica (senao o layout continua sendo o Home).
                    val factory = factoryHome(c)
                    if (factory == null) {
                        runCatching { c.shell("input keyevent KEYCODE_HOME") }
                        return@withLock Task.Done(str(R.string.restored_original))
                    }
                    val pkg = factory.substringBefore('/')
                    setHome(c, pkg, factory, c.info.sdk)
                    delay(1_500)
                    setHome(c, pkg, factory, c.info.sdk)

                    // 3) Confere de verdade, apertando o Home.
                    val opens = homeKeyOpens(c)
                    log("Home → ${opens ?: "?"}")
                    when (opens) {
                        null, pkg -> {
                            // 4) So agora, com a tela de fabrica de volta, tira os layouts instalados.
                            val removed = removeInstalledLayouts(c, keep = pkg, homeBefore = homeBefore)
                            if (removed.isEmpty()) Task.Done(str(R.string.restored_original))
                            else Task.Done(str(R.string.restored_and_removed, removed.joinToString()))
                        }
                        "android" -> Task.Failed(str(R.string.restore_pick_factory, Launchers.labelFor(pkg)))
                        else -> Task.Failed(str(R.string.restore_home_stuck, Launchers.labelFor(opens)))
                    }
                }
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update {
                    it.copy(
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home,
                        launcherTask = outcome
                    )
                }
                // Os layouts removidos somem das listas.
                loadApps()
                loadInstalled()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(launcherTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /**
     * Desinstala as telas iniciais que o app instalou nesta TV e a que estava
     * em uso antes de voltar (se nao veio com a TV). Nunca a de fabrica.
     * Devolve os nomes do que saiu.
     */
    private suspend fun removeInstalledLayouts(c: TvClient, keep: String, homeBefore: String?): List<String> {
        val host = c.info.host
        val system = Launchers.parsePackages(c.shell("pm list packages -s").output)
        val installed = Launchers.parsePackages(c.shell("pm list packages").output)
        val candidates = prefs.installedLayouts(host) + listOfNotNull(homeBefore)
        val removed = mutableListOf<String>()
        for (p in candidates) {
            if (p == keep || p == context.packageName || p in system || p !in installed || !CleanPlanner.isValidPackage(p)) continue
            val out = runCatching { c.shell("pm uninstall $p").allOutput }.getOrDefault("")
            if (out.contains("Success")) {
                val name = _state.value.layouts?.firstOrNull { it.pkg == p }?.name ?: Launchers.labelFor(p)
                removed += name
                log("pm uninstall $p")
            }
        }
        prefs.setInstalledLayouts(host, emptySet())
        return removed
    }

    /**
     * A tela inicial de fabrica: a do backup feito antes de qualquer mudanca,
     * a guardada na primeira conexao ou a tela do sistema que pode ser o Home.
     */
    private suspend fun factoryHome(c: TvClient): String? {
        val system = Launchers.parsePackages(c.shell("pm list packages -s").output)
        val claimants = Launchers.parseComponents(c.shell(Launchers.QUERY_HOME).allOutput)
        val notHome = setOf(Launchers.SETUP_WRAITH, "com.android.settings", "android", context.packageName)
        fun usable(comp: String?): Boolean {
            val p = comp?.takeIf { it.contains('/') }?.substringBefore('/') ?: return false
            return p !in notHome && p in system
        }
        _state.value.backup?.home?.let { if (usable(it)) return it }
        prefs.factoryHome(c.info.host)?.let { if (usable(it)) return it }
        claimants.firstOrNull { it.substringBefore('/') in Launchers.STOCK }?.let { return it }
        return claimants.firstOrNull { usable(it) }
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
                prefs.setCleanedBy(c.info.host, emptySet())
                val list = adbLock.withLock { readLaunchers(c) }
                _state.update {
                    it.copy(
                        plan = null,
                        clean = it.clean.copy(cleanedCount = 0),
                        launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home,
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

    // ---------- Inicio: numeros da TV ----------

    /** Atualiza armazenamento, memoria, CPU e rede a cada 3 s enquanto o Inicio esta aberto. */
    // ---------- Fire TV ----------

    /** A TV conectada e um Fire TV (a tela da Amazon esta instalada). */
    private fun isFire(s: UiState = _state.value): Boolean =
        s.launchers.orEmpty().any { it.packageName == Launchers.FIRE_TV } || Launchers.FIRE_TV in s.installedPkgs

    /**
     * A versao 1.3.0 tinha um "Modo Fire TV" (servico de acessibilidade no Fire
     * Stick). A Amazon bloqueia isso, entao ele saiu: aqui so desliga o que ficou.
     */
    private suspend fun cleanupOldFireMode(c: TvClient) {
        val current = runCatching { c.shell("settings get secure enabled_accessibility_services").output.trim() }.getOrDefault("")
        if (!current.contains("tvotimizada.fire.")) return
        val list = current.split(':').filter { it.isNotBlank() && it != "null" && !it.contains("tvotimizada.fire.") }
        runCatching {
            if (list.isEmpty()) c.shell("settings delete secure enabled_accessibility_services")
            else c.shell("settings put secure enabled_accessibility_services ${list.joinToString(":")}")
        }
        prefs.setFireHome(c.info.host, null)
        log("Fire TV: servico antigo do Modo Fire TV desligado")
    }

    /** Ultimo layout que estava no meio do carrossel (volta nele ao trocar de aba). */
    var lastLayoutId: String? = null

    /** Resolucao da tela da TV conectada ("" = nao deu para ler). */
    private var panelResolution: String? = null

    private fun area(res: String): Long {
        val w = res.substringBefore('x').trim().toLongOrNull() ?: return 0
        val h = res.substringAfter('x').trim().toLongOrNull() ?: return 0
        return w * h
    }

    fun startStats() {
        val c = client ?: return
        if (statsJob?.isActive == true) return
        statsJob = viewModelScope.launch {
            var reads = 0
            while (true) {
                if (client !== c) return@launch
                // Le mesmo com outra tarefa rodando: e um comando leve, num canal proprio.
                val out = runCatching { c.shell(TvStatsReader.COMMAND).allOutput }.getOrNull()
                if (out != null) {
                    val (parsed, sample) = TvStatsReader.parse(out, statsSample, System.currentTimeMillis())
                    statsSample = sample
                    val stats = panelResolution?.takeIf { it.isNotEmpty() && area(it) > area(parsed.resolution) }
                        ?.let { parsed.copy(resolution = it) } ?: parsed
                    _state.update { it.copy(stats = stats) }
                    reads++
                }
                // Resolucao de verdade da tela: uma vez por conexao, depois da primeira leitura (nao atrasa nada).
                if (panelResolution == null && reads >= 1) {
                    val raw = runCatching { c.shell(TvStatsReader.PANEL_COMMAND).allOutput }.getOrNull().orEmpty()
                    panelResolution = TvStatsReader.parsePanel(raw).orEmpty()
                    log("display: ${panelResolution!!.ifEmpty { "?" }} | " + raw.lines().filter { it.isNotBlank() }.take(8).joinToString(" ; ").take(400))
                    _state.value.stats?.let { st ->
                        if (area(panelResolution!!) > area(st.resolution)) _state.update { it.copy(stats = st.copy(resolution = panelResolution!!)) }
                    }
                }
                // A segunda leitura vem logo, para o processador e a rede aparecerem rapido.
                delay(if (reads <= 1) 1_000 else 3_000)
            }
        }
    }

    fun stopStats() {
        statsJob?.cancel()
        statsJob = null
    }

    /** App aberto ou em segundo plano: so le os numeros da TV com o Inicio na tela. */
    fun onAppVisible(visible: Boolean) {
        appVisible = visible
        if (!visible) {
            stopStats()
            return
        }
        val info = (_state.value.conn as? ConnState.Connected)?.info ?: return
        // Mantem a conexao viva em segundo plano (notificacao "Conectado a ...").
        TvConnectionService.start(context, info.title)
        if (_state.value.tab == TvTab.HOME) startStats()
    }

    /** Pacotes ativos na TV (para os atalhos do controle e os layouts). */
    fun loadInstalled() {
        val c = client ?: return
        viewModelScope.launch {
            val pkgs = runCatching { Launchers.parsePackages(c.shell("pm list packages -e").output) }.getOrNull()
                ?: return@launch
            _state.update { it.copy(installedPkgs = pkgs) }
        }
    }

    // ---------- Acoes rapidas do Inicio ----------

    fun closeQuickPanel() = _state.update { it.copy(quickPanel = null, quickTask = Task.Idle) }

    private fun labelOf(pkg: String): String =
        _state.value.apps?.firstOrNull { it.pkg == pkg }?.label ?: AppLabels.label(pkg)

    /** Abre a lista dos apps abertos na TV (recentes e os que ficaram rodando). */
    fun openClosePanel() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(quickPanel = QuickPanel(QuickPanel.Kind.CLOSE), quickTask = Task.Idle) }
            try {
                val pkgs = runningApps(c)
                _state.update { it.copy(quickPanel = QuickPanel(QuickPanel.Kind.CLOSE, loading = false, apps = pkgs.map { p -> QuickApp(p, labelOf(p)) })) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(quickPanel = null, quickTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /**
     * Apps que a tela inicial usa por tras (fechar eles deixa abas vazias, ex.: a aba
     * Filmes/Programas do Google TV vem do com.google.android.videos). Nunca sao fechados.
     */
    private val KEEP_RUNNING = setOf(
        "com.google.android.videos",                // Filmes e Programas do Google TV
        "com.google.android.apps.tv.launcherx",     // tela inicial do Google TV
        "com.google.android.tvrecommendations",     // recomendacoes da tela inicial
        "com.google.android.leanbacklauncher",
        "com.google.android.leanbacklauncher.recommendations",
        "com.google.android.katniss",               // Google Assistente / busca
        "com.google.android.apps.tv.dreamx",        // descanso de tela (Modo ambiente)
        "com.google.android.apps.mediashell",       // Chromecast integrado
        "com.google.android.tungsten.setupwraith",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.tvlauncher",
        "com.android.tv.settings",
        "com.tcl.tv",                               // TV ao vivo da TCL
        "com.tcl.launcherx"
    )

    /** Conexao e lista dos apps que abrem pela tela da TV (le uma vez por conexao). */
    private var launchableFor: TvClient? = null
    private var launchable: Set<String> = emptySet()

    /** Apps com icone na tela inicial da TV (LEANBACK_LAUNCHER ou LAUNCHER). */
    private suspend fun launchablePackages(c: TvClient): Set<String> {
        if (launchableFor === c && launchable.isNotEmpty()) return launchable
        val out = runCatching {
            c.shell(
                "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER 2>/dev/null; " +
                    "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>/dev/null"
            ).output
        }.getOrDefault("")
        var pkgs = Regex("""([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)/""").findAll(out).map { it.groupValues[1] }.toSet()
        // Android antigo sem "cmd package": usa todos os apps (a protecao tira o sistema).
        if (pkgs.isEmpty()) pkgs = runCatching { Launchers.parsePackages(c.shell("pm list packages").output) }.getOrDefault(emptySet())
        launchable = pkgs
        launchableFor = c
        return pkgs
    }

    private suspend fun runningApps(c: TvClient): List<String> {
        val out = c.shell(
            "dumpsys activity recents 2>/dev/null | grep -oE '(realActivity=[{]*[A-Za-z0-9_.]+|A=[0-9]+:[A-Za-z0-9_.]+)'; " +
                "echo @PS; ps -A -o NAME 2>/dev/null || ps"
        ).output
        val recents = Regex("""(?:realActivity=\{?|A=\d+:)([A-Za-z0-9_.]+)""").findAll(out.substringBefore("@PS"))
            .map { it.groupValues[1] }.toList()
        val running = out.substringAfter("@PS").lines()
            .map { it.trim().substringAfterLast(' ').substringBefore(':') }.toSet()
        // Qualquer app que abre pela tela da TV (Netflix, YouTube... muitos vem com a TV e nao sao "-3").
        val user = launchablePackages(c)
        val home = Launchers.parseComponents(c.shell(Launchers.RESOLVE_HOME).allOutput).lastOrNull()?.substringBefore('/')
        val ime = c.shell("settings get secure default_input_method").allOutput.trim().substringBefore('/')
        val keep = setOfNotNull(home, ime, context.packageName, "android", "com.android.systemui") + KEEP_RUNNING
        // Primeiro os recentes (na ordem da TV), depois os que ficaram rodando escondidos.
        return (recents + running.filter { it in user }).distinct()
            .filter { CleanPlanner.isValidPackage(it) && it !in keep && !CleanProtection.isProtected(it, keep) }
    }

    /** Fecha um app (arrastou o cartao). */
    fun closeOne(pkg: String) {
        val c = client ?: return
        if (!CleanPlanner.isValidPackage(pkg)) return
        _state.update { s -> s.copy(quickPanel = s.quickPanel?.let { p -> p.copy(apps = p.apps.filter { it.pkg != pkg }) }) }
        viewModelScope.launch {
            runCatching { c.shell("am force-stop $pkg") }.onFailure { markLostIfClosed(it) }
        }
    }

    /** Fecha todos os apps da lista e mostra quanta memoria voltou. */
    fun closeAll() {
        val listed = _state.value.quickPanel?.apps.orEmpty().map { it.pkg }.filter { CleanPlanner.isValidPackage(it) }
        runCloseAll { listed }
    }

    /** Controle: fecha tudo de uma vez, sem mostrar a lista (so o resultado). */
    fun quickCloseAll() {
        _state.update { it.copy(quickPanel = null) }
        runCloseAll { runningApps(it) }
    }

    private fun runCloseAll(findTargets: suspend (TvClient) -> List<String>) {
        val c = client ?: return
        if (_state.value.quickBusy != null) return
        viewModelScope.launch {
            _state.update { it.copy(quickBusy = "close", quickTask = Task.Running(str(R.string.quick_closing))) }
            try {
                val targets = findTargets(c)
                val freed = adbLock.withLock {
                    val before = memAvailable(c)
                    if (targets.isNotEmpty()) c.shell(targets.joinToString("; ") { "am force-stop $it" })
                    runCatching { c.shell("am kill-all") }
                    delay(800)
                    (memAvailable(c) - before).coerceAtLeast(0)
                }
                val msg = str(R.string.quick_closed, targets.size, formatBytes(freed))
                log(msg)
                _state.update { s ->
                    s.copy(quickBusy = null, quickTask = Task.Done(msg), quickPanel = s.quickPanel?.copy(apps = emptyList()))
                }
                statsSample = null
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(quickBusy = null, quickTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Abre a lista dos apps com mais cache (o Android guarda esses numeros). */
    fun openCachePanel() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(quickPanel = QuickPanel(QuickPanel.Kind.CACHE, perApp = c.info.sdk >= 34), quickTask = Task.Idle) }
            try {
                val out = c.shell("dumpsys diskstats").output
                val names = Regex("""Package Names: \[(.*?)]""").find(out)?.groupValues?.get(1).orEmpty()
                    .split(',').map { it.trim().trim('"') }
                val sizes = Regex("""Cache Sizes: \[(.*?)]""").find(out)?.groupValues?.get(1).orEmpty()
                    .split(',').map { it.trim().toLongOrNull() ?: 0L }
                val apps = names.zip(sizes)
                    .filter { (p, b) -> b >= 64 * 1024 && CleanPlanner.isValidPackage(p) }
                    .sortedByDescending { it.second }
                    .take(60)
                    .map { (p, b) -> QuickApp(p, labelOf(p), b) }
                    .let { known ->
                        // O Android so atualiza esses tamanhos de vez em quando: os apps da tela
                        // inicial que nao estao na conta entram tambem (sem o tamanho).
                        val have = known.map { it.pkg }.toSet()
                        val keep = setOfNotNull(_state.value.currentHome, context.packageName)
                        known + launchablePackages(c)
                            .filter { it !in have && CleanPlanner.isValidPackage(it) && !CleanProtection.isProtected(it, keep) }
                            .map { QuickApp(it, labelOf(it)) }
                            .sortedBy { it.label.lowercase() }
                    }
                _state.update { s -> s.copy(quickPanel = s.quickPanel?.copy(loading = false, apps = apps)) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(quickPanel = null, quickTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Limpa o cache de um app so (Android 14+; nos outros, so o de todos de uma vez). */
    fun clearCacheOne(app: QuickApp) {
        val c = client ?: return
        if (!CleanPlanner.isValidPackage(app.pkg) || c.info.sdk < 34) return
        _state.update { s -> s.copy(quickPanel = s.quickPanel?.let { p -> p.copy(apps = p.apps.filter { it.pkg != app.pkg }) }) }
        viewModelScope.launch {
            val ok = runCatching { c.shell("pm clear --cache-only ${app.pkg}").allOutput.contains("Success") }
                .onFailure { markLostIfClosed(it) }.getOrDefault(false)
            if (ok) _state.update { it.copy(quickTask = Task.Done(str(R.string.quick_cache_one, app.label, formatBytes(app.bytes)))) }
        }
    }

    /** Limpa o cache de todos os apps da TV (arquivos temporarios; os apps refazem). */
    fun clearCaches() {
        val c = client ?: return
        if (_state.value.quickBusy != null) return
        viewModelScope.launch {
            _state.update { it.copy(quickBusy = "cache", quickTask = Task.Running(str(R.string.quick_cleaning_cache))) }
            try {
                val freed = adbLock.withLock {
                    val before = freeBytes(c)
                    sh(c, "pm trim-caches 999G")
                    (freeBytes(c) - before).coerceAtLeast(0)
                }
                val msg = if (freed < 1024 * 1024) str(R.string.quick_cache_clean_already) else str(R.string.quick_cache_done, formatBytes(freed))
                log(msg)
                _state.update { s -> s.copy(quickBusy = null, quickTask = Task.Done(msg), quickPanel = s.quickPanel?.copy(apps = emptyList())) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(quickBusy = null, quickTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    private suspend fun memAvailable(c: TvClient): Long = runCatching {
        Regex("""MemAvailable:\s+(\d+)""").find(c.shell("cat /proc/meminfo").output)?.groupValues?.get(1)?.toLong()?.times(1024)
    }.getOrNull() ?: 0L

    // ---------- Atalhos do controle ----------

    /** Atalhos que a pessoa escolheu (sem os fixos), ou os de sempre que existem na TV. */
    fun customShortcuts(state: UiState = _state.value): List<String> =
        state.shortcuts ?: Shortcuts.available(state.installedPkgs).map { it.second }.filter { it !in Shortcuts.FIXED_PACKAGES }

    fun addShortcut(pkg: String) = changeShortcuts { if (pkg in it) it else it + pkg }

    fun removeShortcut(pkg: String) = changeShortcuts { it - pkg }

    private fun changeShortcuts(change: (List<String>) -> List<String>) {
        val host = _state.value.connected?.host ?: return
        val next = change(customShortcuts())
        prefs.setShortcuts(host, next)
        _state.update { it.copy(shortcuts = next) }
    }

    // ---------- Modo Limpar ----------

    /** Le a TV, acha a lista testada do modelo e monta o que pode ser desativado. */
    fun analyzeClean() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(clean = it.clean.copy(analyzing = true, task = Task.Idle)) }
            try {
                val catalog = withContext(Dispatchers.IO) { DebloatCatalog.load(context) }
                val (props, enabled, live) = adbLock.withLock {
                    val p = c.shell(
                        "getprop ro.product.model; getprop ro.product.device; getprop ro.product.name; " +
                            "getprop ro.product.brand; getprop ro.product.manufacturer; getprop ro.build.version.release"
                    ).output.lines().map { it.trim() }
                    val props = DeviceProps(
                        model = p.getOrElse(0) { "" }, device = p.getOrElse(1) { "" }, product = p.getOrElse(2) { "" },
                        brand = p.getOrElse(3) { "" }, manufacturer = p.getOrElse(4) { "" }, release = p.getOrElse(5) { "" }
                    )
                    val enabled = Launchers.parsePackages(c.shell("pm list packages -e").output)
                    // Em uso agora: a tela inicial e o teclado atuais nunca saem.
                    val home = Launchers.parseComponents(c.shell(Launchers.RESOLVE_HOME).allOutput).lastOrNull()?.substringBefore('/')
                    val ime = c.shell("settings get secure default_input_method").allOutput.trim().substringBefore('/')
                    Triple(props, enabled, setOfNotNull(home, ime.takeIf { it.contains('.') }))
                }
                val match = ModelMatcher.best(props, catalog, enabled)
                val candidates = CleanPlanner.candidates(match, catalog, enabled, live)
                log(str(R.string.log_clean_list, match?.list?.id ?: "-", candidates.size))
                _state.update {
                    it.copy(
                        clean = it.clean.copy(
                            analyzing = false,
                            candidates = candidates,
                            selected = candidates.filter { c -> c.selected }.map { c -> c.pkg }.toSet(),
                            listTitle = match?.list?.title?.substringBefore(" (")?.take(90),
                            exact = match?.exact == true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(clean = it.clean.copy(analyzing = false, task = Task.Failed(friendlyError(t)))) }
                markLostIfClosed(t)
            }
        }
    }

    fun toggleCleanApp(pkg: String) = _state.update {
        val sel = it.clean.selected
        it.copy(clean = it.clean.copy(selected = if (pkg in sel) sel - pkg else sel + pkg))
    }

    fun setCleanGroup(group: CleanGroup, extra: Boolean, on: Boolean) = _state.update {
        val pkgs = it.clean.candidates.orEmpty().filter { c -> c.group == group && c.extra == extra }.map { c -> c.pkg }
        it.copy(clean = it.clean.copy(selected = if (on) it.clean.selected + pkgs else it.clean.selected - pkgs.toSet()))
    }

    fun setCleanOptions(options: CleanOptions) = _state.update { it.copy(clean = it.clean.copy(options = options)) }

    fun closeClean() = _state.update { it.copy(clean = it.clean.copy(candidates = null, selected = emptySet(), task = Task.Idle)) }

    /**
     * Limpa a TV: backup primeiro (obrigatorio), depois cache, apps em segundo
     * plano, os apps marcados (um por um, conferindo de novo se nao sao
     * protegidos) e os ajustes escolhidos. Tudo pode ser desfeito.
     */
    fun applyClean() {
        val c = client ?: return
        val clean = _state.value.clean
        val chosen = clean.candidates.orEmpty().filter { it.pkg in clean.selected }
        val opts = clean.options
        viewModelScope.launch {
            _state.update { it.copy(clean = it.clean.copy(task = Task.Running(str(R.string.clean_running)))) }
            try {
                val summary = adbLock.withLock {
                    requireBackup(c)
                    val host = c.info.host
                    val freeBefore = freeBytes(c)
                    if (opts.caches) sh(c, "pm trim-caches 999G")
                    if (opts.background) runCatching { sh(c, "am kill-all") }

                    val cleaned = prefs.cleanedBy(host).toMutableSet()
                    var done = 0
                    val failed = mutableListOf<String>()
                    chosen.forEachIndexed { i, app ->
                        _state.update {
                            it.copy(clean = it.clean.copy(task = Task.Running(str(R.string.clean_disabling, app.label), i.toFloat() / chosen.size.coerceAtLeast(1))))
                        }
                        if (!CleanPlanner.isValidPackage(app.pkg) || CleanProtection.isProtected(app.pkg)) return@forEachIndexed
                        val out = runCatching { sh(c, "pm disable-user --user 0 ${app.pkg}") }.getOrElse { it.message.orEmpty() }
                        if (out.contains("disabled", true) && !out.contains("Exception", true)) {
                            cleaned += app.pkg; done++
                        } else {
                            failed += app.label
                        }
                    }
                    prefs.setCleanedBy(host, cleaned)

                    if (opts.animations) {
                        prefs.saveSetting(host, "animation", sh(c, "settings get global window_animation_scale").trim())
                        for (k in listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")) {
                            sh(c, "settings put global $k 0.5")
                        }
                    }
                    if (opts.adBlockDns && c.info.sdk >= 28) {
                        prefs.saveSetting(host, "dns_mode", sh(c, "settings get global private_dns_mode").trim())
                        prefs.saveSetting(host, "dns_host", sh(c, "settings get global private_dns_specifier").trim())
                        sh(c, "settings put global private_dns_specifier dns.adguard-dns.com")
                        sh(c, "settings put global private_dns_mode hostname")
                    }
                    val freed = (freeBytes(c) - freeBefore).coerceAtLeast(0)
                    Triple(done, freed, failed)
                }
                val (done, freed, failed) = summary
                var msg = str(R.string.clean_done, done, formatBytes(freed))
                if (failed.isNotEmpty()) msg += "\n" + str(R.string.clean_some_failed, failed.take(4).joinToString())
                _state.update {
                    it.copy(
                        clean = it.clean.copy(
                            task = Task.Done(msg), candidates = null, selected = emptySet(),
                            cleanedCount = prefs.cleanedBy(c.info.host).size
                        )
                    )
                }
                refreshLaunchers()
                statsSample = null
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(clean = it.clean.copy(task = Task.Failed(friendlyError(t)))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Desfaz o Modo Limpar: reativa os apps e volta os ajustes como estavam. */
    fun undoClean() {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(clean = it.clean.copy(task = Task.Running(str(R.string.clean_undoing)))) }
            try {
                adbLock.withLock {
                    val host = c.info.host
                    val ours = prefs.disabledBy(host).toMutableSet()
                    val cleaned = prefs.cleanedBy(host)
                    for (pkg in cleaned) if (CleanPlanner.isValidPackage(pkg)) runCatching { enable(c, pkg, ours) }
                    prefs.setDisabledBy(host, ours)
                    prefs.setCleanedBy(host, emptySet())
                    prefs.savedSetting(host, "animation")?.let { before ->
                        val v = before.toFloatOrNull()?.toString() ?: "1.0"
                        for (k in listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")) {
                            sh(c, "settings put global $k $v")
                        }
                        prefs.saveSetting(host, "animation", null)
                    }
                    prefs.savedSetting(host, "dns_mode")?.let { mode ->
                        val dnsHost = prefs.savedSetting(host, "dns_host")
                        if (dnsHost.isNullOrBlank() || dnsHost == "null") sh(c, "settings delete global private_dns_specifier")
                        else sh(c, "settings put global private_dns_specifier $dnsHost")
                        if (mode.isBlank() || mode == "null") sh(c, "settings delete global private_dns_mode")
                        else sh(c, "settings put global private_dns_mode $mode")
                        prefs.saveSetting(host, "dns_mode", null)
                        prefs.saveSetting(host, "dns_host", null)
                    }
                }
                _state.update { it.copy(clean = it.clean.copy(task = Task.Done(str(R.string.clean_undone)), cleanedCount = 0)) }
                refreshLaunchers()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(clean = it.clean.copy(task = Task.Failed(friendlyError(t)))) }
                markLostIfClosed(t)
            }
        }
    }

    private suspend fun freeBytes(c: TvClient): Long = runCatching {
        TvStatsReader.parse(c.shell("echo @DF; df -k /data 2>/dev/null || df /data").allOutput, null, 0L).first.storageFree
    }.getOrDefault(0L)

    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024 * 1024)
        val mb = bytes / (1024.0 * 1024)
        return when {
            gb >= 1 -> String.format(LocaleHelper.current(context), "%.1f GB", gb)
            mb >= 1 -> String.format(LocaleHelper.current(context), "%.0f MB", mb)
            else -> "${bytes / 1024} KB"
        }
    }

    // ---------- Apps da TV ----------

    /** Le os apps da TV em segundo plano (a lista antiga continua na tela enquanto isso). */
    fun loadApps() {
        val c = client ?: return
        if (_state.value.appsLoading) return
        viewModelScope.launch {
            _state.update { it.copy(appsLoading = true) }
            try {
                val apps = readApps(c)
                _state.update { it.copy(apps = apps, appsLoading = false, installedPkgs = apps.filter { a -> a.enabled }.map { a -> a.pkg }.toSet()) }
                readTvNames(c)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(appsLoading = false, appsTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /**
     * As tres listas do pm rodam ao mesmo tempo na TV, num comando so (cada
     * "pm list" leva quase um segundo nas TVs mais simples).
     */
    private suspend fun readApps(c: TvClient): List<TvApp> {
        val tmp = "/data/local/tmp/tvo_apps"
        val out = c.shell(
            "pm list packages -s > ${tmp}_s 2>/dev/null & pm list packages -d > ${tmp}_d 2>/dev/null & " +
                "pm list packages > ${tmp}_a 2>/dev/null & wait; " +
                "echo @S; cat ${tmp}_s; echo @D; cat ${tmp}_d; echo @A; cat ${tmp}_a; rm -f ${tmp}_s ${tmp}_d ${tmp}_a"
        ).output
        val parts = HashMap<String, StringBuilder>()
        var current = ""
        out.lineSequence().forEach { line ->
            val t = line.trim()
            if (t.startsWith("@")) current = t.removePrefix("@") else parts.getOrPut(current) { StringBuilder() }.append(t).append('\n')
        }
        val all = Launchers.parsePackages(parts["A"]?.toString().orEmpty())
        if (all.isEmpty()) throw IOException("pm list packages")
        val system = Launchers.parsePackages(parts["S"]?.toString().orEmpty())
        val disabled = Launchers.parsePackages(parts["D"]?.toString().orEmpty())
        return TvApps.build(all, system, disabled, setOfNotNull(_state.value.currentHome, context.packageName), tvNames)
    }

    /**
     * Le na TV o nome de cada app (o mesmo que aparece nos atalhos dela), uma
     * vez por conexao, e troca na lista. Os nomes ficam guardados para a
     * proxima vez ja abrir com eles.
     */
    private fun readTvNames(c: TvClient) {
        if (namesReadFor === c) return
        namesReadFor = c
        viewModelScope.launch(Dispatchers.IO) {
            // Primeiro o controle rapido fica pronto (ler os nomes pesa na TV e atrasava o "Preparando").
            keyHelperJob?.join()
            delay(1_500)
            // Ja tem o nome de todos os apps guardado: nao precisa ler de novo.
            val apps = _state.value.apps.orEmpty()
            val launchableNow = runCatching { launchablePackages(c) }.getOrDefault(emptySet())
            if (tvNames.isNotEmpty() && apps.none { it.pkg in launchableNow && it.pkg !in tvNames }) return@launch
            val names = runCatching { KeyHelper.labels(context, c) }
                .onFailure { log("⚠ labels: ${it.message}") }.getOrNull()
            if (names.isNullOrEmpty() || client !== c) return@launch
            tvNames = tvNames + names
            prefs.setAppNames(c.info.host, tvNames)
            _state.update { s ->
                s.copy(apps = s.apps?.map { app -> names[app.pkg]?.let { app.copy(label = it) } ?: app })
            }
        }
    }

    /** Abrir, parar, desinstalar, desativar ou reativar um app da TV. */
    fun appAction(app: TvApp, action: AppAction) {
        val c = client ?: return
        if (!CleanPlanner.isValidPackage(app.pkg)) return
        viewModelScope.launch {
            try {
                when (action) {
                    AppAction.OPEN -> {
                        if (!launchOnTv(c, app.pkg)) _state.update { it.copy(appsTask = Task.Failed(str(R.string.open_failed, app.label))) }
                        return@launch
                    }
                    AppAction.STOP -> {
                        adbLock.withLock { sh(c, "am force-stop ${app.pkg}") }
                        _state.update { it.copy(appsTask = Task.Done(str(R.string.app_stopped, app.label))) }
                        return@launch
                    }
                    else -> Unit
                }
                _state.update { it.copy(appsTask = Task.Running(str(R.string.app_working, app.label))) }
                val message = adbLock.withLock {
                    requireBackup(c)
                    val host = c.info.host
                    val ours = prefs.disabledBy(host).toMutableSet()
                    val msg = when (action) {
                        AppAction.UNINSTALL -> {
                            if (app.system) throw UserMessage(R.string.err_cant_uninstall_system, app.label)
                            val out = sh(c, "pm uninstall ${app.pkg}")
                            if (!out.contains("Success")) throw UserMessage(R.string.err_uninstall, app.label, out.take(120))
                            str(R.string.app_uninstalled, app.label)
                        }
                        AppAction.DISABLE -> {
                            if (app.protected) throw UserMessage(R.string.err_cant_disable, app.label)
                            val mine = mutableSetOf<String>()
                            disable(c, app.pkg, mine)
                            // Fica junto com a limpeza: "Reativar apps desativados" desfaz.
                            prefs.setCleanedBy(host, prefs.cleanedBy(host) + mine)
                            str(R.string.app_disabled, app.label)
                        }
                        AppAction.ENABLE -> {
                            enable(c, app.pkg, ours)
                            prefs.setCleanedBy(host, prefs.cleanedBy(host) - app.pkg)
                            str(R.string.app_enabled, app.label)
                        }
                        else -> ""
                    }
                    prefs.setDisabledBy(host, ours)
                    msg
                }
                // Atualiza so este app na lista (sem ler a TV toda de novo).
                _state.update {
                    val apps = when (action) {
                        AppAction.UNINSTALL -> it.apps?.filter { a -> a.pkg != app.pkg }
                        AppAction.DISABLE -> it.apps?.map { a -> if (a.pkg == app.pkg) a.copy(enabled = false) else a }
                        AppAction.ENABLE -> it.apps?.map { a -> if (a.pkg == app.pkg) a.copy(enabled = true) else a }
                        else -> it.apps
                    }
                    it.copy(
                        apps = apps, appsTask = Task.Done(message),
                        installedPkgs = apps.orEmpty().filter { a -> a.enabled }.map { a -> a.pkg }.toSet(),
                        clean = it.clean.copy(cleanedCount = prefs.cleanedBy(c.info.host).size)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(appsTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Abre um app na TV pelo icone de TV ou de celular (um comando so, sem o monkey quando der). */
    private suspend fun launchOnTv(c: TvClient, pkg: String): Boolean {
        val out = runCatching {
            c.shell(
                "a=\$(cmd package resolve-activity --brief -a android.intent.action.MAIN " +
                    "-c android.intent.category.LEANBACK_LAUNCHER $pkg 2>/dev/null | tail -1); " +
                    "case \"\$a\" in */*) am start -n \"\$a\";; *) monkey -p $pkg -c android.intent.category.LAUNCHER 1;; esac"
            ).allOutput
        }.getOrDefault("Error")
        return !out.contains("No activities found", true) && !out.contains("aborted", true) && !out.contains("Error", true)
    }

    // ---------- Controle ----------

    private var keyHelper: KeyHelper? = null
    private var keyHelperJob: Job? = null
    /** Fila das teclas: uma por vez, na ordem, sem travar a tela. */
    private val keys = Channel<Int>(capacity = 32)

    private val keyWorker = viewModelScope.launch(Dispatchers.IO) {
        for (code in keys) {
            val c = client ?: continue
            if (keyHelper?.press(code) == true) continue
            if (keyHelper != null) {
                keyHelper = null
                _state.update { it.copy(fastRemote = false) }
            }
            val failed = runCatching { c.shell("input keyevent $code") }.exceptionOrNull()
            if (failed != null) withContext(Dispatchers.Main) { markLostIfClosed(failed) }
        }
    }

    /** Aperta uma tecla do controle na TV. */
    fun sendKey(code: Int) {
        val c = client ?: return
        keys.trySend(code)
        // Fire TV: o volume e da TV. Tenta tambem pelo sistema do Fire (chega na TV pelo HDMI-CEC, se ela aceitar).
        if ((code == RemoteKey.VOLUME_UP || code == RemoteKey.VOLUME_DOWN) && isFire()) {
            val dir = if (code == RemoteKey.VOLUME_UP) "raise" else "lower"
            viewModelScope.launch(Dispatchers.IO) {
                val out = runCatching { c.shell("media volume --show --stream 3 --adj $dir 2>&1").allOutput }.getOrDefault("")
                if (!fireVolumeLogged) {
                    fireVolumeLogged = true
                    log("Fire TV volume: " + out.lines().filter { it.isNotBlank() }.takeLast(3).joinToString(" ; ").take(300))
                }
            }
        }
    }

    private var fireVolumeLogged = false

    /** Liga o controle rapido (KeyServer na TV). Sem ele, o controle continua pelo "input keyevent". */
    private fun startKeyHelper() {
        val c = client ?: return
        if (keyHelper?.isAlive == true || keyHelperJob?.isActive == true) return
        keyHelperJob = viewModelScope.launch(Dispatchers.IO) {
            val helper = runCatching { KeyHelper.start(context, c) }
                .onFailure { log("⚠ keys: ${it.message}") }.getOrNull()
            if (helper != null && client === c) {
                keyHelper = helper
                _state.update { it.copy(fastRemote = true) }
                log(str(R.string.log_fast_remote))
            } else {
                helper?.close()
            }
        }
    }

    private fun stopKeyHelper() {
        keyHelperJob?.cancel()
        keyHelperJob = null
        val h = keyHelper
        keyHelper = null
        _state.update { it.copy(fastRemote = false) }
        if (h != null) viewModelScope.launch(Dispatchers.IO) { h.close() }
    }

    /** Digita na TV o texto escrito no celular. */
    fun sendText(text: String) {
        val c = client ?: return
        val cmd = RemoteKey.textCommand(text) ?: return
        viewModelScope.launch {
            runCatching { c.shell(cmd) }.onFailure { markLostIfClosed(it) }
        }
    }

    /** App que o CH abre: o escolhido, senao o app de TV ao vivo da marca (ex.: com.tcl.tv). */
    fun chTarget(state: UiState = _state.value): String? = state.chApp ?: LiveTv.find(state.installedPkgs)

    /** Botao CH: abre o app escolhido ou volta para a TV ao vivo. */
    fun pressCh() {
        val app = chTarget()
        if (app != null) openApp(app) else sendKey(RemoteKey.TV)
    }

    /** Segurar o CH: escolhe o app dele (null = TV ao vivo, o padrao). */
    fun setChApp(pkg: String?) {
        val host = _state.value.connected?.host ?: return
        prefs.setChApp(host, pkg)
        _state.update { it.copy(chApp = pkg) }
    }

    /** Bloco da central ou atalho do controle: abre direto no Controle (conecta se precisar). */
    fun openRemote() {
        when (_state.value.conn) {
            is ConnState.Connected -> selectTab(TvTab.REMOTE)
            ConnState.Connecting -> pendingRemote = true
            else -> {
                val last = prefs.lastHost
                if (autoConnecting) pendingRemote = true
                else if (last.isNotBlank() && prefs.savedTvs().any { it.host == last }) {
                    pendingRemote = true
                    connect(last)
                }
            }
        }
    }

    fun openApp(pkg: String) {
        val c = client ?: return
        if (!CleanPlanner.isValidPackage(pkg)) return
        viewModelScope.launch {
            runCatching {
                if (pkg in Shortcuts.FIXED_PACKAGES && pkg != "com.android.vending") {
                    // Configuracoes: o app delas nem sempre tem icone; abre pela acao do Android.
                    val out = c.shell("am start -a android.settings.SETTINGS 2>&1").allOutput
                    if (out.contains("Error", true) || out.contains("unable", true)) sendKey(RemoteKey.SETTINGS)
                } else if (!launchOnTv(c, pkg)) {
                    // Sem icone de TV: tenta o icone comum.
                    c.shell("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
                }
            }.onFailure { markLostIfClosed(it) }
        }
    }

    // ---------- Layouts ----------

    fun loadLayouts() {
        viewModelScope.launch { fetchLayouts() }
    }

    private suspend fun fetchLayouts(): List<LayoutItem> {
        val list = LayoutCatalog.load(context).map { item ->
            if (item.pkg != null) item else item.copy(pkg = prefs.layoutPkg(item.id))
        }
        _state.update { it.copy(layouts = list) }
        return list
    }

    /**
     * Aba Layouts: carrega a lista, ve o que ja esta instalado na TV e procura
     * versao nova so dos instalados (o botao Atualizar so aparece quando tem).
     */
    private fun refreshLayouts() {
        val c = client ?: return
        viewModelScope.launch {
            val layouts = _state.value.layouts ?: fetchLayouts()
            val installed = runCatching { Launchers.parsePackages(c.shell("pm list packages -e").output) }.getOrNull() ?: return@launch
            _state.update { it.copy(installedPkgs = installed) }
            val mine = layouts.filter { it.pkg != null && it.pkg in installed }
            if (mine.isEmpty()) return@launch
            // Versao instalada de cada layout, num comando so.
            val cmd = mine.joinToString(" ") { it.pkg!! }.let { pkgs ->
                "for p in $pkgs; do v=\$(dumpsys package \$p | grep -m1 versionName); echo \"\$p \${v#*=}\"; done"
            }
            val versions = runCatching { c.shell(cmd).output }.getOrDefault("").lines().mapNotNull { line ->
                val parts = line.trim().split(' ', limit = 2)
                if (parts.size == 2 && parts[1].isNotBlank()) parts[0] to parts[1].trim() else null
            }.toMap()
            val abis = runCatching { c.abis() }.getOrDefault(emptyList())
            val updates = HashMap<String, String>()
            for (item in mine) {
                val have = versions[item.pkg] ?: continue
                val latest = LayoutCatalog.latestVersion(item, abis) ?: continue
                if (LayoutCatalog.isNewer(latest, have)) updates[item.id] = latest.removePrefix("v")
            }
            _state.update { it.copy(layoutUpdates = updates) }
        }
    }

    /**
     * Instala o layout (ou atualiza) e ja deixa como tela inicial, com a mesma
     * troca segura do resto do app (confere e desfaz se o Home nao cair nele).
     */
    fun installLayout(item: LayoutItem) {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(layoutBusy = item.id, layoutTask = Task.Running(str(R.string.layout_downloading, item.name))) }
            try {
                val abis = runCatching { adbLock.withLock { c.abis() } }.getOrDefault(emptyList())
                val picked = ApkSource.fromUrl(item.source).copy(assetHint = item.apk)
                val file = ApkSource.materialize(context, picked, abis, onResolved = { asset ->
                    log("GitHub: ${asset.tag} → ${asset.name}")
                }) { p ->
                    _state.update { it.copy(layoutTask = Task.Running(str(R.string.layout_downloading, item.name), p)) }
                }
                _state.update { it.copy(layoutTask = Task.Running(str(R.string.layout_installing, item.name))) }
                log("adb install -r ${item.name}")
                val result = adbLock.withLock {
                    requireBackup(c)
                    installWithFixes(c, file)
                }
                ApkSource.cleanup(context)
                if (result is InstallResult.Failure) {
                    val reason = result.reason.trim().ifBlank { str(R.string.unknown_error) }
                    log("⚠ $reason")
                    throw UserMessage(R.string.layout_failed, item.name, explainInstallError(reason))
                }
                val pkg = file.packageName ?: item.pkg ?: throw UserMessage(R.string.layout_no_home, item.name)
                adbLock.withLock { verifyInstalled(c, pkg) }
                prefs.setInstalledLayouts(c.info.host, prefs.installedLayouts(c.info.host) + pkg)
                applyLayout(c, item, pkg)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                ApkSource.cleanup(context)
                _state.update { it.copy(layoutBusy = null, layoutTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    /** Layout ja instalado: so troca a tela inicial para ele. */
    fun useLayout(item: LayoutItem, pkg: String) {
        val c = client ?: return
        viewModelScope.launch {
            _state.update { it.copy(layoutBusy = item.id, layoutTask = Task.Running(str(R.string.setting_home, item.name))) }
            try {
                applyLayout(c, item, pkg)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(layoutBusy = null, layoutTask = Task.Failed(friendlyError(t))) }
                markLostIfClosed(t)
            }
        }
    }

    private suspend fun applyLayout(c: TvClient, item: LayoutItem, pkg: String) {
        if (item.pkg == null) {
            prefs.setLayoutPkg(item.id, pkg)
            _state.update { s -> s.copy(layouts = s.layouts?.map { if (it.id == item.id) it.copy(pkg = pkg) else it }) }
        }
        _state.update { it.copy(layoutTask = Task.Running(str(R.string.setting_home, item.name))) }
        val list = adbLock.withLock { readLaunchers(c) }
        _state.update { it.copy(launchers = list.items, wraithPresent = list.wraithPresent, wraithDisabled = list.wraithDisabled, currentHome = list.home) }
        val target = list.items.firstOrNull { it.packageName == pkg }?.copy(label = item.name)
            ?: LauncherItem(pkg, null, item.name, LauncherItem.Kind.NEW, true)
        // Fire TV: a Amazon nao deixa trocar a tela inicial. Fica so instalado (a pessoa abre pela lista de apps).
        val outcome = if (isFire()) Task.Done(str(R.string.fire_layout_installed, item.name)) else adbLock.withLock { handover(c, target) }
        val after = adbLock.withLock { readLaunchers(c) }
        val installed = runCatching { Launchers.parsePackages(c.shell("pm list packages -e").output) }.getOrDefault(_state.value.installedPkgs)
        _state.update {
            it.copy(
                launchers = after.items, wraithPresent = after.wraithPresent, wraithDisabled = after.wraithDisabled,
                currentHome = after.home, installedPkgs = installed, layoutBusy = null,
                layoutTask = outcome, layoutUpdates = it.layoutUpdates - item.id
            )
        }
    }

    /** "Voltar ao padrao" da aba Layouts: a tela inicial de fabrica volta. */
    fun restoreHomeFromLayouts() {
        restore()
    }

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
            when {
                t.cause is java.net.ConnectException -> str(R.string.err_port_closed)
                // Chegou na TV, mas ela fechou a conexao (recusou ou nao confirmou o "Permitir depuracao").
                t.cause is IOException || t.cause is java.net.SocketException -> str(R.string.err_conn_closed)
                else -> str(R.string.err_connect)
            }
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
        TvConnectionService.stop(context)
        scanJob?.cancel()
        disconnectSilently()
        super.onCleared()
    }
}
