package com.connecso.aether

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.PowerManager
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.connecso.aether.core.AppLocale
import com.connecso.aether.data.AppSettings
import com.connecso.aether.data.EngineMode
import com.connecso.aether.service.AetherVpnService
import com.connecso.aether.service.EngineStage
import com.connecso.aether.service.EngineStatus
import com.connecso.aether.service.EngineLog
import com.connecso.aether.service.EngineStatusStore
import com.connecso.aether.ui.ConnecsoApp
import com.connecso.aether.ui.TvUiPolicy
import com.connecso.aether.ui.theme.ConnecsoTheme
import com.connecso.aether.service.AetherWidgetProvider
import androidx.core.content.FileProvider
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CONNECT_FROM_QUICK_SETTINGS =
            "com.connecso.aether.preview.CONNECT_FROM_QUICK_SETTINGS"
    }

    private val viewModel by viewModels<MainViewModel>()

    /**
     * The language this activity was built in.
     *
     * Resources are resolved once, when the activity is created, so changing
     * the setting cannot repaint what is already on screen. Remembering what
     * was used lets [onResume] notice the difference and rebuild.
     */
    private var builtInLanguage: String = ""
    private var pendingSettings: AppSettings? = null
    private var batteryExempt by mutableStateOf(true)
    private var notificationPermissionRequestInFlight = false
    private var quickSettingsConnectLaunch = false
    private var updateCheckBeforeConnect = false

    /**
     * True between opening the exemption dialog and coming back from it.
     *
     * The dialog reports nothing, so returning while still not exempt is the
     * only evidence that this phone did not act on the request. Without it,
     * a user who simply declined would be told their phone is at fault.
     */
    private var batteryRequestOpen = false

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        notificationPermissionRequestInFlight = false
        continueConnectionRequest()
    }

    /** Held between asking for a destination and having one to write to. */
    private var pendingIdentityExport: String? = null

    private val identityExportTarget = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/toml"),
    ) { uri ->
        val payload = pendingIdentityExport
        pendingIdentityExport = null
        if (uri == null || payload == null) return@registerForActivityResult
        writeIdentityBackup(uri, payload)
    }

    private val identityImportSource = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        readIdentityBackup(uri)
    }

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val settings = pendingSettings
        pendingSettings = null
        if (result.resultCode == Activity.RESULT_OK && settings != null) {
            startService(settings)
        } else {
            EngineStatusStore.update(
                EngineStatus(EngineStage.ERROR, EngineMode.TUN, message = getString(R.string.err_permission_denied)),
            )
        }
    }

    /**
     * Applies the chosen language before any resource is read.
     *
     * This runs before onCreate and cannot suspend, which is why the choice is
     * mirrored into SharedPreferences rather than read from DataStore here.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onResume() {
        super.onResume()
        // Every string on screen was resolved when this activity was created,
        // so a language chosen since then has changed nothing the user can see.
        // Recreating is what makes the setting take effect, and doing it here
        // covers the case the settings screen cannot: a change made in another
        // process, or one saved as the app was being backgrounded.
        val chosen = AppLocale.current(this)
        if (chosen != builtInLanguage) {
            builtInLanguage = chosen
            recreate()
            return
        }
        batteryExempt = isIgnoringBatteryOptimizations()
        // A release may have appeared while the activity was in the
        // background. Recheck on return, but only over an already active
        // protected route and only when automatic checks are enabled.
        viewModel.checkForUpdates(force = true)
        // Only acts while nothing is connected, which is the whole point: the
        // address without the tunnel can only be read when there is no tunnel.
        viewModel.captureRealAddressIfIdle()
        if (batteryRequestOpen) {
            batteryRequestOpen = false
            // Exempt now means the standard path worked here, which is worth
            // recording too: a phone that once honoured the request should not
            // be accused later if the user revokes the exemption by hand.
            val settings = viewModel.settings.value
            val ignored = !batteryExempt
            if (settings.batteryRequestIgnored != ignored) {
                viewModel.save(settings.copy(batteryRequestIgnored = ignored))
            }
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean =
        getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(packageName) ?: true

    /**
     * Opens the system dialog. The result is not returned to the caller, so the
     * state is re-read in onResume rather than assumed.
     */
    private fun requestBatteryExemption() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:$packageName"))
        batteryRequestOpen = true
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                .onFailure {
                    batteryRequestOpen = false
                    explainUnavailable(getString(R.string.err_no_battery_settings))
                }
        }
    }

    /**
     * Hands the downloaded APK to the system installer.
     *
     * The installer is what actually decides: it refuses anything signed by a
     * different key than what is installed. The checks made before this point
     * exist so the user is told why, in this app, instead of meeting a bare
     * "app not installed" from the system after a forty-megabyte download.
     *
     * Android 8 and later also require the user to have allowed this app to
     * install packages. There is no way to ask inline, so a refusal sends them
     * to the screen that grants it rather than failing silently.
     */
    private fun installUpdate(apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            openExternal(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                ),
                getString(R.string.err_no_installer),
            )
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.updates", apk)
        openExternal(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            getString(R.string.err_no_installer),
        )
    }

    /**
     * Hands the release page to a browser.
     *
     * Still here, and still the only route where the app may not download its
     * own replacement: outside a whole-device tunnel the request would leave
     * uncovered, and in an F-Droid build there is nothing for this app to
     * install. It is also the way out when a check here refuses an update the
     * user can see published.
     */
    /**
     * Asks the launcher to place the widget, where it can be asked.
     *
     * Not every launcher supports pinning, and the ones that do may refuse. The
     * fallback is not a failure: the widget is in the launcher's own picker
     * either way, so the message says where to find it rather than that
     * something went wrong.
     */
    private fun offerHomeScreenWidget() {
        val manager = getSystemService(android.appwidget.AppWidgetManager::class.java)
        val pinned = manager != null &&
            manager.isRequestPinAppWidgetSupported &&
            runCatching {
                manager.requestPinAppWidget(
                    android.content.ComponentName(this, AetherWidgetProvider::class.java),
                    null,
                    null,
                )
            }.getOrDefault(false)
        if (!pinned) explainUnavailable(getString(R.string.err_no_widget_pin))
    }

    private fun openReleasePage(url: String) {
        openExternal(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            getString(R.string.err_no_browser),
        )
    }

    /**
     * Offers to put the tile in the shade, on the versions that can ask.
     *
     * Android 13 and later let an app request it; before that the only route is
     * the user finding it in the shade's own edit screen, which nobody does
     * without being told the tile exists.
     */
    private fun offerQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = getSystemService(android.app.StatusBarManager::class.java)
        if (manager == null) {
            explainUnavailable(getString(R.string.err_no_tile_setup))
            return
        }
        runCatching {
            manager.requestAddTileService(
                android.content.ComponentName(
                    this,
                    com.connecso.aether.service.AetherTileService::class.java,
                ),
                getString(R.string.app_name),
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.connecso_notification_mark),
                mainExecutor,
                { result ->
                    if (
                        result != android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED &&
                        result != android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                    ) {
                        explainUnavailable(getString(R.string.err_no_tile_add))
                    }
                },
            )
        }.onFailure { explainUnavailable(getString(R.string.err_no_tile_setup)) }
    }

    /**
     * This app's own page in system settings, where every manufacturer puts
     * its battery policy somewhere.
     *
     * Deliberately not an OEM-specific screen. The activities those live
     * behind are internal, unstable across versions, and reached by class
     * name; one that has been renamed throws, and one that has been removed
     * opens nothing. This intent is part of the platform and always resolves.
     */
    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:$packageName"))
        openExternal(intent, getString(R.string.err_no_app_settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        builtInLanguage = AppLocale.current(this)
        super.onCreate(savedInstanceState)
        if (TvUiPolicy.isTelevision(resources.configuration.uiMode)) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        enableEdgeToEdge()
        batteryExempt = isIgnoringBatteryOptimizations()
        setContent {
            val settings = viewModel.settings.collectAsStateWithLifecycle().value
            // Watched here rather than only in onResume, which is not called
            // again while the screen the user is tapping on is already resumed:
            // the choice was saved and nothing happened until something else --
            // the VPN consent dialog, say -- paused and resumed the activity.
            val settingsLoaded = viewModel.settingsLoaded.collectAsStateWithLifecycle().value
            LaunchedEffect(settingsLoaded, settings.language) {
                // Only once the real settings have arrived. The placeholder
                // DataStore emits first says the language is System, which an
                // activity built for Persian would read as a change, rebuild
                // for, and be told again by the next placeholder -- an app that
                // never finished opening.
                if (settingsLoaded && settings.language.tag != builtInLanguage) {
                    builtInLanguage = settings.language.tag
                    recreate()
                }
            }
            LaunchedEffect(settingsLoaded, settings.chain.favoriteCountries, settings.language) {
                if (settingsLoaded) updateDestinationShortcuts(settings.chain.favoriteCountries)
            }
            ConnecsoTheme(themeMode = settings.themeMode) {
                ConnecsoApp(
                    settings = settings,
                    engineStatus = viewModel.engineStatus.collectAsStateWithLifecycle().value,
                    hotPingMs = viewModel.hotPingMs.collectAsStateWithLifecycle().value,
                    onRefreshHotPing = viewModel::refreshHotPing,
                    endpointScannerState = viewModel.endpointScannerState.collectAsStateWithLifecycle().value,
                    chainState = viewModel.chainState.collectAsStateWithLifecycle().value,
                    nativeVersion = com.connecso.aether.core.NativeAetherBridge.versionOrNull(),
                    logEntries = EngineLog.entries.collectAsStateWithLifecycle().value,
                    onSettingsChange = viewModel::save,
                    onConnect = ::requestConnection,
                    onStop = { AetherVpnService.stop(this) },
                    onScanEndpoints = viewModel::scanEndpoints,
                    onTestEndpoint = viewModel::testEndpoint,
                    onResetEndpoint = viewModel::resetEndpoint,
                    onFetchBridges = { country -> viewModel.fetchBridges(settings, country) },
                    bridgesFetching = viewModel.bridgesFetching.collectAsStateWithLifecycle().value,
                    bridgesMessage = viewModel.bridgesMessage.collectAsStateWithLifecycle().value,
                    psiphonRegions = viewModel.psiphonRegions.collectAsStateWithLifecycle().value,
                    detectedCountry = remember { viewModel.detectedCountry() },
                    onCancelEndpointScan = viewModel::cancelEndpointScan,
                    onRefreshChainNodes = { viewModel.forceRefreshChainNodes(settings, pingAfterRefresh = false) },
                    onRefreshChainSource = { sourceUrl -> viewModel.forceRefreshChainNodes(settings, sourceUrl) },
                    onRefreshSubscriptionUsage = { viewModel.refreshSubscriptionUsage(settings) },
                    onLoadChainNodes = { viewModel.refreshChainNodes(settings) },
                    onPingFavoriteChainNodes = { viewModel.pingFavoriteChainNodes(settings) },
                    onSelectChainNode = { node -> viewModel.selectChainNode(settings, node) },
                    onTestChainNodes = { viewModel.testChainNodes() },
                    onTestChainNodesSelected = { viewModel.testChainNodes(it) },
                    onAutoSelectChainNode = { favoriteOnly -> viewModel.autoSelectChainNode(settings, favoriteOnly) },
                    onCancelChainTests = viewModel::cancelChainTests,
                    speedTest = viewModel.speedTest.collectAsStateWithLifecycle().value,
                    onSpeedTest = viewModel::runSpeedTest,
                    identityMessage = viewModel.identityMessage.collectAsStateWithLifecycle().value,
                    onExportIdentity = ::exportIdentity,
                    onImportIdentity = {
                        // Any type: pickers vary in whether they know .toml, and
                        // a file the user cannot select is worse than one the
                        // engine rejects with a reason.
                        val type = arrayOf("*/*")
                        val intent = ActivityResultContracts.OpenDocument().createIntent(this, type)
                        if (intent.resolveActivity(packageManager) == null) {
                            explainUnavailable(getString(R.string.err_no_file_picker))
                        } else {
                            identityImportSource.launch(type)
                        }
                    },
                    onShareReport = ::shareReport,
                    onCopyReport = ::copyReport,
                    onClearLog = EngineLog::clear,
                    addresses = viewModel.addresses.collectAsStateWithLifecycle().value,
                    traffic = viewModel.traffic.collectAsStateWithLifecycle().value,
                    subscriptionUsage = viewModel.subscriptionUsage.collectAsStateWithLifecycle().value,
                    update = viewModel.update.collectAsStateWithLifecycle().value,
                    updateCheckState = viewModel.updateCheckState.collectAsStateWithLifecycle().value,
                    onCheckUpdates = { viewModel.checkForUpdates(force = true, userRequested = true) },
                    onLiftBlock = { AetherVpnService.liftBlock(this) },
                    onOpenUpdate = ::openReleasePage,
                    updateDownload = viewModel.updateDownload.collectAsStateWithLifecycle().value,
                    canInstallUpdate = viewModel.canInstallInPlace
                        .collectAsStateWithLifecycle().value,
                    updatesInPlace = viewModel.updatesInPlace,
                    onDownloadUpdate = viewModel::downloadUpdate,
                    onInstallUpdate = ::installUpdate,
                    onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                    onDismissUpdate = viewModel::skipUpdate,
                    batteryExempt = batteryExempt,
                    onRequestBatteryExemption = ::requestBatteryExemption,
                    onOpenAppSettings = ::openAppSettings,
                    onAddTile = ::offerQuickSettingsTile,
                    onAddWidget = ::offerHomeScreenWidget,
                )
            }
        }
        handleQuickSettingsConnect(intent)
        handleDestinationShortcut(intent)
        requestNotificationPermissionOnFirstOpen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleQuickSettingsConnect(intent)
        handleDestinationShortcut(intent)
    }

    private fun updateDestinationShortcuts(favorites: List<String>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val manager = getSystemService(ShortcutManager::class.java) ?: return
        val requests = listOf("AUTO" to "🌐 ${getString(R.string.auto_select)}") + favorites.distinct().take(3).map { code ->
            val label = java.util.Locale("", code).getDisplayCountry(resources.configuration.locales[0])
                .ifBlank { code }
            "COUNTRY:$code" to "${countryFlag(code)} $label"
        }
        val shortcuts = requests.mapIndexed { index, (selection, label) ->
            ShortcutInfo.Builder(this, "destination_${index}_${selection.replace(':', '_')}")
                .setShortLabel(label.take(25))
                .setLongLabel(label)
                .setRank(index)
                .setIcon(Icon.createWithResource(this, if (index == 0) R.drawable.ic_shortcut_auto else R.drawable.ic_shortcut_destination))
                .setIntent(
                    Intent(this, WidgetActionActivity::class.java)
                        .setAction(WidgetActionActivity.ACTION_OPEN)
                        .putExtra(WidgetActionActivity.EXTRA_DESTINATION, selection),
                )
                .build()
        }
        manager.dynamicShortcuts = shortcuts
    }

    private fun countryFlag(code: String): String = code.uppercase(java.util.Locale.ROOT)
        .take(2).map { Character.toChars(0x1F1E6 + it.code - 'A'.code).concatToString() }.joinToString("")

    private fun handleDestinationShortcut(intent: Intent?) {
        val selection = intent?.getStringExtra(WidgetActionActivity.EXTRA_DESTINATION) ?: return
        intent.removeExtra(WidgetActionActivity.EXTRA_DESTINATION)
        lifecycleScope.launch {
            viewModel.settingsLoaded.first { it }
            val settings = viewModel.settings.value
            val stage = EngineStatusStore.status.value.stage
            when {
                selection == "AUTO" && stage in setOf(EngineStage.IDLE, EngineStage.ERROR) ->
                    requestConnection(settings.copy(chain = settings.chain.copy(node = "AUTO")))

                selection.startsWith("COUNTRY:") -> {
                    val code = selection.removePrefix("COUNTRY:").uppercase(java.util.Locale.ROOT)
                    if (code !in java.util.Locale.getISOCountries()) return@launch
                    if (stage in setOf(EngineStage.IDLE, EngineStage.ERROR)) {
                        val chosenSettings = viewModel.prepareShortcutDestination(code)
                        requestConnection(chosenSettings)
                    } else if (stage == EngineStage.CONNECTED) {
                        viewModel.selectBestChainNodeForCountry(code)
                    }
                }
            }
        }
    }

    private fun destinationCode(name: String): String? {
        val upper = name.uppercase(java.util.Locale.ROOT)
        val aliases = mapOf("USA" to "US", "UK" to "GB", "UAE" to "AE", "KSA" to "SA", "CZECH REPUBLIC" to "CZ", "CZECHIA" to "CZ")
        aliases.entries.firstOrNull { (alias, _) -> Regex("(?:^|[\\s|_:/-])${Regex.escape(alias)}(?=$|[\\s|_:/-])").containsMatchIn(upper) }
            ?.value?.let { return it }
        Regex("(?:^|[\\s|_:/-])([A-Z]{2})(?=$|[\\s|_:/-])").find(upper)?.groupValues?.getOrNull(1)
            ?.takeIf { it in java.util.Locale.getISOCountries() }?.let { return it }
        return java.util.Locale.getISOCountries().firstOrNull { code ->
            val label = java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH).uppercase(java.util.Locale.ROOT)
            label.isNotBlank() && upper.contains(label)
        }
    }

    /** A tile-triggered launch passes through the same notification and VPN consent flow as Connect. */
    private fun handleQuickSettingsConnect(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_CONNECT_FROM_QUICK_SETTINGS, false) != true) return
        quickSettingsConnectLaunch = true
        intent.removeExtra(EXTRA_CONNECT_FROM_QUICK_SETTINGS)
        lifecycleScope.launch {
            viewModel.settingsLoaded.first { it }
            pendingSettings = viewModel.settings.value
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                launchNotificationPermission()
            } else {
                continueConnectionRequest()
            }
        }
    }

    /**
     * Android requires the user to grant notification access at runtime.
     * Ask on the first ordinary app launch so the live connection card is
     * enabled before the user needs it. A Quick Settings launch already has
     * its own permission-and-connect flow, so it must not race this prompt.
     */
    private fun requestNotificationPermissionOnFirstOpen() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || quickSettingsConnectLaunch) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return

        val preferences = getSharedPreferences("notification_permission", MODE_PRIVATE)
        if (preferences.getBoolean("first_open_requested", false)) return
        preferences.edit().putBoolean("first_open_requested", true).apply()
        window.decorView.post {
            if (!isFinishing && !notificationPermissionRequestInFlight) {
                launchNotificationPermission()
            }
        }
    }

    private fun launchNotificationPermission() {
        if (notificationPermissionRequestInFlight) return
        notificationPermissionRequestInFlight = true
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun requestConnection(settings: AppSettings) {
        if (viewModel.endpointScannerState.value.operation != null) {
            EngineStatusStore.update(
                EngineStatus(
                    EngineStage.ERROR,
                    settings.mode,
                    message = "Cancel the endpoint scan or test before connecting",
                ),
            )
            return
        }
        settings.endpointValidationError()?.let { error ->
            EngineStatusStore.update(
                EngineStatus(EngineStage.ERROR, settings.mode, message = getString(error)),
            )
            return
        }
        settings.tlsOptions.validationError(settings.fragmentTls, settings.encryptedHello)?.let { error ->
            EngineStatusStore.update(EngineStatus(EngineStage.ERROR, settings.mode, message = getString(error)))
            return
        }
        pendingSettings = settings
        if (!updateCheckBeforeConnect) {
            updateCheckBeforeConnect = true
            viewModel.checkForUpdates(force = true, userRequested = true)
        }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            launchNotificationPermission()
            return
        }
        continueConnectionRequest()
    }

    private fun continueConnectionRequest() {
        val settings = pendingSettings ?: return
        if (settings.mode == EngineMode.TUN) {
            val permissionIntent = VpnService.prepare(this)
            if (permissionIntent != null) {
                vpnPermission.launch(permissionIntent)
                return
            }
        }
        pendingSettings = null
        startService(settings)
    }

    /** Opens a prefilled issue draft in the project's GitHub repository. */
    private fun shareReport(report: String) {
        val issueUrl = Uri.Builder()
            .scheme("https")
            .authority("github.com")
            .appendPath("SocalledTaha")
            .appendPath("Connecso-Aether-Client")
            .appendPath("issues")
            .appendPath("new")
            .appendQueryParameter("title", "Connecso Aether 0.1.3 bug report")
            .appendQueryParameter("body", report)
            .build()
        openExternal(
            Intent(Intent.ACTION_VIEW, issueUrl),
            getString(R.string.err_no_browser),
        )
    }

    /**
     * Asks where to save the identity, but only once there is one to save.
     *
     * Opening a picker first and failing afterwards would leave the user with an
     * empty file named as though it held their identity -- which they might then
     * rely on.
     */
    private fun exportIdentity() {
        val payload = viewModel.exportIdentity() ?: return
        val name = "connecso-aether-identity.toml"
        val intent = ActivityResultContracts.CreateDocument("application/toml")
            .createIntent(this, name)
        if (intent.resolveActivity(packageManager) == null) {
            explainUnavailable(getString(R.string.err_no_file_picker))
            return
        }
        pendingIdentityExport = payload
        identityExportTarget.launch(name)
    }

    private fun writeIdentityBackup(uri: Uri, payload: String) {
        val written = runCatching {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(payload.toByteArray()) }
                ?: error(getString(R.string.err_cannot_open_location))
        }
        viewModel.reportIdentityWrite(written.exceptionOrNull()?.message)
    }

    private fun readIdentityBackup(uri: Uri) {
        val payload = runCatching {
            contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                ?: error(getString(R.string.err_cannot_read_file))
        }
        payload.fold(
            onSuccess = viewModel::importIdentity,
            onFailure = { viewModel.reportIdentityWrite(it.message) },
        )
    }

    private fun copyReport(report: String) {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Connecso Aether diagnostics", report))
    }

    private fun openExternal(intent: Intent, unavailable: String) {
        if (intent.resolveActivity(packageManager) == null) {
            explainUnavailable(unavailable)
            return
        }
        runCatching { startActivity(intent) }.onFailure { explainUnavailable(unavailable) }
    }

    private fun explainUnavailable(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun startService(settings: AppSettings) {
        AetherVpnService.start(
            this,
            settings.toNativeJson(this),
            settings.chainForService().encode(),
            settings.splitTunnel.encode(),
            settings.killSwitch,
            settings.strictKillSwitch,
            settings.carrier,
            settings.secondCarrier,
            settings.torBridge,
            settings.torBridges,
            settings.psiphonRegion,
            settings.automaticCarrier,
        )
    }
}
