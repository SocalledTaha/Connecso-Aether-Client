package com.connecso.aether.core

import android.content.Context
import android.os.Build
import com.connecso.aether.data.ChainSettings
import com.connecso.aether.service.EngineLog
import com.connecso.aether.service.LogLevel
import org.json.JSONObject
import java.io.File

/**
 * Drives mihomo: writes its configuration, applies it, and attaches the tunnel
 * interface.
 *
 * There is one mihomo per process, not one per instance of this class. The
 * service and the UI both hold one and both talk to the same engine -- reading
 * the node list from the screen while the service carries traffic is the point,
 * not an accident.
 *
 * Order matters here and is the whole of Stage 2. mihomo must have its rules
 * before it is given the interface, because a mihomo with no configuration
 * routes everything DIRECT -- and a DIRECT route from this process is excluded
 * from the interface, so it would leave in the clear. Attaching last means
 * packets have nowhere to go until the rules exist, which is the safe failure.
 */
class ChainController(private val context: Context) {
    private val home: File get() = File(context.filesDir, "chain")

    val isAvailable: Boolean get() = NativeChainBridge.isAvailable

    /** Local SOCKS port that represents the live end-to-end route for measurements. */
    fun measurementSocksPort(carrierPort: Int?): Int? = when {
        applied != null -> ChainConfig.HOT_PING_PORT
        activeSocksPort != null -> activeSocksPort
        else -> carrierPort
    }

    /**
     * Applies the configuration and attaches [tunFd].
     *
     * @param socksPort Aether's SOCKS5 port, or null to dial nodes directly.
     *   When set, the listener must already be up: the provider fetch that
     *   happens inside this call travels through it.
     * @return null on success, or why it failed.
     */
    internal fun start(
        settings: ChainSettings,
        socksPort: Int?,
        tun: TunnelHandoff,
        lanSharing: LanSharingConfig? = null,
    ): String? = tun.use {
        if (!isAvailable) return "The exit chain is not available in this build"
        settings.startupError(hasUpstream = socksPort != null)?.let { return it }

        return runCatching {
            proxyOnly = false
            activeLanSharing = lanSharing
            prepareHome(settings, socksPort)

            initialise()?.let { return it }
            // Fetches every provider, so it reaches the network and can take a
            // while on a slow tunnel. It answers with an empty string when the
            // config was accepted and the reason when it was not.
            applyConfig()?.let { return it }
            // Aether is the safe carrier fallback only when this chain was
            // actually given its SOCKS listener. A direct exit chain has no
            // such proxy in its configuration.
            activeProxyName = ChainConfig.TUNNEL_PROXY.takeIf { socksPort != null }
            selectNode(settings.node, settings.favoriteCountries)
            startLogging()

            val failure = NativeChainBridge.startTun(
                fd = tun.take(),
                stack = ChainConfig.TUN_STACK,
                address = "${ChainConfig.TUN_IPV4},${ChainConfig.TUN_IPV6}",
                dns = ChainConfig.TUN_DNS,
            ).failureText()
            if (failure == null) {
                applied = settings.fingerprint()
                activeSocksPort = socksPort
            }
            failure
        }.getOrElse { error ->
            error.message ?: "The exit chain did not start"
        }
    }

    /** Start the selected subscription as a local proxy, without a TUN. */
    internal fun startProxy(
        settings: ChainSettings,
        socksPort: Int?,
        listenPort: Int,
        lanSharing: LanSharingConfig? = null,
    ): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        settings.startupError(hasUpstream = socksPort != null)?.let { return it }
        return runCatching {
            proxyOnly = true
            proxyOnlyListenPort = listenPort
            activeLanSharing = lanSharing
            home.mkdirs()
            File(home, "providers").mkdirs()
            File(home, "config.yaml").writeText(
                ChainConfig.renderProxy(settings, socksPort, listenPort, lanSharing),
            )
            val wanted = settings.sources.filter { it.enabled && it.url.isNotBlank() }
                .map { "${ChainConfig.providerKey(it.url)}.yaml" }.toSet() + "manual.txt"
            File(home, "providers").listFiles()?.forEach { if (it.name !in wanted) it.delete() }
            if (settings.manual.isNotBlank()) {
                File(home, "providers/manual.txt").writeText(settings.manual.trim() + "\n")
            }
            initialise()?.let { return it }
            applyConfig()?.let { return it }
            activeProxyName = if (socksPort != null) ChainConfig.TUNNEL_PROXY else null
            selectNode(settings.node, settings.favoriteCountries)
            startLogging()
            applied = settings.fingerprint()
            activeSocksPort = socksPort
            null
        }.getOrElse { error -> error.message ?: "The local exit proxy did not start" }
    }

    /**
     * Routes [tunFd] into a carrier's SOCKS5 listener.
     *
     * The same mihomo, doing less. [start] gives it a subscription to fetch and
     * a group to choose from; this gives it one proxy and a default route, and
     * uses it purely as the thing that turns an interface into connections. It
     * is the only thing in the build that can: Psiphon produces a listener on
     * loopback and nothing else, and a listener cannot carry a tun.
     *
     * No provider fetch happens here, which is why this returns in milliseconds
     * where [start] can take a while -- there is nothing to go and get.
     *
     * @param socksPort the carrier's listener, tunnel already established.
     * @param udp whether the carrier forwards datagrams.
     * @return null on success, or why it failed.
     */
    internal fun startCarrier(
        settings: ChainSettings,
        socksPort: Int,
        udp: Boolean,
        tun: TunnelHandoff,
        lanSharing: LanSharingConfig? = null,
    ): String? = tun.use {
        if (!isAvailable) return "This build cannot route a carrier: the chain library is missing"
        settings.startupError(hasUpstream = true)?.let { return it }

        return runCatching {
            proxyOnly = false
            activeLanSharing = lanSharing
            if (settings.enabled) {
                // The exit chain, dialled through the carrier instead of through
                // the engine. Same arrangement the engine path uses -- mihomo
                // owns the interface and reaches each node through a loopback
                // SOCKS5 -- so a user who has set up an exit chain keeps it when
                // they switch carrier, rather than having it silently dropped.
                //
                // prepareHome, not a bare write: this path fetches providers,
                // and that fetch travels through the carrier's listener, which
                // is why the carrier has to be established before we get here.
                prepareHome(settings, socksPort, ChainConfig.CARRIER_PROXY)
            } else {
                home.mkdirs()
                File(home, "config.yaml").writeText(
                    ChainConfig.renderCarrier(settings, socksPort, udp, lanSharing),
                )
            }

            initialise()?.let { return it }
            applyConfig()?.let { return it }
            activeProxyName = if (settings.enabled) ChainConfig.CARRIER_PROXY else null
            if (settings.enabled) selectNode(settings.node, settings.favoriteCountries)
            startLogging()

            val failure = NativeChainBridge.startTun(
                fd = tun.take(),
                stack = ChainConfig.TUN_STACK,
                address = "${ChainConfig.TUN_IPV4},${ChainConfig.TUN_IPV6}",
                dns = ChainConfig.TUN_DNS,
            ).failureText()
            if (failure == null) {
                // Deliberately not a fingerprint of [settings]. A carrier's
                // configuration is the port it was handed, and that changes
                // every time the carrier restarts -- treating it as current
                // because the user's chain settings have not moved would leave
                // a config pointed at a port nothing is listening on.
                applied = settings.fingerprint().takeIf { settings.enabled }
                activeSocksPort = socksPort
            }
            failure
        }.getOrElse { error ->
            error.message ?: "The carrier route did not start"
        }
    }

    /**
     * Whether the running engine was configured from [settings].
     *
     * The node list comes from the live engine, so after editing a subscription
     * it describes the previous one until the chain is restarted. Without this
     * the screen shows the old subscription's nodes as though they were the new
     * one's -- which is what a user reads as "delete did nothing".
     */
    fun isRunningConfigCurrent(settings: ChainSettings): Boolean =
        applied != null && applied == settings.fingerprint()

    /** Rebuild the live second-hop configuration without restarting the VPN. */
    fun reconfigure(settings: ChainSettings, lanSharing: LanSharingConfig? = activeLanSharing): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        if (applied == null) return null
        return runCatching {
            activeLanSharing = lanSharing
            if (proxyOnly) {
                home.mkdirs()
                File(home, "providers").mkdirs()
                File(home, "config.yaml").writeText(
                    ChainConfig.renderProxy(settings, activeSocksPort, proxyOnlyListenPort, lanSharing),
                )
            } else {
                prepareHome(settings, activeSocksPort, activeProxyName ?: ChainConfig.TUNNEL_PROXY)
            }
            val failure = applyConfig()
            if (failure != null) return failure
            selectNode(settings.node, settings.favoriteCountries)
            applied = settings.fingerprint()
            null
        }.getOrElse { it.message ?: "The live exit chain could not be updated" }
    }

    /**
     * Load a changed destination list while Aether is connected, without
     * replacing the active VPN route. When Mihomo already owns the chain, keep
     * its current selection; otherwise start only its local proxy front end,
     * fed by Aether's existing SOCKS listener, and leave the VPN interface
     * untouched.
     */
    fun refreshDestinationsPreservingRoute(
        settings: ChainSettings,
        socksPort: Int,
        lanSharing: LanSharingConfig? = activeLanSharing,
    ): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        val selected = if (applied != null) nodes().selected else null
        val updated = settings.copy(node = selected ?: "DIRECT")
        return if (applied != null) {
            reconfigure(updated, lanSharing)
        } else {
            startProxy(
                settings = updated,
                socksPort = socksPort,
                listenPort = ChainConfig.DESTINATIONS_PROXY_PORT,
                lanSharing = lanSharing,
            )
        }
    }

    fun stop() {
        applied = null
        activeProxyName = null
        activeSocksPort = null
        activeLanSharing = null
        proxyOnly = false
        if (!isAvailable) return
        // Drained first: the lines explaining why a session ended are written
        // during teardown, and shutdown discards anything still buffered.
        collectEvents()
        NativeChainBridge.invoke("stopLog")
        NativeChainBridge.stopTun()
        // Closes listeners and drops the parsed config. Without it a later start
        // inherits the previous run's providers and selected node.
        NativeChainBridge.invoke("shutdown")
    }

    /**
     * The nodes mihomo knows about, and which one is carrying traffic.
     *
     * Only answers while the chain is running: the list comes from the live
     * engine, not from the subscription file, because until a provider has been
     * fetched and parsed there is nothing to list. That is why the screen asks
     * the user to connect first rather than showing an empty list.
     */
    fun nodes(): ChainNodes {
        val reply = NativeChainBridge.invoke("getProxies")
        val data = reply.data as? JSONObject ?: return ChainNodes()
        val proxies = data.optJSONObject("proxies") ?: return ChainNodes()
        val group = proxies.optJSONObject(ChainConfig.EXIT_GROUP) ?: return ChainNodes()
        val members = group.optJSONArray("all") ?: return ChainNodes()

        // Read from the provider files mihomo has already fetched, because it
        // reports a node's protocol but not its security layer -- and a
        // REALITY node arrives looking like any other VLESS one.
        val reality = RealityNodes.detect(home)
        val endpoints = NodeEndpointCatalog.read(home)

        val nodes = buildList {
            for (index in 0 until members.length()) {
                val name = members.optString(index).takeIf { it.isNotBlank() } ?: continue
                val entry = proxies.optJSONObject(name)
                add(
                    ChainNode(
                        name = name,
                        kind = entry?.optString("type").orEmpty().ifBlank { "Unknown" },
                        delay = entry?.optJSONArray("history")
                            ?.let { history -> history.optJSONObject(history.length() - 1)?.optInt("delay", 0) }
                            ?.takeIf { it > 0 },
                        delayUpdatedAt = entry?.optJSONArray("history")
                            ?.let { history -> history.optJSONObject(history.length() - 1)?.optString("time") }
                            ?.takeIf { !it.isNullOrBlank() && it != "null" },
                        endpoint = endpoints[name],
                        supported = name !in reality,
                    ),
                )
            }
        }
        val selected = group.optString("now").takeIf { it.isNotBlank() }
            ?.let {
                if (it == activeProxyName || it == ChainConfig.TUNNEL_PROXY || it == ChainConfig.CARRIER_PROXY) {
                    "DIRECT"
                } else {
                    it
                }
            }
        return ChainNodes(nodes, selected)
    }

    /**
     * The raw proxy selected by the exit group, for engine operations that
     * address proxies by their internal name (health checks, for example).
     * The UI-facing [ChainNodes.selected] intentionally turns the carrying
     * tunnel into `DIRECT`/WARP, which is a label and not a mihomo proxy name.
     */
    fun selectedProxyName(): String? {
        val reply = NativeChainBridge.invoke("getProxies")
        val data = reply.data as? JSONObject ?: return null
        return data.optJSONObject("proxies")
            ?.optJSONObject(ChainConfig.EXIT_GROUP)
            ?.optString("now")
            ?.takeIf { it.isNotBlank() }
    }

    /** Force-fetch every enabled subscription provider and report the first failure. */
    fun refreshProviders(settings: ChainSettings): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        val providers = settings.sources
            .filter { it.enabled && it.url.isNotBlank() }
            .map { it.name to ChainConfig.providerKey(it.url) }
        val failures = mutableListOf<String>()
        for ((sourceName, providerName) in providers) {
            val failure = NativeChainBridge.invoke("updateProxyProvider", providerName).failureText()
            if (failure != null) failures += "$sourceName: $failure"
        }
        return failures.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    /** Refresh one live subscription provider, used by its background schedule. */
    fun refreshProvider(sourceUrl: String): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        return NativeChainBridge.invoke("updateProxyProvider", ChainConfig.providerKey(sourceUrl)).failureText()
    }

    /**
     * Switches the live chain to [node].
     *
     * Takes effect on the next connection rather than needing a reconnect, which
     * is why this is worth having at all: picking a node is otherwise a
     * disconnect, a settings change and a reconnect.
     *
     * @return null on success, or why it failed.
     */
    fun select(node: String): String? {
        if (!isAvailable) return "The exit chain is not available in this build"
        val target = if (node == "DIRECT") {
            activeProxyName ?: ChainConfig.TUNNEL_PROXY
        } else {
            node
        }
        val reply = NativeChainBridge.invoke(
            "changeProxy",
            JSONObject().put("group-name", ChainConfig.EXIT_GROUP).put("proxy-name", target),
        )
        val failure = reply.failureText()
        // The activity and service hold separate controllers around one
        // process-wide mihomo instance. If a direct selection arrives before
        // this controller has observed the start path, try the alternate
        // reserved carrier name once; only one exists in either rendered
        // configuration.
        if (node == "DIRECT" && failure?.contains("proxy not exist", ignoreCase = true) == true) {
            val alternate = if (target == ChainConfig.CARRIER_PROXY) {
                ChainConfig.TUNNEL_PROXY
            } else {
                ChainConfig.CARRIER_PROXY
            }
            return NativeChainBridge.invoke(
                "changeProxy",
                JSONObject().put("group-name", ChainConfig.EXIT_GROUP).put("proxy-name", alternate),
            ).failureText()
        }
        if (node == "DIRECT" && failure == null) activeProxyName = target
        return failure
    }

    /**
     * Measure the node socket RTT through Aether's carrier SOCKS listener.
     * This deliberately does not call Mihomo's delay API: probing a node must
     * not borrow or mutate the live exit engine's health-check state.
     */
    fun probeNodeEndpoint(node: String): Int? {
        val endpoint = NodeEndpointCatalog.read(home)[node] ?: return null
        if (endpoint.datagram) return probeDatagramNode(node)
        val peer = if (endpoint.host.contains(':')) "[${endpoint.host}]:${endpoint.port}" else "${endpoint.host}:${endpoint.port}"
        return probeEndpointThroughCarrier(peer, activeSocksPort)
    }

    /** Measure an endpoint from the active Aether/carrier SOCKS route, without using the exit engine. */
    fun probeEndpointThroughCarrier(peer: String, carrierPort: Int?): Int? {
        val port = carrierPort?.takeIf { it in 1..65535 } ?: return null
        val (host, destinationPort) = splitPeer(peer) ?: return null
        return runCatching {
            // Resolve outside the timed interval, matching the endpoint RTT used in 0.1.4.
            val target = java.net.InetAddress.getAllByName(host).firstOrNull() ?: return null
            java.net.Socket().use { socket ->
                socket.soTimeout = DELAY_TEST_TIMEOUT_MS.toInt()
                socket.connect(java.net.InetSocketAddress("127.0.0.1", port), DELAY_TEST_TIMEOUT_MS.toInt())
                val input = java.io.DataInputStream(socket.getInputStream())
                val output = java.io.DataOutputStream(socket.getOutputStream())
                output.write(byteArrayOf(5, 1, 0)); output.flush()
                if (input.readUnsignedByte() != 5 || input.readUnsignedByte() != 0) return null
                val started = android.os.SystemClock.elapsedRealtime()
                val address = target.address
                when (address.size) {
                    4 -> output.write(byteArrayOf(5, 1, 0, 1) + address)
                    16 -> output.write(byteArrayOf(5, 1, 0, 4) + address)
                    else -> return null
                }
                output.write((destinationPort ushr 8) and 0xff)
                output.write(destinationPort and 0xff)
                output.flush()
                if (input.readUnsignedByte() != 5) return null
                val reply = input.readUnsignedByte()
                input.readUnsignedByte()
                when (input.readUnsignedByte()) {
                    1 -> input.readFully(ByteArray(4))
                    3 -> input.readFully(ByteArray(input.readUnsignedByte()))
                    4 -> input.readFully(ByteArray(16))
                    else -> return null
                }
                input.readFully(ByteArray(2))
                if (reply != 0) return null
                (android.os.SystemClock.elapsedRealtime() - started).toInt().coerceAtLeast(1)
            }
        }.getOrNull()
    }

    private fun splitPeer(peer: String): Pair<String, Int>? {
        val value = peer.trim()
        val host: String
        val port: Int
        if (value.startsWith('[')) {
            val close = value.indexOf(']')
            if (close <= 1 || value.getOrNull(close + 1) != ':') return null
            host = value.substring(1, close)
            port = value.substring(close + 2).toIntOrNull() ?: return null
        } else {
            val colon = value.lastIndexOf(':')
            if (colon <= 0) return null
            host = value.substring(0, colon)
            port = value.substring(colon + 1).toIntOrNull() ?: return null
        }
        return if (host.isNotBlank() && port in 1..65535) host to port else null
    }

    /** Datagram-only nodes cannot answer a TCP endpoint handshake; retain the legacy route probe for them. */
    private fun probeDatagramNode(node: String): Int? {
        if (!isAvailable) return null
        val before = nodes().nodes.firstOrNull { it.name == node }?.delayUpdatedAt
        val result = NativeChainBridge.invoke(
            "asyncTestDelay",
            JSONObject().put("proxy-name", node)
                .put("test-url", DESTINATION_PING_URL)
                .put("timeout", DELAY_TEST_TIMEOUT_MS),
        )
        if (result.failureText() != null) return null
        val deadline = android.os.SystemClock.elapsedRealtime() + DELAY_TEST_TIMEOUT_MS + 300L
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(100L)
            val measured = nodes().nodes.firstOrNull { it.name == node } ?: continue
            if (measured.delayUpdatedAt != null && measured.delayUpdatedAt != before) return measured.delay
        }
        return null
    }

    /**
     * Moves mihomo's log into the app's, where the diagnostics report can reach
     * it. Best effort: losing the log is not a reason to refuse to connect.
     */
    private fun startLogging() {
        if (!NativeChainBridge.listenForEvents()) return
        NativeChainBridge.invoke("startLog")
    }

    /**
     * Copies buffered events into [EngineLog].
     *
     * Only the log ones. The stream also carries a traffic sample and a record
     * of every connection, which on a phone is thousands of lines an hour and
     * would name every host the user visited in a report they might send us.
     */
    fun collectEvents() {
        if (!isAvailable) return
        NativeChainBridge.drainEvents().forEach { batch ->
            runCatching {
                val messages = JSONObject(batch).optJSONArray("arguments") ?: return@runCatching
                for (index in 0 until messages.length()) {
                    val message = messages.optJSONObject(index) ?: continue
                    if (message.optString("type") != "log") continue
                    val data = message.optJSONObject("data") ?: continue
                    val payload = data.optString("payload").ifBlank { data.toString() }
                    EngineLog.record(levelOf(data.optString("logLevel")), "chain", payload)
                }
            }
        }
    }

    private fun levelOf(level: String): LogLevel = when (level.lowercase()) {
        "error" -> LogLevel.ERROR
        "warning", "warn" -> LogLevel.WARN
        "debug" -> LogLevel.DEBUG
        else -> LogLevel.INFO
    }

    private fun prepareHome(
        settings: ChainSettings,
        socksPort: Int?,
        proxyName: String = ChainConfig.TUNNEL_PROXY,
    ) {
        home.mkdirs()
        val providers = File(home, "providers")
        providers.mkdirs()
        File(home, "config.yaml").writeText(
            ChainConfig.render(settings, socksPort, proxyName, activeLanSharing),
        )

        // Cached node lists for subscriptions the user has since removed. They
        // are not merely clutter: mihomo keys its own state by provider name, so
        // leaving them means a removed subscription's nodes can come back.
        val wanted = settings.sources
            .filter { it.enabled && it.url.isNotBlank() }
            .map { "${ChainConfig.providerKey(it.url)}.yaml" }
            .toSet() + "manual.txt"
        providers.listFiles()?.forEach { file ->
            if (file.name !in wanted) {
                file.delete()
            }
        }
        // Only when there is something to write. The renderer declares the file
        // provider on the same condition, so a missing file and a missing
        // provider always agree -- a provider pointing at a path that is not
        // there is a config mihomo rejects outright.
        if (settings.manual.isNotBlank()) {
            File(home, "providers/manual.txt").writeText(settings.manual.trim() + "\n")
        }
    }

    private fun initialise(): String? {
        val reply = NativeChainBridge.invoke(
            "initClash",
            JSONObject()
                .put("home-dir", home.absolutePath)
                // mihomo uses this to decide whether it can read socket owners
                // from the kernel or has to walk /proc. We ask it not to look at
                // all, but it is read before that setting is applied.
                .put("version", Build.VERSION.SDK_INT),
        )
        return reply.failureText()
    }

    private fun applyConfig(): String? {
        val reply = NativeChainBridge.invoke(
            "setupConfig",
            JSONObject()
                .put("selected-map", JSONObject())
                .put("test-url", "http://www.gstatic.com/generate_204"),
        )
        return reply.failureText()?.let { "The chain rejected its configuration: $it" }
    }

    /**
     * Restores the node the user last chose, or resolves an Auto/favorite
     * launcher shortcut after providers have loaded.
     *
     * Failure is not fatal and is deliberately not propagated: a subscription
     * that dropped or renamed that node should leave the chain running on
     * whichever node the group defaults to, not refuse to start.
     */
    private fun selectNode(node: String?, favoriteCountries: List<String> = emptyList()) {
        val requested = when {
            node.equals("AUTO", ignoreCase = true) -> {
                chooseAutoNode(nodes().nodes, favoriteCountries) ?: "DIRECT"
            }
            node?.startsWith("COUNTRY:", ignoreCase = true) == true -> {
                val country = node.substringAfter(':').uppercase(java.util.Locale.ROOT)
                nodes().nodes
                    .filter { it.supported && chainCountryCode(it.name) == country }
                    .minWithOrNull(
                        compareBy<ChainNode> { it.delay ?: Int.MAX_VALUE }
                            .thenBy { it.name.lowercase(java.util.Locale.ROOT) },
                    )?.name ?: "DIRECT"
            }
            else -> node?.takeIf { it.isNotBlank() } ?: "DIRECT"
        }
        val failure = select(requested) ?: return
        EngineLog.record(LogLevel.WARN, "chain", "could not select $requested: $failure")

        // Destination state belongs to the second engine. A stale/renamed
        // subscription node must not pull down, retry, or change the Aether
        // carrier that is already up underneath it. When that carrier exists,
        // explicitly keep traffic on it if the requested exit is unavailable.
        val carrier = activeProxyName ?: return
        if (requested.equals("DIRECT", ignoreCase = true) || requested == carrier) return
        val fallbackFailure = select("DIRECT")
        if (fallbackFailure == null) {
            EngineLog.record(
                LogLevel.WARN,
                "chain",
                "destination $requested unavailable; keeping the active carrier route",
            )
        } else {
            EngineLog.record(
                LogLevel.ERROR,
                "chain",
                "destination $requested and carrier fallback $carrier could not be selected: $fallbackFailure",
            )
        }
    }

    private fun chooseAutoNode(nodes: List<ChainNode>, favorites: List<String>): String? {
        val eligible = nodes.filter { it.supported && !it.name.equals("DIRECT", true) && !it.name.equals("WARP", true) }
        val priority = listOf(setOf("NL", "DE", "GB", "TR"), setOf("FR", "US"), setOf("CA", "IT"))
        fun tier(node: ChainNode): Int {
            val country = chainCountryCode(node.name)
            if (country != null && country in favorites) return 0
            val rank = priority.indexOfFirst { country != null && country in it }
            return (if (rank >= 0) rank + 1 else 4) + if (favorites.isNotEmpty()) 1 else 0
        }
        return eligible.minWithOrNull(
            compareBy<ChainNode> { tier(it) }
                .thenBy { it.delay ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase(java.util.Locale.ROOT) },
        )?.name
    }

    private fun chainCountryCode(name: String): String? {
        val upper = name.uppercase(java.util.Locale.ROOT)
        val aliases = mapOf(
            "USA" to "US", "UK" to "GB", "DEU" to "DE", "FRA" to "FR", "NLD" to "NL", "CAN" to "CA",
            "CZECH REPUBLIC" to "CZ", "CZECHIA" to "CZ", "CZECH REP." to "CZ",
        )
        aliases.entries.firstOrNull { (alias, _) ->
            Regex("(?:^|[\\s|_:/-])${Regex.escape(alias)}(?=$|[\\s|_:/-])").containsMatchIn(upper)
        }?.value?.let { return it }
        Regex("(?:^|[\\s|_:/-])([A-Z]{2})(?=$|[\\s|_:/-])").find(upper)
            ?.groupValues?.getOrNull(1)?.takeIf { it in java.util.Locale.getISOCountries() }?.let { return it }
        return java.util.Locale.getISOCountries().firstOrNull { code ->
            val label = java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH)
            label.isNotBlank() && upper.contains(label.uppercase(java.util.Locale.ROOT))
        }
    }

    internal companion object {
        const val DELAY_TEST_TIMEOUT_MS = 5_000L
        const val DESTINATION_PING_URL = "https://www.google.com/generate_204"

        // The UI and VPN service hold separate controllers for one native
        // Mihomo instance, so its live mode belongs beside the shared runtime.
        @Volatile private var activeLanSharing: LanSharingConfig? = null
        @Volatile private var proxyOnly = false
        @Volatile private var proxyOnlyListenPort = ChainConfig.HOT_PING_PORT

        /**
         * What the running engine was configured from.
         *
         * On the companion because there is one mihomo per process, not one per
         * instance of this class -- the service starts it and the screen reads
         * from it, and both need the same answer.
         */
        @Volatile
        var applied: String? = null

        /** The reserved WARP SOCKS proxy name in the active process-wide config. */
        @Volatile
        var activeProxyName: String? = null

        @Volatile
        private var activeSocksPort: Int? = null

        /** URLs already warmed for node ping, matching the connection hot-ping behavior. */
    }
}

/** What the running chain reports about its nodes. */
data class ChainNodes(
    val nodes: List<ChainNode> = emptyList(),
    /** The one carrying traffic, which is not always the one the user picked. */
    val selected: String? = null,
)

data class ChainNode(
    val name: String,
    val kind: String,
    /** Milliseconds through the tunnel, or null when the last test failed. */
    val delay: Int?,
    /** Timestamp of the current mihomo RTT sample; used to distinguish new pings from cached history. */
    val delayUpdatedAt: String? = null,
    /** Provider endpoint used for a fresh TCP RTT through Aether. */
    val endpoint: NodeEndpoint? = null,
    /**
     * False when this build's engine cannot authenticate with the node.
     *
     * REALITY, today. The node itself is fine and will work here again once
     * the engine can speak it, which is why it is listed rather than hidden --
     * a node quietly missing from a subscription reads as a broken link.
     */
    val supported: Boolean = true,
)
