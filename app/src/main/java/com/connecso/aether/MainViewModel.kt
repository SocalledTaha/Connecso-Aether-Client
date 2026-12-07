package com.connecso.aether

import android.app.Application
import android.os.FileObserver
import androidx.annotation.StringRes
import com.connecso.aether.core.AppLocale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.connecso.aether.core.ChainController
import com.connecso.aether.core.ChainNode
import com.connecso.aether.core.EndpointDiscovery
import com.connecso.aether.core.NativeEndpointDiscovery
import com.connecso.aether.core.DiscoveryStage
import com.connecso.aether.core.DiscoveryUpdate
import com.connecso.aether.data.EndpointDiscoveryMemory
import com.connecso.aether.core.EndpointScanResult
import com.connecso.aether.core.MoatClient
import com.connecso.aether.core.TorBridges
import com.connecso.aether.core.NativeAetherBridge
import com.connecso.aether.core.PsiphonConfig
import com.connecso.aether.data.AddressReporter
import com.connecso.aether.data.AppRelease
import com.connecso.aether.data.AppUpdateManager
import com.connecso.aether.data.UpdateDownload
import com.connecso.aether.data.AppSettings
import com.connecso.aether.data.ChainSource
import com.connecso.aether.data.SubscriptionUsage
import com.connecso.aether.data.SubscriptionUsageStore
import com.connecso.aether.data.EndpointMode
import com.connecso.aether.data.EngineMode
import com.connecso.aether.data.TorBridge
import com.connecso.aether.data.TunnelProtocol
import com.connecso.aether.data.SettingsRepository
import com.connecso.aether.data.AutoPlanner
import com.connecso.aether.data.NetworkKey
import com.connecso.aether.data.UpdateChecker
import com.connecso.aether.service.NetworkIdentity
import com.connecso.aether.service.AetherVpnService
import com.connecso.aether.service.EngineLog
import com.connecso.aether.service.EngineStage
import com.connecso.aether.service.LogLevel
import com.connecso.aether.service.EngineStatusStore
import com.connecso.aether.service.TrafficMeter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

/**
 * Something the bridge fetch has to say, and whether it is a fault.
 *
 * Tor answering "nothing recommended here" is not a failure and must not be
 * dressed as one; failing to reach Tor at all is.
 */
data class BridgeMessage(val text: String, val isError: Boolean)

/** Something to tell the user about their identity, after an export or import. */
data class IdentityMessage(val text: String, val isError: Boolean = false)

enum class EndpointOperation {
    SCANNING,
    TESTING,
    CANCELLING,
}

enum class UpdateCheckUiState {
    IDLE,
    CHECKING,
    UPDATE_AVAILABLE,
    UP_TO_DATE,
    FAILED,
}

data class EndpointScannerState(
    val operation: EndpointOperation? = null,
    val results: List<EndpointScanResult> = emptyList(),
    val message: String? = null,
    val error: String? = null,
    val discovery: DiscoveryUpdate? = null,
)

/**
 * What the running chain has to say about its nodes.
 *
 * [available] is separate from an empty list on purpose. No nodes because the
 * chain is not running, and no nodes because the subscription returned none, are
 * different problems and the screen says different things about them.
 */
data class ChainState(
    val available: Boolean = false,
    val nodes: List<ChainNode> = emptyList(),
    val selected: String? = null,
    val busy: Boolean = false,
    /**
     * How far a delay run has got, as done to total.
     *
     * A thousand nodes take minutes however they are batched, and "Testing…"
     * with no number is indistinguishable from a run that has died.
     */
    val testProgress: Pair<Int, Int>? = null,
    /** Node names whose current RTT probe is in flight. */
    val testingNodes: Set<String> = emptySet(),
    val error: String? = null,
    /** The engine is running a configuration the settings no longer describe. */
    val stale: Boolean = false,
)

private data class SubscriptionUsageRequest(
    val source: ChainSource?,
    val proxyPort: Int?,
)

private fun destinationCountryCode(name: String): String? {
    val upper = name.uppercase(java.util.Locale.ROOT)
    val aliases = mapOf(
        "USA" to "US", "UK" to "GB", "UAE" to "AE", "KSA" to "SA",
        "CZECH REPUBLIC" to "CZ", "CZECHIA" to "CZ", "CZECH REP." to "CZ",
        "DEU" to "DE", "AUT" to "AT", "FIN" to "FI", "FRA" to "FR",
        "NLD" to "NL", "SWE" to "SE", "NOR" to "NO", "CHE" to "CH",
        "CAN" to "CA", "AUS" to "AU", "JPN" to "JP", "SGP" to "SG",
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

/**
 * The address seen on each side of the tunnel.
 *
 * Both nullable and for different reasons. [real] is absent until the app has
 * been open while disconnected long enough to look it up; [tunnel] is absent
 * whenever no session is carrying traffic.
 */
data class AddressPair(
    val real: String? = null,
    val tunnel: String? = null,
)

data class SpeedTestState(
    val running: Boolean = false,
    val mbps: Double? = null,
    val seconds: Double? = null,
    val error: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    /**
     * A string resource, in whatever language the app is set to.
     *
     * These messages are read on screen, so they follow the setting rather than
     * the phone. The context an AndroidViewModel holds is the application's,
     * which the activity's locale wrapping never touches -- so it is wrapped
     * here on the way past.
     */
    private fun say(@StringRes id: Int, vararg args: Any): String =
        AppLocale.wrap(getApplication<Application>()).getString(id, *args)

    private val repository = SettingsRepository(application)
    // Reaches the same mihomo the service is running: there is one per process.
    private val chain = ChainController(application)

    val settings = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    /**
     * Whether [settings] holds what is on disk yet, or still the placeholder.
     *
     * DataStore cannot be read synchronously, so the first value every screen
     * sees is a default that agrees with nothing the user has chosen. Most of
     * the interface can live with that for a frame. Anything that acts on a
     * setting rather than drawing it cannot: the placeholder says the language
     * is System, and an activity built for Persian read that as a change and
     * rebuilt itself, only to be told the same thing again by the next
     * placeholder -- a loop that never reached the real value.
     */
    val settingsLoaded: StateFlow<Boolean> = repository.settings
        .map { true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )
    val engineStatus = EngineStatusStore.status
    val hotPingMs = EngineStatusStore.hotPingMs
    private val mutableSpeedTest = MutableStateFlow(SpeedTestState())
    val speedTest = mutableSpeedTest.asStateFlow()

    fun refreshHotPing() {
        if (EngineStatusStore.status.value.stage != EngineStage.CONNECTED) return
        runCatching {
            getApplication<Application>().startService(AetherVpnService.pingIntent(getApplication()))
        }
    }

    /** Downloads a measured payload through the live route, matching desktop speed test behavior. */
    fun runSpeedTest() {
        if (mutableSpeedTest.value.running) return
        viewModelScope.launch {
            mutableSpeedTest.value = SpeedTestState(running = true)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val status = EngineStatusStore.status.value
                    check(status.stage == EngineStage.CONNECTED) { "Connect before running a speed test." }
                    val port = chain.measurementSocksPort(status.carrierSocksPort)
                        ?: error("The active route has no local SOCKS endpoint.")
                    require(port in 1..65535) { "The active route returned an invalid SOCKS port." }

                    val cacheKey = System.currentTimeMillis()
                    val url = URL("https://speed.cloudflare.com/__down?bytes=$SPEED_TEST_BYTES&cacheBust=$cacheKey")
                    val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))
                    val connection = (url.openConnection(proxy) as HttpURLConnection).apply {
                        connectTimeout = SPEED_TEST_CONNECT_TIMEOUT_MS
                        readTimeout = SPEED_TEST_READ_TIMEOUT_MS
                        instanceFollowRedirects = false
                        useCaches = false
                        setRequestProperty("Cache-Control", "no-cache")
                        setRequestProperty("User-Agent", "Connecso-Aether-Client/0.1.3")
                    }
                    try {
                        val response = connection.responseCode
                        check(response in 200..299) {
                            if (response == 429) "The speed-test endpoint is rate-limiting requests (HTTP 429)."
                            else "The speed-test endpoint returned HTTP $response."
                        }
                        val started = android.os.SystemClock.elapsedRealtimeNanos()
                        var total = 0L
                        val buffer = ByteArray(64 * 1024)
                        connection.inputStream.use { input ->
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                            }
                        }
                        val seconds = (android.os.SystemClock.elapsedRealtimeNanos() - started) / 1_000_000_000.0
                        check(total > 0L && seconds > 0.0) { "The speed-test endpoint returned no data." }
                        SpeedTestState(mbps = total * 8.0 / seconds / 1_000_000.0, seconds = seconds)
                    } finally {
                        connection.disconnect()
                    }
                }
            }
            mutableSpeedTest.value = result.getOrElse {
                SpeedTestState(error = it.message ?: "The speed test could not complete.")
            }
        }
    }
    private val mutableEndpointScannerState = MutableStateFlow(EndpointScannerState())
    val endpointScannerState = mutableEndpointScannerState.asStateFlow()
    private var updateJob: Job? = null
    private var endpointJob: Job? = null
    private var endpointDiscovery: EndpointDiscovery? = null
    private val endpointMemory = EndpointDiscoveryMemory(application)
    private var realAddressJob: Job? = null
    private var bridgeJob: Job? = null

    /** Whether a bridge fetch is in flight, for the button that started it. */
    private val mutableBridgesFetching = MutableStateFlow(false)
    val bridgesFetching = mutableBridgesFetching.asStateFlow()

    /**
     * What the last bridge fetch had to say, and whether it went wrong.
     *
     * The two are separate because they read differently. "Tor recommends
     * nothing for your country" is Tor saying this network needs no help, which
     * is true of most of the world; painting that red tells the user something
     * broke when nothing did.
     */
    private val mutableBridgesMessage = MutableStateFlow<BridgeMessage?>(null)
    val bridgesMessage = mutableBridgesMessage.asStateFlow()

    /**
     * The exit countries Psiphon has said it has.
     *
     * Read from what the Psiphon process last wrote, because it is another
     * process. Empty until tunnel-core has run once and said what it has,
     * which is honest: nothing knows what Psiphon has until Psiphon says.
     */
    private val mutablePsiphonRegions = MutableStateFlow(emptyList<String>())
    val psiphonRegions = mutablePsiphonRegions.asStateFlow()

    /**
     * Notices the Psiphon process writing the list, and re-reads it.
     *
     * Until this existed the only trigger was a change of [EngineStage], and
     * tunnel-core reports its countries mid-session -- so the answer landed on
     * disk while the screen was open and the picker went on showing whatever it
     * had read when the stage last moved, often nothing at all.
     *
     * The directory rather than the file: the writer renames a temporary over
     * it, and an observer holding the old file would be watching an inode
     * nothing writes to again.
     */
    @Suppress("DEPRECATION")
    private val regionWatch = object : FileObserver(
        PsiphonConfig.dataDirectory(application).absolutePath,
        MOVED_TO or CLOSE_WRITE,
    ) {
        override fun onEvent(event: Int, path: String?) {
            if (path != null && path != REGIONS_FILE) return
            readPsiphonRegions()
        }
    }.also { runCatching { it.startWatching() } }

    // Seeded with what the build can do, rather than waiting for a refresh
    // that only happens once connected. Whether the library is present is known
    // from the start, and the screen has to say so before the user configures
    // something that can never run.
    private val mutableIdentityMessage = MutableStateFlow<IdentityMessage?>(null)
    val identityMessage = mutableIdentityMessage.asStateFlow()

    /**
     * The address the internet sees, on each side of the tunnel.
     *
     * Two separate lookups rather than one refreshed: the address without the
     * tunnel is only ever read while there is no tunnel. It is re-read each
     * time the app is idle, because a phone changes networks and the answer
     * changes with them, but never while a session is up -- asking then would
     * push the user's real address out past the thing hiding it.
     */
    private val mutableAddresses = MutableStateFlow(AddressPair())
    val addresses = mutableAddresses.asStateFlow()

    val traffic = TrafficMeter.sample

    private val mutableSubscriptionUsage = MutableStateFlow(
        SubscriptionUsageStore.current(application),
    )
    val subscriptionUsage = mutableSubscriptionUsage.asStateFlow()

    /**
     * A newer release, once one has been seen. Null the rest of the time.
     */
    private val mutableUpdate = MutableStateFlow<UpdateChecker.Available?>(null)
    val update = mutableUpdate.asStateFlow()

    private val mutableUpdateCheckState = MutableStateFlow(UpdateCheckUiState.IDLE)
    val updateCheckState = mutableUpdateCheckState.asStateFlow()
    private var updateCheckJob: Job? = null

    private val updates = AppUpdateManager(application)

    /**
     * The release this phone could install, once one has been found.
     *
     * Separate from [update], which only knows a version is out. This one has
     * been checked against what is installed -- same package, newer version,
     * this architecture -- and carries the assets to fetch.
     */
    private val mutableInstallable = MutableStateFlow<AppRelease?>(null)
    val installable = mutableInstallable.asStateFlow()

    private val mutableDownload = MutableStateFlow<UpdateDownload>(UpdateDownload.Idle)
    val updateDownload = mutableDownload.asStateFlow()

    /**
     * Whether an update may be fetched right now, rather than opened in a
     * browser.
     *
     * The download does not go through this app's proxy — the downloader is a
     * system service, outside this process — so only a whole-device tunnel
     * carries it. Anywhere else the user gets the release page, which is what
     * they had before.
     */
    val canInstallInPlace: StateFlow<Boolean> = combine(
        repository.settings,
        EngineStatusStore.status,
        mutableInstallable,
    ) { settings, status, release ->
        release != null && updates.mayDownload(
            coverage = settings.coverage(),
            connected = status.stage == EngineStage.CONNECTED,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    /**
     * Fetches the release and follows it until it has arrived or failed.
     *
     * The download itself is the system downloader's, so it survives this
     * process; what is watched here is only its progress. Verification happens
     * where the file lands, in [AppUpdateManager], not here.
     */
    fun downloadUpdate() {
        val release = mutableInstallable.value ?: return
        if (updateJob?.isActive == true) return
        updateJob = viewModelScope.launch {
            mutableDownload.value = UpdateDownload.Running(0L, release.apk?.size ?: 0L)
            val started = runCatching { updates.download(release) }
            started.exceptionOrNull()?.let { error ->
                mutableDownload.value = UpdateDownload.Failed(
                    error.message ?: say(R.string.the_update_could_not_be_verified),
                )
                return@launch
            }
            while (true) {
                val state = runCatching { updates.progress(release) }
                    .getOrElse {
                        UpdateDownload.Failed(
                            it.message ?: say(R.string.the_update_could_not_be_verified),
                        )
                    }
                mutableDownload.value = state
                if (state !is UpdateDownload.Running) return@launch
                delay(UPDATE_POLL_MS)
            }
        }
    }

    /**
     * Whether this build updates itself at all.
     *
     * False in an F-Droid build, where F-Droid does it. The interface needs the
     * difference: "not right now, because of your coverage" and "never, this
     * build does not do that" are not the same thing to explain.
     */
    val updatesInPlace: Boolean get() = updates.selfUpdates

    fun cancelUpdateDownload() {
        updateJob?.cancel()
        updateJob = null
        viewModelScope.launch {
            updates.cancel()
            mutableDownload.value = UpdateDownload.Idle
        }
    }

    /** Remembers that the user said no, so the same version stops asking. */
    fun skipUpdate() {
        mutableInstallable.value?.version?.let(updates::skip)
        cancelUpdateDownload()
        mutableInstallable.value = null
        dismissUpdate()
    }

    /**
     * Whether the user has switched IPv6 off.
     *
     * The setting names what the tunnel scans, but a screen that shows an IPv6
     * address while the switch says IPv4 only reads as the switch doing
     * nothing, so the lookup follows it too.
     *
     * Read from the repository rather than from [settings]. That flow is a
     * stateIn holding AppSettings() until DataStore answers, and this runs from
     * onResume -- early enough to see the placeholder, whose dualStack is true.
     * The address lookup was therefore deciding by the default instead of by
     * the user, and kept showing the IPv6 address it was meant to discard.
     */
    private suspend fun ipv4Only(): Boolean = !repository.settings.first().dualStack

    /**
     * Whether a second hop is carrying this session's traffic.
     *
     * When it is, the exit belongs to the chain's node rather than to
     * Cloudflare, and nothing reachable from this process can measure it.
     */
    private suspend fun chainCarriesTraffic(): Boolean {
        val current = repository.settings.first()
        // The service keeps the Cloudflare/WARP path active without a second
        // hop, and starts mihomo only when there is at least one usable node.
        // Match that runtime decision rather than an old persisted toggle bit.
        return current.chain.hasNodes && current.mode == EngineMode.TUN
    }

    /** Stops asking about this version. */
    fun dismissUpdate() {
        val available = mutableUpdate.value ?: return
        mutableUpdate.value = null
        viewModelScope.launch { UpdateChecker.dismiss(getApplication(), available.version) }
    }


    init {
        watchConnectionForAddresses()
        sampleTrafficWhileConnected()
        viewModelScope.launch {
            combine(repository.settings, EngineStatusStore.status) { current, status ->
                SubscriptionUsageRequest(
                    source = current.chain.preferredSubscription(),
                    proxyPort = current.proxyPort.takeIf {
                        current.mode == EngineMode.PROXY && status.stage == EngineStage.CONNECTED
                    },
                )
            }.distinctUntilChanged().collectLatest { request ->
                val source = request.source
                if (source == null) {
                    mutableSubscriptionUsage.value = null
                    SubscriptionUsageStore.save(getApplication(), null)
                    return@collectLatest
                }
                while (true) {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            SubscriptionUsageStore.fetch(getApplication(), source, request.proxyPort)
                        }
                    }.getOrNull()
                    if (result != null) {
                        mutableSubscriptionUsage.value = result
                        SubscriptionUsageStore.save(getApplication(), result)
                        com.connecso.aether.service.AetherWidgetProvider.refresh(getApplication())
                    }
                    delay(SUBSCRIPTION_USAGE_REFRESH_MS)
                }
            }
        }
        viewModelScope.launch {
            // Still on every change of stage, as well as on the watch above: a
            // file written while this screen was not running produces no event
            // to catch up on, and the first read has to come from somewhere.
            EngineStatusStore.status
                .map { it.stage }
                .distinctUntilChanged()
                .collect { readPsiphonRegions() }
        }
    }

    private fun readPsiphonRegions() {
        viewModelScope.launch {
            val known = withContext(Dispatchers.IO) {
                PsiphonConfig.availableRegions(getApplication())
            }
            // Only forward. The writer already refuses to record an empty
            // answer; this is the same rule for a read that raced a rename.
            if (known.isNotEmpty()) mutablePsiphonRegions.value = known
        }
    }

    /**
     * Reads the real address now, while nothing is carrying traffic.
     *
     * Called when the app is opened and idle. A user who installs, connects
     * immediately and never opens the app while disconnected simply has no
     * before-figure, which is better than fetching one through the tunnel and
     * labelling the tunnel's own exit as theirs.
     */
    fun captureRealAddressIfIdle() {
        if (EngineStatusStore.status.value.stage != EngineStage.IDLE) return
        // One at a time. onResume and the idle transition both arrive here, and
        // often within the same moment; two fetches would race to write one
        // field and the loser's answer would be the one left on screen.
        if (realAddressJob?.isActive == true) return
        realAddressJob = viewModelScope.launch {
            val ipv4Only = ipv4Only()
            val stored = AddressReporter.realAddress(getApplication(), ipv4Only)
            // Shown first so the row is filled while the network is asked, then
            // replaced by whatever the network answers.
            if (stored != null && mutableAddresses.value.real != stored) {
                mutableAddresses.value = mutableAddresses.value.copy(real = stored)
            }
            // Asked again every time, not only when nothing is stored. The
            // stored answer was true of the network that produced it: move from
            // wifi to mobile data, or let the ISP hand out a new address, and
            // it becomes a confident lie that nothing in the app can clear --
            // the first reading a device ever took would outlive every network
            // it went on to join. Refreshing is unsafe only while a tunnel is
            // carrying traffic, and this returns above when one is.
            val fresh = AddressReporter.captureRealAddress(getApplication(), ipv4Only)
            // Offline, or a blocked trace, leaves the stored answer standing
            // rather than blanking a field the user was reading.
            mutableAddresses.value = mutableAddresses.value.copy(real = fresh ?: stored)
        }
    }

    private fun watchConnectionForAddresses() {
        viewModelScope.launch {
            EngineStatusStore.status
                .map { it.stage }
                .distinctUntilChanged()
                .collect { stage ->
                    when (stage) {
                        EngineStage.CONNECTED -> {
                            mutableAddresses.value = mutableAddresses.value.copy(tunnel = null)
                            // With the exit chain running this process is kept
                            // off its own interface -- deliberately, or the
                            // engine's and mihomo's own sockets would be
                            // captured by the tunnel they are building. A probe
                            // from here therefore leaves by the physical
                            // network and reports the address the tunnel exists
                            // to hide. It said "seen by websites" over the
                            // user's real IP.
                            val carrierPort = EngineStatusStore.status.value.carrierSocksPort
                            val exit = when {
                                // The chain's node is the exit, and nothing
                                // reachable from this process can measure it.
                                chainCarriesTraffic() -> null
                                // A carrier, asked through its own listener.
                                // Measuring it the ordinary way reports this
                                // phone's address under a heading that says the
                                // opposite, because this process is excluded
                                // from the interface on purpose -- which is
                                // exactly what it did before this existed.
                                carrierPort != null -> AddressReporter.carrierAddress(carrierPort)
                                else -> AddressReporter.tunnelAddress(ipv4Only())
                            }
                            mutableAddresses.value = mutableAddresses.value.copy(tunnel = exit)
                            // Only here, and both of them. Asking GitHub from
                            // an unprotected socket would tell the network this
                            // device runs a circumvention tool; inside the
                            // tunnel it is just more session traffic.
                            checkForUpdates()
                        }
                        EngineStage.IDLE -> {
                            mutableAddresses.value = mutableAddresses.value.copy(tunnel = null)
                            captureRealAddressIfIdle()
                        }
                        else -> mutableAddresses.value = mutableAddresses.value.copy(tunnel = null)
                    }
                }
        }
    }

    /** Automatic checks use the protected route; explicit checks also work before connecting. */
    fun checkForUpdates(force: Boolean = false, userRequested: Boolean = false) {
        if (!userRequested && !settings.value.automaticUpdateChecks) return
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            mutableUpdateCheckState.value = UpdateCheckUiState.CHECKING
            try {
                val connected = EngineStatusStore.status.value.stage == EngineStage.CONNECTED
                if (userRequested || force) {
                    when (val result = UpdateChecker.checkNow(
                        getApplication(),
                        BuildConfig.VERSION_NAME,
                        force = force,
                        proxyPort = if (connected) settings.value.proxyPort else null,
                    )) {
                    is UpdateChecker.CheckResult.Update -> {
                        publishAvailableUpdate(result.available)
                        mutableUpdateCheckState.value = UpdateCheckUiState.UPDATE_AVAILABLE
                    }
                    UpdateChecker.CheckResult.UpToDate -> {
                        mutableUpdate.value = null
                        mutableInstallable.value = null
                        mutableUpdateCheckState.value = UpdateCheckUiState.UP_TO_DATE
                    }
                    UpdateChecker.CheckResult.Failed -> mutableUpdateCheckState.value = UpdateCheckUiState.FAILED
                    UpdateChecker.CheckResult.Throttled -> mutableUpdateCheckState.value = UpdateCheckUiState.IDLE
                    }
                } else {
                    val available = UpdateChecker.check(
                        getApplication(), BuildConfig.VERSION_NAME,
                        proxyPort = if (connected) settings.value.proxyPort else null,
                    )
                    if (available != null) {
                        publishAvailableUpdate(available)
                        mutableUpdateCheckState.value = UpdateCheckUiState.UPDATE_AVAILABLE
                    } else {
                        mutableUpdate.value = null
                        mutableInstallable.value = null
                        mutableUpdateCheckState.value = UpdateCheckUiState.IDLE
                    }
                }
            } catch (_: Exception) {
                mutableUpdateCheckState.value = UpdateCheckUiState.FAILED
            }
        }
    }

    private suspend fun publishAvailableUpdate(available: UpdateChecker.Available) {
        val installableRelease = runCatching { updates.check(acceptPrereleases = false) }.getOrNull()
        mutableInstallable.value = installableRelease
        mutableUpdate.value = installableRelease?.let {
            UpdateChecker.Available(it.version, it.url)
        } ?: available
    }

    /**
     * One reading a second, and only while something is running.
     *
     * Sampling a stopped tunnel would burn a wake-up per second to report
     * zero, which is the sort of thing that turns into a battery complaint.
     */
    private fun sampleTrafficWhileConnected() {
        viewModelScope.launch {
            while (true) {
                if (EngineStatusStore.status.value.stage == EngineStage.CONNECTED) {
                    withContext(Dispatchers.IO) { TrafficMeter.sampleNow() }
                }
                delay(TRAFFIC_SAMPLE_MS)
            }
        }
    }

    private val mutableChainState = MutableStateFlow(ChainState(available = chain.isAvailable))
    val chainState = mutableChainState.asStateFlow()
    private var chainJob: Job? = null

    fun save(settings: AppSettings) {
        viewModelScope.launch {
            val requiredSettings = settings.withRequiredDesktopSettings()
            val previous = repository.settings.first()
            repository.save(requiredSettings)
            val lanChanged = requiredSettings.lanSharing != previous.lanSharing ||
                requiredSettings.lanPort != previous.lanPort ||
                requiredSettings.lanUsername != previous.lanUsername ||
                requiredSettings.lanPassword != previous.lanPassword
            if (lanChanged && EngineStatusStore.status.value.stage == EngineStage.CONNECTED) {
                val context = getApplication<Application>()
                AetherVpnService.updateLanSharing(context, requiredSettings.toNativeJson(context))
            }
            val connected = EngineStatusStore.status.value.stage == EngineStage.CONNECTED
            val destinationSourcesChanged = requiredSettings.chain.nodeSourceFingerprint() !=
                previous.chain.nodeSourceFingerprint()
            if (requiredSettings.chain.fingerprint() != previous.chain.fingerprint() && connected) {
                val liveChainWasConfigured = chain.isRunningConfigCurrent(previous.chainForService())
                val share = if (requiredSettings.lanConfigurationUsable()) {
                    com.connecso.aether.core.LanSharingConfig(
                        requiredSettings.lanPort,
                        requiredSettings.lanUsername,
                        requiredSettings.lanPassword,
                    )
                } else null
                val failure = when {
                    destinationSourcesChanged && requiredSettings.chain.hasNodes ->
                        withContext(Dispatchers.IO) {
                            chain.refreshDestinationsPreservingRoute(
                                requiredSettings.chainForService(),
                                requiredSettings.proxyPort,
                                share,
                            )
                        }
                    liveChainWasConfigured -> withContext(Dispatchers.IO) {
                        chain.reconfigure(requiredSettings.chainForService(), share)
                    }
                    requiredSettings.chain.hasNodes -> say(R.string.exit_chain_changes_apply_after_reconnect)
                    else -> null
                }
                if (failure != null) {
                    mutableChainState.value = mutableChainState.value.copy(
                        available = chain.isAvailable,
                        stale = true,
                        error = failure,
                    )
                } else {
                    val reported = withContext(Dispatchers.IO) { chain.nodes() }
                    mutableChainState.value = ChainState(
                        available = chain.isAvailable,
                        nodes = reported.nodes,
                        selected = reported.selected,
                    )
                }
            }
            if (requiredSettings.connectionChoiceChanged(previous) &&
                EngineStatusStore.status.value.stage in setOf(EngineStage.PREPARING, EngineStage.CONNECTING, EngineStage.CONNECTED) &&
                requiredSettings.endpointValidationError() == null &&
                requiredSettings.tlsOptions.validationError(requiredSettings.fragmentTls, requiredSettings.encryptedHello) == null
            ) {
                val context = getApplication<Application>()
                AetherVpnService.start(
                    context, requiredSettings.toNativeJson(context), requiredSettings.chainForService().encode(),
                    requiredSettings.splitTunnel.encode(), requiredSettings.killSwitch, requiredSettings.strictKillSwitch,
                    requiredSettings.carrier, requiredSettings.secondCarrier, requiredSettings.torBridge, requiredSettings.torBridges,
                    requiredSettings.psiphonRegion, requiredSettings.automaticCarrier,
                )
            }
        }
    }

    /**
     * Produces the identity file the user saves before a reinstall.
     *
     * Returns null when there is nothing to export yet, so the caller does not
     * open a file picker for an empty file.
     */
    /**
     * Which framing a scan should sweep first.
     *
     * The same question the connect path asks, answered in the same place. The
     * scanner has no memory of its own -- what connected last is the service's
     * to know -- so it asks with what it has, which is the kind of network the
     * phone is on. Getting only that half right still beats a third rule.
     */
    private fun scanFirstFraming(): TunnelProtocol {
        val cellular = runCatching {
            NetworkKey.isCellular(NetworkIdentity.current(getApplication()).key.orEmpty())
        }.getOrDefault(false)
        return when (AutoPlanner.framingOrder(provenFraming = null, onMobileData = cellular).first()) {
            "h2" -> TunnelProtocol.H2
            else -> TunnelProtocol.H3
        }
    }

    fun exportIdentity(): String? {
        val result = NativeAetherBridge.exportIdentity(identityConfigPath())
        result.exceptionOrNull()?.let { error ->
            mutableIdentityMessage.value = IdentityMessage(
                error.message ?: say(R.string.msg_no_identity_yet),
                isError = true,
            )
            return null
        }
        return result.getOrNull()
    }

    /**
     * Restores an identity, refusing while a tunnel is up.
     *
     * Swapping the identity under a running session would leave the engine
     * carrying traffic for a device it no longer has the keys for, and the
     * failure would arrive much later than the cause.
     */
    fun importIdentity(payload: String) {
        if (EngineStatusStore.status.value.stage != EngineStage.IDLE &&
            EngineStatusStore.status.value.stage != EngineStage.ERROR
        ) {
            mutableIdentityMessage.value =
                IdentityMessage(say(R.string.msg_disconnect_before_import), isError = true)
            return
        }
        val result = NativeAetherBridge.importIdentity(identityConfigPath(), payload)
        mutableIdentityMessage.value = if (result.ok) {
            IdentityMessage(say(R.string.msg_identity_imported))
        } else {
            IdentityMessage(result.error ?: say(R.string.msg_not_an_identity), isError = true)
        }
    }

    /** Reports how saving the backup went, since only the activity can know. */
    fun reportIdentityWrite(error: String?) {
        mutableIdentityMessage.value = if (error == null) {
            IdentityMessage(say(R.string.msg_identity_saved))
        } else {
            IdentityMessage(error, isError = true)
        }
    }

    fun clearIdentityMessage() {
        mutableIdentityMessage.value = null
    }

    /** The base path the engine derives every identity file from. */
    private fun identityConfigPath(): String =
        java.io.File(getApplication<Application>().filesDir, "aether.toml").absolutePath

    /**
     * Reads the node list back from the running chain.
     *
     * There is no list to read when it is not running. The nodes come from a
     * subscription mihomo has fetched and parsed, and fetching it early -- before
     * the tunnel exists -- would send the request over the local network in the
     * clear, which is the one thing dialling through the tunnel exists to avoid.
     */
    fun refreshChainNodes(settings: AppSettings) {
        if (chainJob?.isCompleted == false) return
        chainJob = viewModelScope.launch {
            mutableChainState.value = mutableChainState.value.copy(busy = true, error = null)
            // Editing a subscription does not reconfigure a chain that is
            // already running, so the engine would answer with the previous
            // one's nodes. Reporting them as the new subscription's is what
            // reads as "deleting it did nothing".
            if (!chain.isRunningConfigCurrent(settings.chainForService())) {
                mutableChainState.value = ChainState(available = chain.isAvailable, stale = true)
                return@launch
            }
            val reported = withContext(Dispatchers.IO) { chain.nodes() }
            // Preserve the most recent screen RTTs across close/reopen. The
            // engine history has different semantics and is never substituted.
            val previousDelays = mutableChainState.value.nodes.associate {
                it.name to (it.delay to it.delayUpdatedAt)
            }
            val freshNodes = reported.nodes.map { node ->
                val old = previousDelays[node.name]
                node.copy(delay = old?.first, delayUpdatedAt = old?.second)
            }
            mutableChainState.value = ChainState(
                available = chain.isAvailable,
                nodes = freshNodes,
                selected = reported.selected,
            )
        }
    }

    /** Loads the live node list and pings only the favorite countries. */
    fun pingFavoriteChainNodes(settings: AppSettings) {
        if (chainJob?.isCompleted == false) return
        chainJob = viewModelScope.launch {
            if (!chain.isRunningConfigCurrent(settings.chainForService())) return@launch
            val reported = withContext(Dispatchers.IO) { chain.nodes() }
            val previous = mutableChainState.value.nodes.associate { it.name to (it.delay to it.delayUpdatedAt) }
            val nodes = reported.nodes.map { node ->
                previous[node.name]?.let { node.copy(delay = it.first, delayUpdatedAt = it.second) } ?: node
            }
            mutableChainState.value = ChainState(
                available = chain.isAvailable,
                nodes = nodes,
                selected = reported.selected,
            )
            val favorites = settings.chain.favoriteCountries.toSet()
            val names = nodes.filter { it.supported && destinationCountryCode(it.name) in favorites }.map { it.name }
            runDelayTests(names)
        }
    }

    /** Force-refresh each remote subscription before re-reading the live nodes. */
    fun forceRefreshChainNodes(
        settings: AppSettings,
        sourceUrl: String? = null,
        pingAfterRefresh: Boolean = true,
    ) {
        if (chainJob?.isCompleted == false) return
        chainJob = viewModelScope.launch {
            mutableChainState.value = mutableChainState.value.copy(busy = true, error = null)
            if (!chain.isRunningConfigCurrent(settings.chainForService())) {
                mutableChainState.value = ChainState(
                    available = chain.isAvailable,
                    stale = true,
                    error = say(R.string.exit_chain_changes_apply_after_reconnect),
                )
                return@launch
            }
            val failure = withContext(Dispatchers.IO) {
                if (sourceUrl == null) chain.refreshProviders(settings.chainForService())
                else chain.refreshProvider(sourceUrl)
            }
            val reported = withContext(Dispatchers.IO) { chain.nodes() }
            val freshNodes = reported.nodes.map { it.copy(delay = null, delayUpdatedAt = null) }
            mutableChainState.value = ChainState(
                available = chain.isAvailable,
                nodes = freshNodes,
                selected = reported.selected,
                error = failure,
            )
            if (pingAfterRefresh) {
                runDelayTests(freshNodes.filter { it.supported }.map { it.name })
            }
        }
    }

    /** Immediately reload the subscription quota shown on the home card and widget. */
    fun refreshSubscriptionUsage(settings: AppSettings) {
        viewModelScope.launch {
            val source = settings.chain.preferredSubscription()
            if (source == null) {
                mutableSubscriptionUsage.value = null
                SubscriptionUsageStore.save(getApplication(), null)
                com.connecso.aether.service.AetherWidgetProvider.refresh(getApplication())
                return@launch
            }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    SubscriptionUsageStore.fetch(getApplication(), source, proxyPort = null)
                }
            }.getOrNull() ?: return@launch
            mutableSubscriptionUsage.value = result
            SubscriptionUsageStore.save(getApplication(), result)
            com.connecso.aether.service.AetherWidgetProvider.refresh(getApplication())
        }
    }

    /**
     * Stops a delay run and keeps whatever it measured.
     *
     * Needed once a subscription can carry a thousand nodes: the run is minutes
     * long, and without this the only way out is to leave the screen and hope.
     */
    fun cancelChainTests() {
        chainJob?.cancel()
        chainJob = null
        mutableChainState.value = mutableChainState.value.copy(busy = false, testProgress = null, testingNodes = emptySet())
        viewModelScope.launch {
            val reported = withContext(Dispatchers.IO) { chain.nodes() }
            mutableChainState.value = mutableChainState.value.copy(
                nodes = reported.nodes,
                selected = reported.selected,
            )
        }
    }

    /** Switches the live chain, and remembers the choice for the next connect. */
    fun selectChainNode(settings: AppSettings, node: String) {
        // A ping run must not freeze destination selection. Stop the in-flight
        // run and let the requested route switch take priority.
        if (mutableChainState.value.testProgress != null) {
            chainJob?.cancel()
            chainJob = null
            mutableChainState.value = mutableChainState.value.copy(
                busy = false, testProgress = null, testingNodes = emptySet(),
            )
        } else if (chainJob?.isCompleted == false) return
        // Moved before anything blocking. Saving, telling mihomo and reading the
        // list back are three round trips, and until they finished the row the
        // user had just tapped looked unchanged -- which reads as a tap that
        // did not register, so people tap again.
        mutableChainState.value = mutableChainState.value.copy(selected = node)
        chainJob = viewModelScope.launch {
            // Saved first. If the engine refuses the switch the preference is
            // still what the user asked for, and the next connect honours it --
            // better than a screen that silently reverts.
            repository.save(settings.copy(chain = settings.chain.copy(node = node, recentNode = node)))
            if (EngineStatusStore.status.value.stage != EngineStage.CONNECTED) {
                mutableChainState.value = mutableChainState.value.copy(
                    selected = node,
                    error = null,
                )
                return@launch
            }
            val failure = withContext(Dispatchers.IO) { chain.select(node) }
            val reported = withContext(Dispatchers.IO) { chain.nodes() }
            mutableChainState.value = ChainState(
                available = chain.isAvailable,
                // A route switch is not a new ping. Drop engine history here
                // so the screen cannot present an old result as a fresh sample.
                nodes = keepCachedNodePings(reported.nodes),
                selected = reported.selected,
                error = failure,
            )
            AetherVpnService.refreshNotificationRoute(
                getApplication<Application>(),
                reported.selected ?: node,
            )
        }
    }

    /** Resolves and persists a country shortcut before a new VPN session starts. */
    suspend fun prepareShortcutDestination(countryCode: String): AppSettings {
        val latestSettings = repository.settings.first()
        val live = withContext(Dispatchers.IO) { chain.nodes() }
        val best = live.nodes
            .filter {
                it.supported && destinationCountryCode(it.name) == countryCode &&
                    !it.name.equals("DIRECT", true) && !it.name.equals("WARP", true)
            }
            .minWithOrNull(
                compareBy<ChainNode> { it.delay ?: Int.MAX_VALUE }
                    .thenBy { it.name.lowercase(java.util.Locale.ROOT) },
            )
        val selected = best?.name ?: "COUNTRY:$countryCode"
        val updated = latestSettings.copy(
            chain = latestSettings.chain.copy(node = selected, recentNode = best?.name ?: latestSettings.chain.recentNode),
        )
        repository.saveDestinationNode(selected, updated.chain.recentNode ?: selected)
        return updated
    }

    /** Resolves a launcher country shortcut against Mihomo's live node list. */
    fun selectBestChainNodeForCountry(countryCode: String) {
        if (mutableChainState.value.testProgress != null) {
            chainJob?.cancel()
            chainJob = null
            mutableChainState.value = mutableChainState.value.copy(
                busy = false, testProgress = null, testingNodes = emptySet(),
            )
        } else if (chainJob?.isCompleted == false) return
        chainJob = viewModelScope.launch {
            repository.saveDestinationNode("COUNTRY:$countryCode")
            val live = withContext(Dispatchers.IO) { chain.nodes() }
            val best = live.nodes
                .filter {
                    it.supported && destinationCountryCode(it.name) == countryCode &&
                        !it.name.equals("DIRECT", true) && !it.name.equals("WARP", true)
                }
                .minWithOrNull(
                    compareBy<ChainNode> { it.delay ?: Int.MAX_VALUE }
                        .thenBy { it.name.lowercase(java.util.Locale.ROOT) },
                )
            if (best == null) {
                mutableChainState.value = mutableChainState.value.copy(
                    available = chain.isAvailable,
                    nodes = keepCachedNodePings(live.nodes),
                    selected = live.selected,
                    error = "No available server for $countryCode",
                )
                return@launch
            }
            // Persist first so the same destination is used after a later restart.
            repository.saveDestinationNode(best.name, best.name)
            mutableChainState.value = mutableChainState.value.copy(
                available = chain.isAvailable,
                nodes = keepCachedNodePings(live.nodes),
                selected = best.name,
                error = null,
            )
            val failure = withContext(Dispatchers.IO) { chain.select(best.name) }
            val confirmed = withContext(Dispatchers.IO) { chain.nodes() }
            mutableChainState.value = ChainState(
                available = chain.isAvailable,
                nodes = keepCachedNodePings(confirmed.nodes),
                selected = confirmed.selected,
                error = failure,
            )
            AetherVpnService.refreshNotificationRoute(
                getApplication<Application>(),
                confirmed.selected ?: best.name,
            )
        }
    }

    /**
     * Measures every node.
     *
     * The results come back through mihomo's event stream and land in the log, so
     * this waits before re-reading rather than expecting an answer here.
     */
    /**
     * Measures only the nodes the user ticked.
     *
     * Worth having separately on a large subscription: testing fifty takes the
     * best part of half a minute, and somebody comparing three of them should
     * not have to wait for the other forty-seven.
     */
    fun testChainNodes(only: List<String>) {
        if (chainJob?.isCompleted == false) return
        val supported = mutableChainState.value.nodes.filter { it.supported }.map { it.name }
        val names = only.filter { it in supported }
        if (names.isEmpty()) return
        runDelayTests(names)
    }

    fun testChainNodes() {
        if (chainJob?.isCompleted == false) return
        // Unsupported nodes are skipped rather than measured. A REALITY node
        // fails the handshake, so its delay test times out and reports the node
        // as slow when the engine simply cannot speak to it.
        val names = mutableChainState.value.nodes.filter { it.supported }.map { it.name }
        if (names.isEmpty()) return
        runDelayTests(names)
    }

    /** Select the fastest node from the RTT values already shown in the list. */
    fun autoSelectChainNode(settings: AppSettings, favoriteOnly: Boolean = false) {
        if (chainJob?.isCompleted == false) return
        val nodes = mutableChainState.value.nodes.filter { it.supported && !it.name.equals("DIRECT", true) && !it.name.equals("WARP", true) }
        val favorites = settings.chain.favoriteCountries.toSet()
        val candidates = if (favoriteOnly) nodes.filter { destinationCountryCode(it.name) in favorites } else nodes
        val priorityCountries = listOf(setOf("NL", "DE", "GB", "TR"), setOf("FR", "US"), setOf("CA", "IT"))
        fun tier(node: ChainNode): Int {
            val code = destinationCountryCode(node.name)
            if (code != null && code in favorites) return 0
            val rank = priorityCountries.indexOfFirst { code != null && code in it }
            return if (rank >= 0) rank + if (favorites.isNotEmpty()) 1 else 0 else 4 + if (favorites.isNotEmpty()) 1 else 0
        }
        val fastest = candidates.minWithOrNull(
            compareBy<ChainNode> { tier(it) }
                .thenBy { it.delay ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase(java.util.Locale.ROOT) },
        )
        fastest?.let { selectChainNode(settings, it.name) }
    }

    /**
     * Measures fresh destination TCP RTTs over Aether and renders each result
     * as each probe completes. A bounded worker group keeps the tunnel busy
     * without making a large subscription compete with itself without limit.
     */
    private fun runDelayTests(names: List<String>, afterTests: (() -> Unit)? = null) {
        chainJob = viewModelScope.launch {
            var done = 0
            val total = names.size
            val pendingUi = mutableChainState.value.nodes.map { node ->
                if (node.name in names) node.copy(delay = null, delayUpdatedAt = null) else node
            }
            mutableChainState.value = mutableChainState.value.copy(
                busy = true,
                error = null,
                nodes = pendingUi,
                testProgress = 0 to total,
                testingNodes = emptySet(),
            )
            val workers = Runtime.getRuntime().availableProcessors().coerceIn(2, 5)
            for (batch in names.distinct().chunked(workers)) {
                mutableChainState.value = mutableChainState.value.copy(testingNodes = batch.toSet())
                coroutineScope {
                    val results = Channel<Pair<String, Int?>>(batch.size)
                    val jobs = batch.map { name ->
                        launch(Dispatchers.IO) {
                            val rtt = runCatching { chain.probeNodeEndpoint(name) }.getOrNull()
                            results.send(name to rtt)
                        }
                    }
                    repeat(batch.size) {
                        val (name, rtt) = results.receive()
                        done++
                        val now = System.currentTimeMillis().toString()
                        mutableChainState.value = mutableChainState.value.copy(
                            nodes = mutableChainState.value.nodes.map { node ->
                                if (node.name == name) node.copy(delay = rtt, delayUpdatedAt = now) else node
                            },
                            testProgress = done to total,
                            testingNodes = mutableChainState.value.testingNodes - name,
                        )
                    }
                    jobs.joinAll()
                    results.close()
                }
            }
            mutableChainState.value = mutableChainState.value.copy(
                busy = false,
                testProgress = null,
                testingNodes = emptySet(),
            )
            if (afterTests != null) {
                chainJob = null
                afterTests()
            }
        }
    }

    /** Retain only RTT samples measured by this screen when Mihomo refreshes its node list. */
    private fun keepCachedNodePings(nodes: List<ChainNode>): List<ChainNode> {
        val previous = mutableChainState.value.nodes.associateBy { it.name }
        return nodes.map { node ->
            val cached = previous[node.name]
            if (cached == null) node.copy(delay = null, delayUpdatedAt = null)
            else node.copy(delay = cached.delay, delayUpdatedAt = cached.delayUpdatedAt)
        }
    }

    /**
     * Forgets the endpoint entirely and looks for a new one.
     *
     * Three separate things remember an endpoint, and clearing one of them is
     * what makes this look like it did nothing: the pinned address in settings,
     * the results still listed on screen, and the transport the service saw
     * work last. A pin survives the network it was found on -- an address that
     * answered on home wifi is just an address that times out on mobile data --
     * and with fallback off there is nothing to move on to, so the user reads a
     * dead pin as the app being broken.
     *
     * The scan starts here rather than being left to the next connect so that
     * the reset has something to show for itself.
     */
    fun resetEndpoint(settings: AppSettings) {
        val cleared = settings.withoutPinnedEndpoint()
        endpointMemory.forget(NetworkIdentity.current(getApplication()).key, settings)
        save(cleared)
        AetherVpnService.forgetLastGoodTransport(getApplication())
        mutableEndpointScannerState.value = EndpointScannerState()
        scanEndpoints(cleared)
    }

    /**
     * Asks Tor which bridges to use here, and saves them.
     *
     * Through the running carrier when there is one. That is the part Tor
     * Browser cannot do and this app can: `bridges.torproject.org` is blocked
     * in most of the places its answer is wanted, and this app already has two
     * other ways out of exactly those places. Asked directly only when nothing
     * is up, which is the case where direct is likely to work anyway.
     *
     * The country is the network's, not the exit's. Asked through a tunnel, the
     * service would otherwise be told about Singapore and answer about
     * Singapore, which is useless to somebody in Iran.
     */
    /**
     * The country the fetch will ask about unless told otherwise.
     *
     * Shown so it can be corrected. It comes from the network operator, which
     * is right for somebody at home and wrong for somebody testing for a place
     * they are not -- and Tor answers per country, so asking as the wrong one
     * gets a correct answer to the wrong question.
     */
    fun detectedCountry(): String = MoatClient.country(getApplication())

    fun fetchBridges(settings: AppSettings, country: String = "") {
        if (bridgeJob?.isActive == true) return
        mutableBridgesMessage.value = null
        mutableBridgesFetching.value = true
        bridgeJob = viewModelScope.launch {
            val context = getApplication<Application>()
            val through = EngineStatusStore.status.value
                .takeIf { it.stage == EngineStage.CONNECTED }
                ?.carrierSocksPort
            val asked = country.trim().lowercase().takeIf { it.length == 2 }
                ?: MoatClient.country(context)
            val result = MoatClient.recommendations(asked, through)
            mutableBridgesFetching.value = false

            val recommendations = result.getOrElse { error ->
                EngineLog.record(LogLevel.WARN, "bridges", error.message ?: "fetch failed")
                mutableBridgesMessage.value =
                    BridgeMessage(say(R.string.tor_bridges_failed), isError = true)
                return@launch
            }
            // The first one Tor lists, because it lists them in the order it
            // recommends trying them for that country -- and the app can only
            // run one transport at a time.
            // Two different answers that a single failure message would blur.
            // An empty list is Tor saying this network needs no help -- which is
            // true of most of the world and is not a fault to report as one.
            val best = recommendations.firstOrNull { it.lines.isNotEmpty() }
            if (best == null) {
                mutableBridgesMessage.value = BridgeMessage(
                    say(R.string.tor_bridges_none_recommended, asked.uppercase()),
                    isError = false,
                )
                return@launch
            }
            EngineLog.record(
                LogLevel.INFO,
                "bridges",
                "tor recommends ${best.transport} for $asked: ${best.lines.size} bridges",
            )
            save(
                settings.copy(
                    torBridge = TorBridge.CUSTOM,
                    torBridges = best.lines.joinToString("\n"),
                ),
            )
        }
    }

    fun clearBridgesMessage() {
        mutableBridgesMessage.value = null
    }

    fun scanEndpoints(settings: AppSettings) {
        if (!canRunEndpointOperation()) return
        val network = NetworkIdentity.current(getApplication())
        if (!network.online) {
            mutableEndpointScannerState.value = EndpointScannerState(error = say(R.string.scan_offline))
            return
        }
        val sameNetwork = {
            val current = NetworkIdentity.current(getApplication())
            current.online && current.key == network.key && current.handle == network.handle
        }
        val discovery = EndpointDiscovery(
            backend = NativeEndpointDiscovery(getApplication(), sameNetwork),
            networkUnchanged = sameNetwork,
        )
        endpointDiscovery = discovery
        endpointJob = viewModelScope.launch {
            mutableEndpointScannerState.value = EndpointScannerState(
                operation = EndpointOperation.SCANNING,
                message = say(R.string.scan_preparing),
            )
            val hints = withContext(Dispatchers.IO) { endpointMemory.read(network.key, settings) }
            try {
                val finished = discovery.discover(settings, scanFirstFraming(), hints) { update ->
                    val cancelling = mutableEndpointScannerState.value.operation == EndpointOperation.CANCELLING
                    val terminal = update.stage in setOf(
                        DiscoveryStage.COMPLETE, DiscoveryStage.CANCELLED, DiscoveryStage.NETWORK_CHANGED,
                    )
                    val results = if (update.stage == DiscoveryStage.NETWORK_CHANGED) emptyList() else update.results
                    mutableEndpointScannerState.value = EndpointScannerState(
                        operation = if (terminal) null else if (cancelling) EndpointOperation.CANCELLING else EndpointOperation.SCANNING,
                        results = results,
                        message = when {
                            cancelling && !terminal -> say(R.string.msg_cancelling_scan)
                            update.stage == DiscoveryStage.REMEMBERED -> say(R.string.scan_rechecking)
                            update.stage == DiscoveryStage.CONFIRMING -> say(R.string.scan_confirming)
                            update.stage == DiscoveryStage.CANCELLED -> say(R.string.msg_scan_cancelled)
                            update.stage == DiscoveryStage.NETWORK_CHANGED -> say(R.string.scan_network_changed)
                            update.stage == DiscoveryStage.COMPLETE -> say(R.string.scan_finished, results.size, results.count { it.successfulChecks > 0 })
                            else -> say(R.string.scan_searching, update.pass, say(update.profile?.transport?.label ?: R.string.protocol_automatic))
                        },
                        error = if (update.stage == DiscoveryStage.COMPLETE && results.isEmpty()) say(R.string.scan_no_route) else null,
                        discovery = update,
                    )
                }
                if (finished.stage == DiscoveryStage.COMPLETE) {
                    withContext(Dispatchers.IO) { endpointMemory.write(network.key, settings, finished.results) }
                }
            } finally {
                endpointDiscovery = null
                val state = mutableEndpointScannerState.value
                if (state.operation != null) mutableEndpointScannerState.value = state.copy(operation = null)
            }
        }
    }

    fun testEndpoint(settings: AppSettings) {
        val validationError = settings.copy(endpointMode = EndpointMode.CUSTOM_ONLY)
            .endpointValidationError()
        if (validationError != null) {
            mutableEndpointScannerState.value = EndpointScannerState(
                results = mutableEndpointScannerState.value.results,
                error = say(validationError),
            )
            return
        }
        if (!canRunEndpointOperation()) return
        endpointJob = viewModelScope.launch {
            mutableEndpointScannerState.value = EndpointScannerState(
                operation = EndpointOperation.TESTING,
                results = mutableEndpointScannerState.value.results,
                message = say(R.string.msg_testing_endpoint),
            )
            val config = settings.copy(endpointMode = EndpointMode.CUSTOM_ONLY)
                .toNativeJson(getApplication())
            val result = withContext(Dispatchers.IO) { NativeAetherBridge.testEndpoint(config) }
            result.fold(
                onSuccess = { endpoint ->
                    mutableEndpointScannerState.value = EndpointScannerState(
                        results = mutableEndpointScannerState.value.results,
                        message = "${endpoint.peer} validated in ${endpoint.rttMillis} ms",
                    )
                },
                onFailure = { error ->
                    mutableEndpointScannerState.value = EndpointScannerState(
                        results = mutableEndpointScannerState.value.results,
                        error = error.message ?: say(R.string.msg_endpoint_test_failed),
                    )
                },
            )
        }
    }

    fun cancelEndpointScan() {
        if (mutableEndpointScannerState.value.operation != EndpointOperation.SCANNING) return
        endpointDiscovery?.cancel()
        NativeAetherBridge.cancelScan()
        mutableEndpointScannerState.value = mutableEndpointScannerState.value.copy(
            operation = EndpointOperation.CANCELLING,
            message = say(R.string.msg_cancelling_scan),
        )
    }

    private fun canRunEndpointOperation(): Boolean {
        if (endpointJob?.isCompleted == false) return false
        if (EngineStatusStore.status.value.stage !in setOf(EngineStage.IDLE, EngineStage.ERROR)) {
            mutableEndpointScannerState.value = EndpointScannerState(
                results = mutableEndpointScannerState.value.results,
                error = say(R.string.msg_disconnect_before_scan),
            )
            return false
        }
        return true
    }

    override fun onCleared() {
        runCatching { regionWatch.stopWatching() }
        endpointDiscovery?.cancel()
        NativeAetherBridge.cancelScan()
        endpointJob?.cancel()
        chainJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val SPEED_TEST_BYTES = 10_000_000
        const val SPEED_TEST_CONNECT_TIMEOUT_MS = 20_000
        const val SPEED_TEST_READ_TIMEOUT_MS = 45_000
        /** How often the system downloader is asked where it has got to. */
        const val UPDATE_POLL_MS = 700L

        /** What the Psiphon process names the file this watches for. */
        const val REGIONS_FILE = "regions.txt"

        /** One second: fast enough to read as live, slow enough to be free. */
        const val TRAFFIC_SAMPLE_MS = 1_000L
        const val SUBSCRIPTION_USAGE_REFRESH_MS = 15 * 60_000L
    }
}
