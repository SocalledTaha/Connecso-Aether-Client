package com.connecso.aether.core

import android.content.Context
import com.connecso.aether.data.*
import com.connecso.aether.service.EngineLog
import com.connecso.aether.service.LogLevel
import com.connecso.aether.service.NetworkIdentity
import kotlinx.coroutines.*
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

data class EndpointPreparation(val config: String, val engine: PreparedEngine)

/** The same discovery policy as the Routes screen, with time reserved for connecting. */
class AutomaticEndpointPreparation(
    private val backend: EndpointDiscoveryBackend,
    private val provision: suspend (String) -> Result<Unit>,
    private val prepare: suspend (String) -> Result<PreparedEngine>,
    private val networkUnchanged: () -> Boolean = { true },
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    suspend fun run(
        base: String,
        budgetMillis: Long,
        hints: List<EndpointScanResult> = emptyList(),
        onUpdate: (DiscoveryUpdate) -> Unit = {},
    ): Result<EndpointPreparation> {
        val started = nowMillis()
        if (!networkUnchanged()) return Result.failure(IllegalStateException("network unavailable before identity preparation"))
        // Provision once before trying profiles. An enrollment failure must
        // not turn into five more attempts disguised as endpoint searches.
        val provisioned = provision(base)
        provisioned.exceptionOrNull()?.let { return Result.failure(it) }
        if (!networkUnchanged()) return Result.failure(IllegalStateException("network changed during identity preparation"))
        val settings = settings(base)
        val remaining = budgetMillis - (nowMillis() - started) - CONNECT_RESERVE_MS
        if (remaining <= 0) return Result.failure(IllegalStateException("identity preparation used the connection budget"))
        // A previously verified endpoint is the normal fast path. Re-test it
        // once on this network and connect immediately; run the wider profile
        // search only when that endpoint is no longer usable.
        val preferred = hints.firstOrNull { it.profile != null && it.peer.isNotBlank() }
        if (preferred != null && canTryRemembered(remaining, networkUnchanged)) {
            val rememberedProfile = requireNotNull(preferred.profile)
            val rememberedConfig = JSONObject(configuration(base, rememberedProfile.applyTo(settings).copy(
                customEndpoint = preferred.peer,
                endpointMode = EndpointMode.CUSTOM_ONLY,
                scanStrategy = ScanStrategy.TURBO,
            ))).put("peerFallback", false).toString()
            val rememberedTimeout = minOf(REMEMBERED_ENDPOINT_TIMEOUT_MS, remaining)
            val timedOut = AtomicBoolean(false)
            // prepare() enters blocking native code. A coroutine timeout alone
            // cannot interrupt that call, so cancel the native preparation at
            // the remembered-endpoint deadline before the wider scan begins.
            val parentContext = currentCoroutineContext()
            val timeoutScope = CoroutineScope(
                parentContext + SupervisorJob(parentContext[Job]),
            )
            val timeoutJob = timeoutScope.launch {
                delay(rememberedTimeout)
                timedOut.set(true)
                NativeAetherBridge.cancelPrepare()
            }
            val rememberedEngine = try {
                withTimeoutOrNull(rememberedTimeout) {
                    prepare(rememberedConfig).getOrNull()
                }
            } finally {
                timeoutJob.cancel()
                timeoutScope.cancel()
            }
            if (timedOut.get()) {
                EngineLog.record(LogLevel.INFO, "auto-scanner", "remembered endpoint exceeded ${rememberedTimeout}ms; continuing discovery")
            }
            if (rememberedEngine != null && networkUnchanged()) {
                return Result.success(EndpointPreparation(rememberedConfig, rememberedEngine))
            }
        }
        val discovered = EndpointDiscovery(backend, networkUnchanged, nowMillis).discover(
            settings, settings.transport, hints.drop(if (preferred == null) 0 else 1), budgetMillis = remaining, targetVerified = 1,
            onUpdate = onUpdate,
        )
        if (!networkUnchanged() || discovered.stage != DiscoveryStage.COMPLETE) {
            return Result.failure(IllegalStateException("endpoint discovery cancelled or network changed"))
        }
        val selected = discovered.results.firstOrNull { it.successfulChecks > 0 }
            ?: return Result.failure(IllegalStateException(
                "automatic endpoint discovery found no traffic-verified route: " +
                    discovered.diagnostics.joinToString("; ").ifBlank { discovered.failureSummary },
            ))
        val config = JSONObject(configuration(base, selected.applyTo(settings)))
            .put("peerFallback", false).toString()
        return prepare(config).map { EndpointPreparation(config, it) }
    }

    companion object {
        const val CONNECT_RESERVE_MS = 10_000L
        const val REMEMBERED_ENDPOINT_TIMEOUT_MS = 4_000L

        private fun canTryRemembered(remaining: Long, networkUnchanged: () -> Boolean) = remaining > 1_000L && networkUnchanged()

        fun settings(base: String): AppSettings {
            val json = JSONObject(base)
            val tls = JSONObject(base).put("splitSni", json.optBoolean("fragmentSni", true))
            // The automatic planner's shape is part of the tested recipe.
            if (json.optString("fragmentMode", "auto") == "auto" &&
                json.optString("helloShape") in listOf("records", "compact")) {
                tls.put("fragmentMode", json.getString("helloShape"))
            }
            return AppSettings(
                transport = TunnelProtocol.entries.firstOrNull { it.wireName == json.optString("transport") } ?: TunnelProtocol.AUTO,
                scanStrategy = ScanStrategy.entries.firstOrNull { it.wireName == json.optString("scanMode") } ?: ScanStrategy.TURBO,
                dualStack = json.optString("ipScan", "both") !in listOf("v4", "4", "ipv4"),
                noizeProfile = json.optString("noize", "firewall"),
                fragmentTls = json.optBoolean("fragmentTls"),
                encryptedHello = json.optBoolean("encryptedHello"),
                tlsOptions = TlsOptions.decode(tls.toString()),
                tlsGroups = json.optString("tlsGroups"),
            )
        }

        /** Change only the tested recipe; retain identity, proxy, auth and routing policy. */
        fun configuration(base: String, settings: AppSettings): String {
            val json = JSONObject(base)
                .put("transport", settings.transport.wireName)
                .put("scanMode", settings.scanStrategy.wireName)
                .put("fragmentTls", settings.fragmentTls).put("encryptedHello", settings.encryptedHello)
                .put("tlsGroups", settings.tlsGroups).put("noize", settings.noizeProfile)
            if (json.optString("ipScan") !in listOf("v6", "6", "ipv6")) {
                json.put("ipScan", if (settings.dualStack) "both" else "v4")
            }
            json.remove("peer")
            json.put("peerFallback", false)
            if (settings.customEndpoint.isNotBlank()) json.put("peer", settings.customEndpoint)
            settings.tlsOptions.applyTo(json)
            return json.toString()
        }
    }
}

/** Used by both the direct VPN engine and Aether's lane in the carrier race. */
suspend fun prepareEndpointEngine(context: Context, config: String, budgetMillis: Long): Result<EndpointPreparation> {
    if (!JSONObject(config).optBoolean("advancedDiscovery")) {
        return withContext(Dispatchers.IO) { NativeAetherBridge.prepare(config) }.map { EndpointPreparation(config, it) }
    }
    return coroutineScope {
        val network = NetworkIdentity.current(context)
        var expired = false
        val sameNetwork = {
            val current = NetworkIdentity.current(context)
            !expired && current.online && current.key == network.key && current.handle == network.handle
        }
        val settings = AutomaticEndpointPreparation.settings(config)
        val memory = EndpointDiscoveryMemory(context)
        val watchdog = launch {
            val deadline = System.nanoTime() / 1_000_000 + budgetMillis
            while (isActive) {
                if (System.nanoTime() / 1_000_000 >= deadline || !sameNetwork()) {
                    expired = true
                    NativeAetherBridge.cancelPrepare()
                    NativeAetherBridge.cancelScan()
                }
                delay(100)
            }
        }
        try {
            AutomaticEndpointPreparation(
                backend = NativeEndpointDiscovery(context, sameNetwork) { AutomaticEndpointPreparation.configuration(config, it) },
                provision = { withContext(Dispatchers.IO) { NativeAetherBridge.provision(it) }.map { } },
                prepare = { candidate ->
                    withContext(Dispatchers.IO) { NativeAetherBridge.prepare(candidate) }.onSuccess { engine ->
                        val candidateSettings = AutomaticEndpointPreparation.settings(candidate)
                        memory.rememberConnected(network.key, candidateSettings, engine.peer)
                    }
                },
                networkUnchanged = sameNetwork,
            ).run(config, budgetMillis, withContext(Dispatchers.IO) {
                val pinned = JSONObject(config).optString("peer").takeIf { it.isNotBlank() }?.let {
                    EndpointScanResult(it, 0, EndpointProbeProfile.from(settings))
                }
                listOfNotNull(pinned) + memory.read(network.key, settings)
            }) { update ->
                if (update.results.any { it.successfulChecks > 0 }) memory.write(network.key, settings, update.results)
            }.also { result ->
                result.fold(
                    onSuccess = { EngineLog.record(LogLevel.INFO, "auto-scanner", "traffic-verified ${JSONObject(it.config).optString("transport")} endpoint ${it.engine.peer}") },
                    onFailure = { EngineLog.record(LogLevel.WARN, "auto-scanner", it.message ?: "preparation failed") },
                )
            }
        } finally { watchdog.cancel() }
    }
}
