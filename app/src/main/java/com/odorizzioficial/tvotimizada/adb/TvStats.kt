package com.odorizzioficial.tvotimizada.adb

/** Numeros da TV para o Inicio: armazenamento, memoria, processador e rede. */
data class TvStats(
    val storageTotal: Long = 0,
    val storageFree: Long = 0,
    val memTotal: Long = 0,
    val memAvailable: Long = 0,
    /** Uso do processador em % (null ate ter duas leituras). */
    val cpuPercent: Int? = null,
    val cpuCores: Int = 0,
    val cpuName: String = "",
    /** "wifi", "ethernet" ou "" */
    val network: String = "",
    /** Bytes por segundo (null ate ter duas leituras). */
    val rxRate: Long? = null,
    val txRate: Long? = null,
    val uptimeSeconds: Long = 0,
    val resolution: String = ""
) {
    val storageUsedFraction: Float
        get() = if (storageTotal > 0) (1f - storageFree.toFloat() / storageTotal).coerceIn(0f, 1f) else 0f
    val memUsedFraction: Float
        get() = if (memTotal > 0) (1f - memAvailable.toFloat() / memTotal).coerceIn(0f, 1f) else 0f
}

/** Leitura anterior, para calcular o uso do processador e a velocidade da rede. */
data class StatsSample(val cpuBusy: Long, val cpuTotal: Long, val rx: Long, val tx: Long, val atMillis: Long)

object TvStatsReader {

    /** Um comando so, para nao pesar na TV (roda a cada poucos segundos). */
    const val COMMAND =
        "echo @DF; df -k /data 2>/dev/null || df /data; " +
            "echo @MEM; head -3 /proc/meminfo; " +
            // Algumas TVs (ex.: projetores) nao deixam ler /proc/stat: ai usa o top.
            "echo @CPU; head -1 /proc/stat 2>/dev/null | grep '^cpu ' || top -b -n 1 -d 0.4 2>/dev/null | head -6 || top -n 1 -d 1 | head -6; " +
            "echo @NET; cat /proc/net/dev 2>/dev/null; " +
            "echo @SYS; for i in /sys/class/net/*; do echo \"\${i##*/} \$(cat \$i/statistics/rx_bytes 2>/dev/null) \$(cat \$i/statistics/tx_bytes 2>/dev/null)\"; done; " +
            "echo @UP; cat /proc/uptime; " +
            "echo @CORES; grep -c ^processor /proc/cpuinfo; " +
            "echo @SOC; getprop ro.soc.model; getprop ro.board.platform; getprop ro.hardware; " +
            "echo @SIZE; wm size 2>/dev/null | tail -1"

    fun parse(output: String, previous: StatsSample?, nowMillis: Long): Pair<TvStats, StatsSample> {
        val sections = HashMap<String, MutableList<String>>()
        var current = ""
        output.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("@")) {
                current = line.removePrefix("@")
                sections.getOrPut(current) { mutableListOf() }
            } else if (line.isNotEmpty() && current.isNotEmpty()) {
                sections.getOrPut(current) { mutableListOf() } += line
            }
        }

        val (total, free) = parseDf(sections["DF"].orEmpty())
        val mem = sections["MEM"].orEmpty().associate { l ->
            val key = l.substringBefore(':').trim()
            key to (Regex("""(\d+)""").find(l)?.value?.toLongOrNull() ?: 0L) * 1024
        }
        val memTotal = mem["MemTotal"] ?: 0
        val memAvail = mem["MemAvailable"] ?: mem["MemFree"] ?: 0

        val cpuSection = sections["CPU"].orEmpty()
        val cpuLine = cpuSection.firstOrNull { it.startsWith("cpu ") }
        val cpuNums = cpuLine?.split(Regex("\\s+"))?.drop(1)?.mapNotNull { it.toLongOrNull() }.orEmpty()
        val topPercent = if (cpuLine == null) cpuFromTop(cpuSection) else null
        val cpuTotal = cpuNums.sum()
        val cpuIdle = cpuNums.getOrElse(3) { 0 } + cpuNums.getOrElse(4) { 0 }
        val cpuBusy = cpuTotal - cpuIdle

        // Contadores de rede: /proc/net/dev e, se nao der, /sys/class/net.
        val counters = LinkedHashMap<String, Pair<Long, Long>>()
        sections["NET"].orEmpty().forEach { l ->
            if (!l.contains(':')) return@forEach
            val iface = l.substringBefore(':').trim()
            val nums = l.substringAfter(':').trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
            if (nums.size >= 9) counters[iface] = nums[0] to nums[8]
        }
        sections["SYS"].orEmpty().forEach { l ->
            val parts = l.split(Regex("\\s+"))
            val r = parts.getOrNull(1)?.toLongOrNull() ?: return@forEach
            val t = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            if (parts[0] !in counters) counters[parts[0]] = r to t
        }
        val useful = counters.filter { (iface, v) ->
            (v.first > 0 || v.second > 0) && iface != "lo" &&
                SKIP_IFACES.none { iface.startsWith(it) }
        }
        val known = useful.filterKeys { it.startsWith("wlan") || it.startsWith("eth") || it.startsWith("wl") }
        val chosen = known.ifEmpty { useful }
        var rx = 0L
        var tx = 0L
        var network = ""
        chosen.forEach { (iface, v) ->
            rx += v.first
            tx += v.second
            val isEth = iface.startsWith("eth")
            if (network.isEmpty() || (isEth && v.first > 0)) network = if (isEth) "ethernet" else "wifi"
        }

        val sample = StatsSample(cpuBusy, cpuTotal, rx, tx, nowMillis)
        var cpuPercent: Int? = topPercent
        var rxRate: Long? = null
        var txRate: Long? = null
        if (previous != null) {
            val dTotal = cpuTotal - previous.cpuTotal
            val dBusy = cpuBusy - previous.cpuBusy
            if (dTotal > 0 && cpuTotal > 0 && previous.cpuTotal > 0) cpuPercent = ((dBusy * 100) / dTotal).toInt().coerceIn(0, 100)
            val seconds = (nowMillis - previous.atMillis) / 1000.0
            if (seconds > 0.2) {
                rxRate = ((rx - previous.rx).coerceAtLeast(0) / seconds).toLong()
                txRate = ((tx - previous.tx).coerceAtLeast(0) / seconds).toLong()
            }
        }

        val soc = sections["SOC"].orEmpty().firstOrNull { it.isNotBlank() && it != "unknown" }.orEmpty()
        val stats = TvStats(
            storageTotal = total,
            storageFree = free,
            memTotal = memTotal,
            memAvailable = memAvail,
            cpuPercent = cpuPercent,
            cpuCores = sections["CORES"].orEmpty().firstOrNull()?.toIntOrNull() ?: 0,
            cpuName = soc.uppercase(),
            network = network,
            rxRate = rxRate,
            txRate = txRate,
            uptimeSeconds = sections["UP"].orEmpty().firstOrNull()?.substringBefore('.')?.toLongOrNull() ?: 0,
            resolution = sections["SIZE"].orEmpty().firstOrNull()?.substringAfter(':')?.trim().orEmpty()
        )
        return stats to sample
    }

    /**
     * Resolucao de verdade da tela. O "wm size" mostra a da interface, que nas
     * TVs 4K costuma ser 1920x1080 (o Android TV desenha os menus em Full HD e
     * a TV amplia); os videos continuam em 4K. Aqui vem a maior que a tela aceita.
     */
    const val PANEL_COMMAND =
        // As TVs que desenham os menus em Full HD contam o tamanho do painel nestas propriedades.
        "echo @PROP; getprop vendor.display-size; getprop sys.display-size; getprop persist.sys.display-size; " +
            "getprop | grep -iE '(panel|display|disp|lcd|screen|resolution|hdmi|outputmode|tv\\.)' | grep -iE '(3840|2160|4096|4k2k|uhd|7680)' | head -12; " +
            "cat /sys/class/display/mode /sys/class/amhdmitx/amhdmitx0/disp_cap 2>/dev/null | head -20; " +
            "echo @DISP; dumpsys display 2>/dev/null | grep -oE '(width=[0-9]+, height=[0-9]+|[0-9]{3,4} x [0-9]{3,4})' | sort -u"

    /** Maior resolucao listada pelo dumpsys display ("3840x2160"), ou null. */
    fun parsePanel(output: String): String? {
        val sizes = Regex("""width=(\d+), height=(\d+)|(\d{3,4})\s*[xX*×,]\s*(\d{3,4})""").findAll(output).mapNotNull { m ->
            val w = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toIntOrNull()
            val h = (m.groupValues[2].ifEmpty { m.groupValues[4] }).toIntOrNull()
            if (w == null || h == null || w < 640 || h < 360 || w > 8192 || h > 8192) null else maxOf(w, h) to minOf(w, h)
        }.toMutableList()
        // Nomes de modo: "2160p60hz", "4k2k", "uhd".
        val low = output.lowercase()
        if (Regex("""\b2160p|4k2k|\buhd\b|3840""").containsMatchIn(low)) sizes += 3840 to 2160
        if (Regex("""\b4320p|7680""").containsMatchIn(low)) sizes += 7680 to 4320
        val best = sizes.maxByOrNull { it.first.toLong() * it.second } ?: return null
        return "${best.first}x${best.second}"
    }

    /** Nome da resolucao: 4K, Full HD, HD. */
    fun resolutionName(res: String): String? {
        val w = res.substringBefore('x').trim().toIntOrNull() ?: return null
        return when {
            w >= 7600 -> "8K"
            w >= 3800 -> "4K"
            w >= 2500 -> "2K"
            w >= 1900 -> "Full HD"
            w >= 1270 -> "HD"
            else -> null
        }
    }

    /** Interfaces que nao sao a internet da TV (tuneis, interfaces internas). */
    private val SKIP_IFACES = listOf("dummy", "sit", "ip6", "tun", "ifb", "bond", "teql", "gre", "erspan", "can", "rmnet", "p2p")

    /**
     * Uso do processador pela saida do top. O novo (toybox) mostra
     * "400%cpu  12%user ... 370%idle"; o antigo, "User 5%, System 3%, ...".
     */
    private fun cpuFromTop(lines: List<String>): Int? {
        for (l in lines) {
            val total = Regex("""(\d+)%cpu""").find(l)?.groupValues?.get(1)?.toIntOrNull()
            val idle = Regex("""(\d+)%idle""").find(l)?.groupValues?.get(1)?.toIntOrNull()
            if (total != null && idle != null && total > 0) return ((total - idle) * 100 / total).coerceIn(0, 100)
            val user = Regex("""User (\d+)%""").find(l)?.groupValues?.get(1)?.toIntOrNull()
            val system = Regex("""System (\d+)%""").find(l)?.groupValues?.get(1)?.toIntOrNull()
            if (user != null && system != null) return (user + system).coerceIn(0, 100)
        }
        return null
    }

    /**
     * df de qualquer Android: o novo (toybox, em KB) e o antigo (toolbox,
     * com "5.9G"). Devolve total e livre em bytes.
     */
    private fun parseDf(lines: List<String>): Pair<Long, Long> {
        val row = lines.lastOrNull { it.contains("/data") || it.first().isDigit() || it.startsWith("/") } ?: return 0L to 0L
        val cols = row.split(Regex("\\s+"))
        // toybox: Filesystem 1K-blocks Used Available Use% Mounted
        if (cols.size >= 4 && cols[1].toLongOrNull() != null && cols[3].toLongOrNull() != null) {
            return cols[1].toLong() * 1024 to cols[3].toLong() * 1024
        }
        // toolbox: /data 5.9G 1.1G 4.8G 4096
        val sizes = cols.drop(1).mapNotNull { sizeOf(it) }
        return if (sizes.size >= 3) sizes[0] to sizes[2] else 0L to 0L
    }

    private fun sizeOf(token: String): Long? {
        val m = Regex("""^([\d.]+)([KMGT]?)$""", RegexOption.IGNORE_CASE).matchEntire(token) ?: return null
        val n = m.groupValues[1].toDoubleOrNull() ?: return null
        val mult = when (m.groupValues[2].uppercase()) {
            "K" -> 1024.0
            "M" -> 1024.0 * 1024
            "G" -> 1024.0 * 1024 * 1024
            "T" -> 1024.0 * 1024 * 1024 * 1024
            else -> 1024.0
        }
        return (n * mult).toLong()
    }
}
