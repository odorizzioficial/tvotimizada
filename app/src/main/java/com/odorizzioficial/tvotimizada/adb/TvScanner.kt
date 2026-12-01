package com.odorizzioficial.tvotimizada.adb

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** TV achada na rede. [wirelessOnly] = so tem "Depuracao sem fio" (com codigo), sem a porta 5555. */
data class FoundTv(
    val host: String,
    val name: String? = null,
    val wirelessOnly: Boolean = false,
    /** Porta da "Depuracao sem fio" (muda cada vez que ela e ligada). */
    val tlsPort: Int? = null,
    /** Porta de pareamento: so aparece enquanto a tela do codigo esta aberta na TV. */
    val pairPort: Int? = null
)

/** Tipo de anuncio na rede. */
private enum class Service { CAST, TLS_CONNECT, TLS_PAIRING }

/**
 * Procura TVs na mesma rede Wi-Fi de dois jeitos ao mesmo tempo:
 *  - testa a porta do ADB (5555) em todos os enderecos da rede (sem autenticar:
 *    a TV nao mostra nenhum aviso nessa etapa);
 *  - escuta os anuncios da rede (mDNS): o Chromecast/Google Cast diz o nome da TV
 *    ("TV da Sala", modelo) e a "Depuracao sem fio" se anuncia como _adb-tls-connect.
 */
object TvScanner {

    fun localIpv4(context: Context): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = cm.activeNetwork ?: return null
        val props = cm.getLinkProperties(network) ?: return null
        return props.linkAddresses
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }

    suspend fun scan(
        context: Context,
        port: Int = TvClient.DEFAULT_PORT,
        onFound: (FoundTv) -> Unit = {}
    ): List<FoundTv> = coroutineScope {
        val names = ConcurrentHashMap<String, String>()
        val tlsPorts = ConcurrentHashMap<String, Int>()
        val pairPorts = ConcurrentHashMap<String, Int>()
        val open = ConcurrentHashMap.newKeySet<String>()

        fun tv(host: String) = FoundTv(
            host, names[host],
            wirelessOnly = host !in open && (tlsPorts.containsKey(host) || pairPorts.containsKey(host)),
            tlsPort = tlsPorts[host], pairPort = pairPorts[host]
        )

        // Anuncios da rede (nome da TV e depuracao sem fio), em paralelo com a varredura.
        val nsdJob = launch {
            runCatching {
                listenNsd(context, 4_500) { host, type, name, port ->
                    when (type) {
                        Service.CAST -> if (name != null) names[host] = name
                        Service.TLS_CONNECT -> tlsPorts[host] = port
                        Service.TLS_PAIRING -> pairPorts[host] = port
                    }
                    if (host in open || tlsPorts.containsKey(host) || pairPorts.containsKey(host)) onFound(tv(host))
                }
            }
        }

        val ip = localIpv4(context)
        if (ip != null) {
            val prefix = ip.substringBeforeLast('.')
            val limit = Semaphore(48)
            (1..254).map { last ->
                async(Dispatchers.IO) {
                    limit.withPermit {
                        val host = "$prefix.$last"
                        if (isOpen(host, port)) {
                            open += host
                            onFound(tv(host))
                        }
                    }
                }
            }.awaitAll()
        }
        nsdJob.join()

        (open + tlsPorts.keys + pairPorts.keys).distinct()
            .map { tv(it) }
            .sortedBy { it.host.substringAfterLast('.').toIntOrNull() ?: 0 }
    }

    /**
     * Portas da "Depuracao sem fio" de uma TV (conexao, pareamento), pelos anuncios
     * da rede. Usado para reconectar numa TV ja pareada depois que a porta mudou.
     */
    suspend fun findWirelessPorts(context: Context, host: String, millis: Long = 3_500): Pair<Int?, Int?> {
        var tls: Int? = null
        var pairing: Int? = null
        runCatching {
            listenNsd(context, millis) { h, type, _, port ->
                if (h == host) when (type) {
                    Service.TLS_CONNECT -> tls = port
                    Service.TLS_PAIRING -> pairing = port
                    Service.CAST -> Unit
                }
            }
        }
        return tls to pairing
    }

    private fun isOpen(host: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), 450) }
        true
    } catch (ignored: Exception) {
        false
    }

    /**
     * Escuta _googlecast._tcp (nome "fn" da TV) e _adb-tls-connect._tcp por [millis].
     * [onService] recebe (ip, nome ou null, se e depuracao sem fio).
     */
    @Suppress("DEPRECATION")
    private suspend fun listenNsd(
        context: Context,
        millis: Long,
        onService: (String, Service, String?, Int) -> Unit
    ) = coroutineScope {
        val nsd = context.getSystemService(NsdManager::class.java) ?: return@coroutineScope
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        val lock = wifi?.createMulticastLock("TVOtimizada")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
        // O Android antigo so resolve um servico por vez: fila.
        val queue = Channel<Pair<NsdServiceInfo, Service>>(Channel.UNLIMITED)
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()

        fun browse(type: String, kind: Service) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    queue.trySend(serviceInfo to kind)
                }
            }
            runCatching {
                nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                listeners += listener
            }
        }

        browse("_googlecast._tcp", Service.CAST)
        browse("_adb-tls-connect._tcp", Service.TLS_CONNECT)
        browse("_adb-tls-pairing._tcp", Service.TLS_PAIRING)

        val resolver = launch {
            for ((info, kind) in queue) {
                val resolved = withTimeoutOrNull(1_500) {
                    suspendCancellableCoroutine<NsdServiceInfo?> { cont ->
                        runCatching {
                            nsd.resolveService(info, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                                    if (cont.isActive) cont.resume(null)
                                }

                                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                    if (cont.isActive) cont.resume(serviceInfo)
                                }
                            })
                        }.onFailure { if (cont.isActive) cont.resume(null) }
                    }
                } ?: continue
                val host = (resolved.host as? Inet4Address)?.hostAddress ?: continue
                val name = if (kind != Service.CAST) null else resolved.attributes["fn"]
                    ?.let { String(it, Charsets.UTF_8).trim() }?.takeIf { it.isNotEmpty() }
                onService(host, kind, name, resolved.port)
            }
        }

        delay(millis)
        listeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
        queue.close()
        // Termina de resolver o que ja foi achado (e de onde vem o nome da TV), sem travar a busca.
        withTimeoutOrNull(3_000) { resolver.join() }
        resolver.cancel()
        runCatching { lock?.release() }
    }
}
