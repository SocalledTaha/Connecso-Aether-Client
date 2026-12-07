package com.connecso.aether.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader as AndroidShader
import com.connecso.aether.AddressPair
import com.connecso.aether.ChainState
import com.connecso.aether.SpeedTestState
import com.connecso.aether.BridgeMessage
import com.connecso.aether.EndpointScannerState
import com.connecso.aether.IdentityMessage
import com.connecso.aether.UpdateCheckUiState
import com.connecso.aether.R
import com.connecso.aether.data.AppSettings
import com.connecso.aether.data.AppLanguage
import com.connecso.aether.data.ThemeMode
import com.connecso.aether.data.UpdateChecker
import com.connecso.aether.data.UpdateDownload
import com.connecso.aether.data.SubscriptionUsage
import com.connecso.aether.service.EngineStage
import com.connecso.aether.service.EngineStatus
import com.connecso.aether.service.LogEntry
import com.connecso.aether.service.TrafficSample
import com.connecso.aether.ui.theme.AetherTheme
import java.io.File

private enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    SETTINGS(R.string.settings, AetherIcons.Settings),
    HOME(R.string.home_tab_connect, AetherIcons.Power),
    DESTINATIONS(R.string.destinations_title, AetherIcons.Globe),
    ROUTES(R.string.home_tab_methods, AetherIcons.Routes),
    TRAFFIC(R.string.home_tab_tools, AetherIcons.Sliders),
    LOGS(R.string.home_tab_logs, AetherIcons.Pulse),
}

/** Return a page only for swipes that lead to a neighboring primary page. */
private fun swipeDestination(selected: Tab?, delta: Float, isPersian: Boolean): Tab? {
    return when (selected) {
        Tab.HOME -> when {
            (isPersian && delta > 0f) || (!isPersian && delta < 0f) -> Tab.SETTINGS
            (isPersian && delta < 0f) || (!isPersian && delta > 0f) -> Tab.DESTINATIONS
            else -> null
        }
        Tab.SETTINGS -> if ((isPersian && delta < 0f) || (!isPersian && delta > 0f)) Tab.HOME else null
        Tab.DESTINATIONS -> if ((isPersian && delta > 0f) || (!isPersian && delta < 0f)) Tab.HOME else null
        else -> null
    }
}

/** Sub-screens keep their parent tab selected. */
private enum class Destination(val tab: Tab?) {
    HOME(Tab.HOME),
    DESTINATIONS(Tab.DESTINATIONS),
    ROUTES(Tab.ROUTES),
    ENDPOINT(Tab.ROUTES),
    ROUTING_RULES(Tab.ROUTES),
    TRAFFIC(Tab.TRAFFIC),
    SPLIT_TUNNEL(Tab.TRAFFIC),
    SETTINGS(null),
    CONNECTION_METHODS(null),
    LAN_SHARING(null),
    SUBSCRIPTIONS(null),
    DIAGNOSTICS(Tab.LOGS),
    IDENTITY(null),
    ABOUT(null),
    LICENSES(null),
}

@Composable
fun ConnecsoApp(
    settings: AppSettings,
    engineStatus: EngineStatus,
    hotPingMs: Long? = null,
    onRefreshHotPing: () -> Unit = {},
    endpointScannerState: EndpointScannerState,
    chainState: ChainState = ChainState(),
    nativeVersion: String?,
    logEntries: List<LogEntry> = emptyList(),
    onSettingsChange: (AppSettings) -> Unit,
    onConnect: (AppSettings) -> Unit,
    onStop: () -> Unit,
    onScanEndpoints: (AppSettings) -> Unit,
    onTestEndpoint: (AppSettings) -> Unit,
    onResetEndpoint: (AppSettings) -> Unit,
    onCancelEndpointScan: () -> Unit,
    onFetchBridges: (String) -> Unit = {},
    bridgesFetching: Boolean = false,
    bridgesMessage: BridgeMessage? = null,
    detectedCountry: String = "",
    psiphonRegions: List<String> = emptyList(),
    onRefreshChainNodes: () -> Unit = {},
    onRefreshChainSource: (String) -> Unit = {},
    onRefreshSubscriptionUsage: () -> Unit = {},
    onLoadChainNodes: () -> Unit = {},
    onPingFavoriteChainNodes: () -> Unit = {},
    onSelectChainNode: (String) -> Unit = {},
    onTestChainNodes: () -> Unit = {},
    onTestChainNodesSelected: (List<String>) -> Unit = {},
    onAutoSelectChainNode: (Boolean) -> Unit = {},
    speedTest: SpeedTestState = SpeedTestState(),
    onSpeedTest: () -> Unit = {},
    onCancelChainTests: () -> Unit = {},
    identityMessage: IdentityMessage? = null,
    onExportIdentity: () -> Unit = {},
    onImportIdentity: () -> Unit = {},
    onShareReport: (String) -> Unit = {},
    onCopyReport: (String) -> Unit = {},
    onClearLog: () -> Unit = {},
    addresses: AddressPair = AddressPair(),
    traffic: TrafficSample = TrafficSample(),
    subscriptionUsage: SubscriptionUsage? = null,
    update: UpdateChecker.Available? = null,
    updateCheckState: UpdateCheckUiState = UpdateCheckUiState.IDLE,
    onCheckUpdates: () -> Unit = {},
    updateDownload: UpdateDownload = UpdateDownload.Idle,
    canInstallUpdate: Boolean = false,
    updatesInPlace: Boolean = false,
    onLiftBlock: () -> Unit = {},
    onOpenUpdate: (String) -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onInstallUpdate: (File) -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    batteryExempt: Boolean = true,
    onRequestBatteryExemption: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onAddTile: () -> Unit = {},
    onAddWidget: () -> Unit = {},
    television: Boolean? = null,
) {
    var navigation by rememberSaveable(
        stateSaver = listSaver<List<Destination>, String>(
            save = { stack -> stack.map { it.name } },
            restore = { names -> names.map { Destination.valueOf(it) } },
        ),
    ) { mutableStateOf(listOf(Destination.HOME)) }
    val destination = navigation.last()
    val activeTab = when (destination) {
        Destination.SETTINGS, Destination.CONNECTION_METHODS, Destination.LAN_SHARING, Destination.SUBSCRIPTIONS, Destination.LICENSES -> Tab.SETTINGS
        Destination.DESTINATIONS -> Tab.DESTINATIONS
        else -> destination.tab
    }
    val screenState = rememberSaveableStateHolder()
    val settingsFocus = remember { FocusRequester() }
    val isTelevision = television ?: TvUiPolicy.isTelevision(LocalConfiguration.current.uiMode)
    val isPersian = settings.language == AppLanguage.PERSIAN ||
        (settings.language == AppLanguage.SYSTEM && LocalConfiguration.current.locales[0].language == "fa")
    val inputModeManager = LocalInputModeManager.current
    val connectFocus = remember { FocusRequester() }
    val endpointFocus = remember { FocusRequester() }
    val rulesFocus = remember { FocusRequester() }
    val appsFocus = remember { FocusRequester() }
    val identityFocus = remember { FocusRequester() }
    val diagnosticsFocus = remember { FocusRequester() }
    val aboutFocus = remember { FocusRequester() }
    var returnDestination by remember { mutableStateOf<Destination?>(null) }
    var returnFocus by remember { mutableStateOf<FocusRequester?>(null) }

    fun openDetail(detail: Destination, requester: FocusRequester? = null) {
        if (destination == detail) return
        returnDestination = destination
        returnFocus = requester
        navigation = navigation + detail
    }

    fun goBack(): Boolean {
        if (navigation.size > 1) {
            navigation = navigation.dropLast(1)
            return true
        }
        if (destination != Destination.HOME) {
            navigation = listOf(Destination.HOME)
            return true
        }
        return false
    }

    LaunchedEffect(isTelevision) {
        if (isTelevision) {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            if (destination == Destination.HOME) connectFocus.requestFocus()
        }
    }

    LaunchedEffect(destination) {
        if (destination == returnDestination) {
            returnFocus?.requestFocus()
            returnDestination = null
            returnFocus = null
        }
    }

    BackHandler(enabled = navigation.size > 1 || destination != Destination.HOME) { goBack() }

    CompositionLocalProvider(LocalTvMode provides isTelevision) {
        AetherAppShell(
            selected = activeTab,
            isTelevision = isTelevision,
            onControllerBack = ::goBack,
            onOpenSettings = { openDetail(Destination.SETTINGS, settingsFocus) },
            onOpenSplitTunneling = { openDetail(Destination.SPLIT_TUNNEL, appsFocus) },
            onOpenHome = { navigation = listOf(Destination.HOME) },
            isPersian = isPersian,
            settingsModifier = Modifier.focusRequester(settingsFocus),
            splitTunnelingModifier = Modifier.focusRequester(appsFocus),
            settings = settings,
            onSettingsChange = onSettingsChange,
            onSelect = { tab ->
                returnDestination = null
                returnFocus = null
                navigation = listOf(when (tab) {
                    Tab.SETTINGS -> Destination.SETTINGS
                    Tab.DESTINATIONS -> Destination.DESTINATIONS
                    Tab.HOME -> Destination.HOME
                    Tab.ROUTES -> Destination.ROUTES
                    Tab.TRAFFIC -> Destination.TRAFFIC
                    Tab.LOGS -> Destination.DIAGNOSTICS
                })
            },
        ) { swipeHome ->
            screenState.SaveableStateProvider(destination.name) {
                when (destination) {
                    Destination.HOME -> HomeScreen(
                        settings = settings,
                        status = engineStatus,
                        hotPingMs = hotPingMs,
                        onRefreshHotPing = onRefreshHotPing,
                        addresses = addresses,
                        traffic = traffic,
                        subscriptionUsage = subscriptionUsage,
                        chainSelection = chainState.selected,
                        chainState = chainState,
                        onOpenDestinations = { openDetail(Destination.DESTINATIONS) },
                        update = update,
                        updateDownload = updateDownload,
                        canInstallUpdate = canInstallUpdate,
                        updatesInPlace = updatesInPlace,
                        onLiftBlock = onLiftBlock,
                        onOpenUpdate = onOpenUpdate,
                        onDownloadUpdate = onDownloadUpdate,
                        onInstallUpdate = onInstallUpdate,
                        onCancelUpdateDownload = onCancelUpdateDownload,
                        onDismissUpdate = onDismissUpdate,
                        onToggleConnection = {
                            when (engineStatus.stage) {
                                EngineStage.IDLE, EngineStage.ERROR -> onConnect(settings)
                                EngineStage.STOPPING -> Unit
                                else -> onStop()
                            }
                        },
                        onGoToRoutes = { openDetail(Destination.ROUTES) },
                        onGoToEndpoint = { openDetail(Destination.ENDPOINT) },
                        onGoToTraffic = { openDetail(Destination.TRAFFIC) },
                        onSettingsChange = onSettingsChange,
                        onGoToDiagnostics = { openDetail(Destination.DIAGNOSTICS) },
                        onRefreshChainNodes = onRefreshChainNodes,
                        onRefreshSubscriptionUsage = onRefreshSubscriptionUsage,
                        onLoadChainNodes = onLoadChainNodes,
                        onSelectChainNode = onSelectChainNode,
                        onTestChainNodesSelected = onTestChainNodesSelected,
                        onAutoSelectChainNode = { onAutoSelectChainNode(false) },
                        speedTest = speedTest,
                        onSpeedTest = onSpeedTest,
                        connectModifier = Modifier.focusRequester(connectFocus),
                        compact = isTelevision,
                        onSwipeToSettings = if (isTelevision) ({}) else ({ openDetail(Destination.SETTINGS, settingsFocus) }),
                    )
                    Destination.ROUTES -> RoutesScreen(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        onGoToEndpoint = { openDetail(Destination.ENDPOINT, endpointFocus) },
                        onGoToRoutingRules = { openDetail(Destination.ROUTING_RULES, rulesFocus) },
                        onGoToTraffic = { openDetail(Destination.TRAFFIC) },
                        onFetchBridges = onFetchBridges,
                        bridgesFetching = bridgesFetching,
                        bridgesMessage = bridgesMessage,
                        detectedCountry = detectedCountry,
                        psiphonRegions = psiphonRegions,
                        endpointModifier = Modifier.focusRequester(endpointFocus),
                        routingRulesModifier = Modifier.focusRequester(rulesFocus),
                    )
                    Destination.ENDPOINT -> EndpointScreen(settings, engineStatus, endpointScannerState, onSettingsChange, onScanEndpoints, onTestEndpoint, onResetEndpoint, onCancelEndpointScan, onBack = ::goBack)
                    Destination.TRAFFIC -> TrafficScreen(settings, engineStatus, ::goBack, onSettingsChange, { openDetail(Destination.ENDPOINT) }, { openDetail(Destination.ROUTING_RULES) })
                    Destination.DESTINATIONS -> DestinationsScreen(
                        settings = settings,
                        chainState = chainState,
                        selected = chainState.selected ?: settings.chain.node.orEmpty(),
                        onRefresh = onRefreshChainNodes,
                        onLoad = onLoadChainNodes,
                        onPingFavorites = onPingFavoriteChainNodes,
                        onSettingsChange = onSettingsChange,
                        onSelect = { node ->
                            if (node == "DIRECT") {
                                if (engineStatus.stage == EngineStage.CONNECTED && settings.chain.hasNodes) onSelectChainNode(node)
                                else onSettingsChange(settings.copy(chain = settings.chain.copy(node = null)))
                            }
                            else onSelectChainNode(node)
                        },
                        onPing = onTestChainNodesSelected,
                        onAutoSelect = { favoriteOnly -> onAutoSelectChainNode(favoriteOnly) },
                        onBack = ::goBack,
                        onSwipeToHome = swipeHome,
                    )
                    Destination.SPLIT_TUNNEL -> SplitTunnelScreen(settings, onSettingsChange, ::goBack)
                    Destination.ROUTING_RULES -> RoutingRulesScreen(settings, onSettingsChange, ::goBack)
                    Destination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        batteryExempt = batteryExempt,
                        onRequestBatteryExemption = onRequestBatteryExemption,
                        onOpenAppSettings = onOpenAppSettings,
                        onAddTile = onAddTile,
                        onAddWidget = onAddWidget,
                        onGoToDiagnostics = { openDetail(Destination.DIAGNOSTICS, diagnosticsFocus) },
                        onGoToAbout = { openDetail(Destination.ABOUT, aboutFocus) },
                        onGoToLicenses = { openDetail(Destination.LICENSES) },
                        onGoToIdentity = { openDetail(Destination.IDENTITY, identityFocus) },
                        onGoToLanSharing = { openDetail(Destination.LAN_SHARING) },
                        onGoToSubscriptions = { openDetail(Destination.SUBSCRIPTIONS) },
                        onGoToRoutingRules = { openDetail(Destination.ROUTING_RULES) },
                        onGoToRoutes = { openDetail(Destination.ROUTES) },
                        onGoToEndpoint = { openDetail(Destination.ENDPOINT) },
                        onGoToTraffic = { openDetail(Destination.TRAFFIC) },
                        onGoToConnectionMethods = { openDetail(Destination.CONNECTION_METHODS) },
                        isTelevision = isTelevision,
                        identityModifier = Modifier.focusRequester(identityFocus),
                        diagnosticsModifier = Modifier.focusRequester(diagnosticsFocus),
                        aboutModifier = Modifier.focusRequester(aboutFocus),
                        onBack = ::goBack,
                    )
                    Destination.CONNECTION_METHODS -> ConnectionMethodsScreen(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                        onBack = ::goBack,
                    )
                    Destination.LAN_SHARING -> LanSharingScreen(
                        settings = settings,
                        engineStatus = engineStatus,
                        onSettingsChange = onSettingsChange,
                        onBack = ::goBack,
                    )
                    Destination.SUBSCRIPTIONS -> SubscriptionsScreen(
                        settings = settings,
                        connected = engineStatus.stage == EngineStage.CONNECTED,
                        usage = subscriptionUsage,
                        onSettingsChange = onSettingsChange,
                        onRefresh = {
                            onRefreshSubscriptionUsage()
                            if (engineStatus.stage == EngineStage.CONNECTED) onRefreshChainNodes()
                        },
                        onBack = ::goBack,
                    )
                    Destination.DIAGNOSTICS -> DiagnosticsScreen(settings, engineStatus, nativeVersion, logEntries, if (navigation.size > 1) ({ goBack() }) else null, onShareReport, onCopyReport, onClearLog)
                    Destination.IDENTITY -> IdentityScreen(settings, identityMessage, onExportIdentity, onImportIdentity, ::goBack)
                    Destination.ABOUT -> AboutScreen(
                        nativeVersion,
                        settings,
                        engineStatus.stage == EngineStage.CONNECTED,
                        update,
                        updateCheckState,
                        onCheckUpdates,
                        onSettingsChange,
                        onOpenUpdate,
                        ::goBack,
                    )
                    Destination.LICENSES -> LicensesScreen(::goBack)
                }
            }
        }
    }
}
private fun Modifier.detailSwipeBack(enabled: Boolean, onBack: () -> Boolean): Modifier =
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        var drag = 0f
        detectHorizontalDragGestures(
            onDragStart = { drag = 0f },
            onHorizontalDrag = { change, amount ->
                drag += amount
                change.consume()
            },
            onDragEnd = { if (drag >= 72.dp.toPx()) onBack() },
        )
    }

@Composable
private fun AetherAppShell(
    selected: Tab?,
    isTelevision: Boolean,
    onSelect: (Tab) -> Unit,
    onControllerBack: () -> Boolean,
    onOpenSettings: () -> Unit,
    onOpenSplitTunneling: () -> Unit,
    onOpenHome: () -> Unit,
    isPersian: Boolean,
    settingsModifier: Modifier,
    splitTunnelingModifier: Modifier,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    content: @Composable BoxScope.(onSwipeToHome: () -> Unit) -> Unit,
) {
    val colors = AetherTheme.colors
    var pagerDrag by remember { mutableStateOf(0f) }
    val transitionBlur = remember { Animatable(0f) }
    val transitionScope = rememberCoroutineScope()
    var transitionInProgress by remember { mutableStateOf(false) }
    fun withBlurTransition(action: () -> Unit) {
        if (transitionInProgress) return
        transitionInProgress = true
        transitionScope.launch {
            transitionBlur.snapTo(16f)
            withFrameNanos { }
            action()
            transitionBlur.animateTo(0f, tween(320))
            transitionInProgress = false
        }
    }
    val expanded = isTelevision || LocalConfiguration.current.screenWidthDp >= 600
    Row(
        Modifier.fillMaxSize().background(colors.ink1).statusBarsPadding()
            .then(if (isTelevision) Modifier.padding(
                horizontal = TvUiPolicy.safeHorizontalInset,
                vertical = TvUiPolicy.safeVerticalInset,
            ) else Modifier)
            .tvControllerBack(onControllerBack),
    ) {
        if (expanded) TvNavigationRail(selected, onSelect)
        Column(
            Modifier.weight(1f).fillMaxSize().graphicsLayer {
                val validSwipe = swipeDestination(selected, pagerDrag, isPersian) != null
                translationX = if (validSwipe) pagerDrag * 0.18f else 0f
                val dragBlur = if (validSwipe) (kotlin.math.abs(pagerDrag) / 22f).coerceIn(0f, 20f) else 0f
                val blur = maxOf(dragBlur, transitionBlur.value)
                renderEffect = if (blur > 0.05f) AndroidRenderEffect.createBlurEffect(
                    blur, blur, AndroidShader.TileMode.CLAMP,
                ).asComposeRenderEffect() else null
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FamilyHeader(
                onOpenSettings, settingsModifier, onOpenSplitTunneling,
                splitTunnelingModifier, settings, onSettingsChange,
                onOpenHome = if (expanded) null else onOpenHome,
                isPersian = isPersian,
                selected = selected,
                expanded = expanded,
            )
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                BoxWithConstraints(
                    Modifier.fillMaxSize().then(if (expanded) Modifier else Modifier.widthIn(max = 520.dp))
                        .then(if (selected in setOf(Tab.SETTINGS, Tab.HOME, Tab.DESTINATIONS)) Modifier else Modifier)
                        .pointerInput(isPersian, selected) {
                            if (selected !in setOf(Tab.SETTINGS, Tab.HOME, Tab.DESTINATIONS)) return@pointerInput
                            var startX = 0f
                            var totalDrag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> startX = offset.x; totalDrag = 0f; pagerDrag = 0f },
                                onHorizontalDrag = { change, amount ->
                                    totalDrag += amount
                                    val edge = 24.dp.toPx()
                                    if (startX > edge && startX < size.width - edge) {
                                        pagerDrag = totalDrag
                                        change.consume()
                                    }
                                },
                                onDragEnd = {
                                    val destination = if (kotlin.math.abs(pagerDrag) >= 56.dp.toPx()) {
                                        swipeDestination(selected, pagerDrag, isPersian)
                                    } else null
                                    if (destination != null) withBlurTransition { onSelect(destination) }
                                    pagerDrag = 0f
                                },
                                onDragCancel = { pagerDrag = 0f },
                            )
                        },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        content { withBlurTransition { onSelect(Tab.HOME) } }
                    }
                }
            }
            // The Connecso mobile preview keeps the primary connection view
            // uncluttered. The existing destinations remain in source for later
            // product configuration but are not presented as navigation menus.
        }
    }
}

@Composable
private fun FamilyHeader(
    onOpenSettings: () -> Unit,
    settingsModifier: Modifier,
    onOpenSplitTunneling: () -> Unit,
    splitTunnelingModifier: Modifier,
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenHome: (() -> Unit)? = null,
    isPersian: Boolean = false,
    selected: Tab? = null,
    expanded: Boolean = false,
) {
    val colors = AetherTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().then(if (expanded) Modifier else Modifier.widthIn(max = 520.dp)).padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.connecso_logo), null,
                Modifier.size(52.dp).clickable(enabled = onOpenHome != null) { onOpenHome?.invoke() })
            Text(
                stringResource(R.string.app_name), style = AetherTheme.type.RowTitle,
                color = colors.text, modifier = Modifier.weight(1f).padding(start = 7.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val languageInteraction = remember { MutableInteractionSource() }
            val languageShape = RoundedCornerShape(50)
            val isPersian = settings.language == AppLanguage.PERSIAN ||
                (settings.language == AppLanguage.SYSTEM && androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "fa")
            Box(
                Modifier.width(68.dp).height(40.dp).clip(languageShape)
                    .background(colors.ink2).border(1.dp, colors.lineSoft, languageShape)
                    .tvControllerActivation {
                        val next = if (isPersian) AppLanguage.ENGLISH else AppLanguage.PERSIAN
                        onSettingsChange(settings.copy(language = next))
                    }
                    .clickable(
                        languageInteraction, LocalIndication.current, role = Role.Button,
                        onClick = {
                            val next = if (isPersian) AppLanguage.ENGLISH else AppLanguage.PERSIAN
                            onSettingsChange(settings.copy(language = next))
                        },
                    )
                    .controllerFocus(languageInteraction, languageShape).testTag("top-language-toggle"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(AetherIcons.Globe, null, Modifier.size(17.dp), colors.text2)
                    Text(if (isPersian) "FA" else "EN", style = AetherTheme.type.Small, color = colors.text2)
                }
            }
            Spacer(Modifier.width(6.dp))
            Spacer(Modifier.width(6.dp))
            val themeInteraction = remember { MutableInteractionSource() }
            Box(
                Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(colors.ink2)
                    .tvControllerActivation {
                        val next = if (colors.isDark) ThemeMode.LIGHT else ThemeMode.DARK
                        onSettingsChange(settings.copy(themeMode = next))
                    }
                    .clickable(
                        themeInteraction, LocalIndication.current, role = Role.Button,
                        onClick = {
                            val next = if (colors.isDark) ThemeMode.LIGHT else ThemeMode.DARK
                            onSettingsChange(settings.copy(themeMode = next))
                        },
                    )
                    .controllerFocus(themeInteraction, androidx.compose.foundation.shape.CircleShape)
                    .testTag("top-theme-toggle"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (colors.isDark) AetherIcons.Sun else AetherIcons.Moon,
                    stringResource(if (colors.isDark) R.string.theme_light else R.string.theme_dark),
                    Modifier.size(20.dp), colors.text2,
                )
            }
            Spacer(Modifier.width(4.dp))
            val settingsInteraction = remember { MutableInteractionSource() }
            Box(
                settingsModifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .tvControllerActivation(onClick = onOpenSettings)
                    .clickable(settingsInteraction, LocalIndication.current, role = Role.Button, onClick = onOpenSettings)
                    .controllerFocus(settingsInteraction, androidx.compose.foundation.shape.CircleShape)
                    .testTag("tab-settings"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AetherIcons.Settings, stringResource(R.string.settings), Modifier.size(21.dp), colors.text2)
            }
        }

        val splitInteraction = remember { MutableInteractionSource() }
        Row(
            splitTunnelingModifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                .background(colors.ink2).border(1.dp, colors.lineSoft, RoundedCornerShape(14.dp))
                .tvControllerActivation(onClick = onOpenSplitTunneling)
                .clickable(splitInteraction, LocalIndication.current, role = Role.Button, onClick = onOpenSplitTunneling)
                .controllerFocus(splitInteraction, RoundedCornerShape(14.dp))
                .testTag("top-split-tunneling")
                .padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AetherIcons.Apps, null, Modifier.size(21.dp), colors.brand)
            Text(
                stringResource(R.string.split_tunneling), style = AetherTheme.type.Small,
                color = colors.text, modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
            Icon(AetherIcons.Chevron, null, Modifier.size(18.dp), colors.text2)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun HeaderPageButton(
    icon: ImageVector,
    @StringRes label: Int,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.size(38.dp).clip(RoundedCornerShape(50))
            .background(if (selected) colors.brand.copy(alpha = 0.14f) else colors.ink2)
            .clickable(interaction, LocalIndication.current, role = Role.Tab, onClick = onClick)
            .testTag("main-page-${label}"),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, stringResource(label), Modifier.size(19.dp), if (selected) colors.brand else colors.text2) }
}

private fun Modifier.primaryPagerGestures(
    isPersian: Boolean,
    onDrag: (Float) -> Unit,
): Modifier = pointerInput(isPersian) {
    detectHorizontalDragGestures(
        onDragStart = { onDrag(0f) },
        onHorizontalDrag = { change, amount -> onDrag(amount); change.consume() },
        onDragEnd = { onDrag(0f) },
    )
}

@Composable
private fun TvNavigationRail(selected: Tab?, onSelect: (Tab) -> Unit) {
    val colors = AetherTheme.colors
    Column(
        modifier = Modifier
            .widthIn(min = 122.dp, max = 148.dp)
            .fillMaxSize()
            .background(colors.ink1)
            .border(1.dp, colors.line, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 20.dp)
            .focusGroup(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(AetherIcons.Globe, null, Modifier.size(34.dp), colors.brand)
        Spacer(Modifier.height(18.dp))
        Tab.entries.forEach { tab ->
            val active = tab == selected
            val interaction = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (active) colors.brand.copy(alpha = 0.12f) else Color.Transparent)
                    .border(
                        1.dp,
                        if (active) colors.brand.copy(alpha = 0.38f) else Color.Transparent,
                        shape,
                    )
                    .tvControllerActivation { onSelect(tab) }
                    .selectable(selected = active, role = Role.Tab, interactionSource = interaction, indication = LocalIndication.current, onClick = { onSelect(tab) })
                    .controllerFocus(interaction, shape)
                    .testTag("tab-${tab.name.lowercase()}")
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    tab.icon,
                    null,
                    Modifier.size(24.dp),
                    if (active) colors.brand else colors.text3,
                )
                Text(
                    stringResource(tab.label),
                    style = AetherTheme.type.Small,
                    color = if (active) colors.text else colors.text3,
                )
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun TabBar(selected: Tab?, onSelect: (Tab) -> Unit) {
    val colors = AetherTheme.colors
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)).background(colors.ink2).selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                val active = tab == selected
                val interaction = remember { MutableInteractionSource() }
                val shape = RoundedCornerShape(16.dp)
                val largeText = LocalConfiguration.current.fontScale > 1.5f
                val label = stringResource(tab.label)
                Box(
                    Modifier.weight(if (largeText && active) 1.5f else 1f)
                        .heightIn(min = 72.dp)
                        .selectable(
                            selected = active, role = Role.Tab,
                            interactionSource = interaction, indication = LocalIndication.current,
                            onClick = { onSelect(tab) },
                        )
                        .controllerFocus(interaction, shape)
                        .testTag("tab-${tab.name.lowercase()}")
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(tab.icon, label, Modifier.size(22.dp), if (active) colors.brand else colors.text2)
                        if (!largeText || active) {
                            Text(label, style = AetherTheme.type.Small,
                                color = if (active) colors.brand else colors.text2,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (active) Box(
                        Modifier.align(Alignment.BottomCenter).width(28.dp).height(3.dp)
                            .background(colors.brand, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}
