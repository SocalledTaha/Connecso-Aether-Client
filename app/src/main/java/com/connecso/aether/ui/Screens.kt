package com.connecso.aether.ui

import androidx.annotation.StringRes
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.connecso.aether.AddressPair
import com.connecso.aether.ChainState
import com.connecso.aether.SpeedTestState
import com.connecso.aether.core.ChainNode
import com.connecso.aether.EndpointOperation
import com.connecso.aether.BridgeMessage
import com.connecso.aether.EndpointScannerState
import com.connecso.aether.IdentityMessage
import com.connecso.aether.R
import com.connecso.aether.data.AppLanguage
import com.connecso.aether.data.AppSettings
import com.connecso.aether.data.SubscriptionUsage
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.connecso.aether.core.CarrierStage
import com.connecso.aether.core.EndpointProbeProfile
import com.connecso.aether.core.applyTo
import com.connecso.aether.data.Carrier
import com.connecso.aether.core.TorBridges
import com.connecso.aether.data.TorBridge
import com.connecso.aether.data.EndpointAddress
import com.connecso.aether.data.EndpointFamily
import com.connecso.aether.data.EndpointMode
import com.connecso.aether.data.EngineMode
import com.connecso.aether.data.DEFAULT_LAN_SHARING_PORT
import com.connecso.aether.data.LanNoticeLevel
import com.connecso.aether.data.LocalAddress
import com.connecso.aether.data.ScanStrategy
import com.connecso.aether.data.ThemeMode
import com.connecso.aether.data.TunnelProtocol
import com.connecso.aether.data.TlsFragmentMode
import com.connecso.aether.data.UpdateChecker
import com.connecso.aether.service.EngineStage
import com.connecso.aether.service.HopStatus
import com.connecso.aether.service.EngineStatus
import com.connecso.aether.service.LogEntry
import com.connecso.aether.service.LogLevel
import com.connecso.aether.service.TrafficSample
import com.connecso.aether.data.UpdateDownload
import com.connecso.aether.UpdateCheckUiState
import com.connecso.aether.service.formatBytes
import java.io.File
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.connecso.aether.service.formatRate
import com.connecso.aether.ui.theme.AetherTheme
import com.connecso.aether.ui.theme.AetherType
import kotlinx.coroutines.delay

// -------------------------------------------------------------- profiles ----

/**
 * A profile is a preset over the settings the engine actually takes.
 *
 * All four preset to MASQUE. WireGuard is deliberately not behind a profile:
 * it uses a separate account and a separate set of endpoints, so the first
 * connect after switching has its own provisioning and its own scan to do.
 * That is a choice worth making knowingly, under Manual, rather than something
 * a friendly-sounding preset does on the user's behalf.
 */
enum class ConnectionProfile(
    // Resource ids rather than strings: an enum is built once, before there is
    // any composition to read resources from, and its labels have to be able to
    // change language along with everything else.
    @StringRes val label: Int,
    @StringRes val description: Int,
    @StringRes val tag: Int?,
    val scan: ScanStrategy?,
    val transport: TunnelProtocol?,
) {
    ADAPTIVE(
        R.string.profile_adaptive,
        R.string.works_on_most_networks_start_here,
        R.string.profile_recommended,
        ScanStrategy.TURBO,
        TunnelProtocol.AUTO,
    ),
    PATCHY(
        R.string.patchy_signal,
        R.string.for_mobile_data_that_keeps_dropping,
        null,
        ScanStrategy.THOROUGH,
        TunnelProtocol.AUTO,
    ),
    STRICT(
        R.string.strict_network,
        R.string.for_wi_fi_that_blocks_a_lot,
        null,
        ScanStrategy.STEALTH,
        TunnelProtocol.H2,
    ),
    MANUAL(R.string.profile_manual, R.string.you_choose_every_setting_yourself, null, null, null),
    ;

    val icon: ImageVector
        get() = when (this) {
            ADAPTIVE -> AetherIcons.Sparkle
            PATCHY -> AetherIcons.Pulse
            STRICT -> AetherIcons.Lock
            MANUAL -> AetherIcons.Sliders
        }
}

fun AppSettings.activeProfile(): ConnectionProfile =
    ConnectionProfile.entries.firstOrNull {
        it.scan == scanStrategy && it.transport == transport
    } ?: ConnectionProfile.MANUAL

fun AppSettings.applyProfile(profile: ConnectionProfile): AppSettings =
    if (profile.scan == null || profile.transport == null) {
        this
    } else {
        copy(scanStrategy = profile.scan, transport = profile.transport)
    }

@Composable
fun AppSettings.endpointSummary(): String = when (endpointMode) {
    EndpointMode.AUTOMATIC -> stringResource(R.string.chosen_automatically)
    else -> EndpointAddress.normalize(customEndpoint)?.let {
        if (endpointMode == EndpointMode.CUSTOM_FIRST) it else stringResource(R.string.it_no_fallback, it)
    } ?: stringResource(R.string.specific_address_not_set_yet)
}

fun EngineStage.toConnectState(): ConnectState = when (this) {
    EngineStage.IDLE -> ConnectState.IDLE
    EngineStage.PREPARING, EngineStage.CONNECTING, EngineStage.STOPPING -> ConnectState.WORKING
    EngineStage.CONNECTED -> ConnectState.LIVE
    EngineStage.ERROR -> ConnectState.FAILED
}

/** The scrolling page body every screen sits in. */
@Composable
internal fun ScreenColumn(
    fillViewport: Boolean = false,
    distributeSpace: Boolean = false,
    bottomAlign: Boolean = false,
    content: @Composable ColumnScopeAlias.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillViewport) Modifier.heightIn(min = maxHeight) else Modifier)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
                // Inside the scroll, so the keyboard adds room to scroll into rather
                // than shrinking the page. Without it the control below a field is
                // underneath the keyboard the field just opened -- which on the exit
                // chain is the button that saves what was typed.
                .imePadding(),
            verticalArrangement = when {
                bottomAlign -> Arrangement.Bottom
                distributeSpace -> Arrangement.SpaceBetween
                else -> Arrangement.Top
            },
            content = content,
        )
    }
}

// ------------------------------------------------------------------ home ----

/**
 * The carrier path, hop by hop, and how far each one has got.
 *
 * Only worth showing when there are two. With one carrier this would repeat
 * the card the user set it on; with two it is the one thing worth reading when
 * a session will not come up, because "it did not connect" does not say which
 * end to change.
 *
 * The arrow follows the layout direction rather than being drawn once and left
 * to point the wrong way in Persian, where the row itself is laid out from the
 * right and the first hop is the rightmost.
 */
@Composable
private fun CarrierPathRow(
    path: List<HopStatus>,
    modifier: Modifier = Modifier,
    // False for Automatic's attempts, which are alternatives rather than hops:
    // an arrow between them would say one dials through the next.
    ordered: Boolean = true,
) {
    val colors = AetherTheme.colors
    val arrow = if (LocalLayoutDirection.current == LayoutDirection.Rtl) "\u2190" else "\u2192"
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        path.forEachIndexed { index, hop ->
            if (index > 0 && ordered) {
                Text(arrow, style = AetherTheme.type.Label, color = colors.text3)
            }
            val tint = when (hop.stage) {
                CarrierStage.CONNECTED -> colors.signalLive
                CarrierStage.FAILED -> colors.signalFailed
                CarrierStage.CONNECTING -> colors.signalWorking
                CarrierStage.STOPPED -> colors.text3
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    hop.carrier.wireName.take(3).uppercase(),
                    style = AetherTheme.type.Label,
                    color = tint,
                )
                Text(
                    when (hop.stage) {
                        CarrierStage.CONNECTED -> "\u2713"
                        CarrierStage.FAILED -> "\u2715"
                        CarrierStage.CONNECTING -> "\u2026"
                        CarrierStage.STOPPED -> "\u00b7"
                    },
                    style = AetherTheme.type.Label,
                    color = tint,
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    settings: AppSettings,
    status: EngineStatus,
    hotPingMs: Long? = null,
    onRefreshHotPing: () -> Unit = {},
    addresses: AddressPair,
    traffic: TrafficSample,
    subscriptionUsage: SubscriptionUsage? = null,
    chainSelection: String?,
    chainState: ChainState,
    update: UpdateChecker.Available?,
    updateDownload: UpdateDownload,
    canInstallUpdate: Boolean,
    updatesInPlace: Boolean,
    onLiftBlock: () -> Unit,
    onOpenUpdate: (String) -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: (File) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onDismissUpdate: () -> Unit,
    onToggleConnection: () -> Unit,
    onGoToRoutes: () -> Unit,
    onGoToEndpoint: () -> Unit,
    onGoToTraffic: () -> Unit,
    onSettingsChange: (AppSettings) -> Unit = {},
    onGoToDiagnostics: () -> Unit = {},
    onOpenDestinations: () -> Unit = {},
    onRefreshChainNodes: () -> Unit = {},
    onRefreshSubscriptionUsage: () -> Unit = {},
    onLoadChainNodes: () -> Unit = {},
    onSelectChainNode: (String) -> Unit = {},
    onTestChainNodesSelected: (List<String>) -> Unit = {},
    onAutoSelectChainNode: () -> Unit = {},
    speedTest: SpeedTestState = SpeedTestState(),
    onSpeedTest: () -> Unit = {},
    connectModifier: Modifier = Modifier,
    compact: Boolean = false,
    onSwipeToSettings: () -> Unit = {},
) {
    val colors = AetherTheme.colors
    val state = status.stage.toConnectState()
    val configuration = LocalConfiguration.current
    val actualTransportLabel = status.activeTransport
        ?.let { active -> TunnelProtocol.entries.firstOrNull { it.wireName == active }?.label }
        ?: settings.transport.label
    var connectionDetailsDialog by rememberSaveable { mutableStateOf(false) }

    // Measured from the moment the service recorded, not from when this screen
    // first saw it, so rotating the device or returning to a recreated activity
    // does not restart a tunnel that has been up for an hour.
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(status.connectedAtMillis) {
        val since = status.connectedAtMillis
        if (since == null) {
            elapsed = 0
            return@LaunchedEffect
        }
        while (true) {
            elapsed = ((System.currentTimeMillis() - since) / 1000).coerceAtLeast(0)
            delay(1000)
        }
    }

    // How long Automatic has been looking, from the service's clock for the
    // same reason as above.
    var searching by remember { mutableLongStateOf(0L) }
    LaunchedEffect(status.searchStartedAtMillis) {
        val since = status.searchStartedAtMillis
        if (since == null) {
            searching = 0
            return@LaunchedEffect
        }
        while (true) {
            searching = ((System.currentTimeMillis() - since) / 1000).coerceAtLeast(0)
            delay(1000)
        }
    }

    ScreenColumn(fillViewport = true, bottomAlign = true) {
        Column {
        Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ConnecsoConnectionButton(
                state = state,
                modifier = connectModifier,
                diameter = if (compact) 126.dp else 138.dp,
                enabled = status.stage != EngineStage.STOPPING,
                caption = when (status.stage) {
                    EngineStage.IDLE -> stringResource(R.string.tap_to_connect)
                    EngineStage.PREPARING, EngineStage.CONNECTING -> stringResource(R.string.tap_to_cancel)
                    EngineStage.CONNECTED -> stringResource(R.string.tap_to_stop)
                    EngineStage.STOPPING -> stringResource(R.string.stage_stopping)
                    EngineStage.ERROR -> stringResource(R.string.tap_to_retry)
                },
                onClick = onToggleConnection,
            )
        }

        Column(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(when (status.stage) {
                    EngineStage.IDLE -> R.string.home_state_idle
                    EngineStage.PREPARING -> R.string.home_state_preparing
                    EngineStage.CONNECTING -> R.string.home_state_connecting
                    EngineStage.CONNECTED -> R.string.home_state_connected
                    EngineStage.STOPPING -> R.string.home_state_stopping
                    EngineStage.ERROR -> R.string.couldn_t_connect
                }),
                style = AetherTheme.type.RowTitle,
                color = when (state) {
                    ConnectState.LIVE -> colors.signalLive
                    ConnectState.FAILED -> colors.signalFailed
                    else -> colors.text2
                },
            )
            if (status.stage == EngineStage.CONNECTED) {
                OutlineButton(
                    text = stringResource(if (speedTest.running) R.string.speed_test_running else R.string.speed_test),
                    modifier = Modifier.testTag("home-speed-test"),
                    enabled = !speedTest.running,
                    icon = AetherIcons.Pulse,
                    onClick = onSpeedTest,
                )
                when {
                    speedTest.mbps != null && speedTest.seconds != null -> Text(
                        stringResource(R.string.speed_test_result, speedTest.mbps, speedTest.seconds),
                        style = AetherTheme.type.Small,
                        color = colors.text2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    speedTest.error != null -> Text(
                        stringResource(R.string.speed_test_failed, speedTest.error),
                        style = AetherTheme.type.Small,
                        color = colors.signalFailed,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clickable(onClick = onRefreshHotPing)
                        .testTag("home-keepalive-hot-ping"),
                ) {
                    Text(
                        stringResource(R.string.ping),
                        style = AetherTheme.type.Small,
                        color = colors.text2,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag("home-hot-ping-label"),
                    )
                    Text(
                        hotPingMs?.let { "$it ms" } ?: "—",
                        style = AetherTheme.type.Small,
                        color = colors.text2,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 8.dp)
                            .testTag("home-hot-ping-value"),
                    )
                    Icon(
                        AetherIcons.Refresh,
                        contentDescription = stringResource(R.string.refresh_ping),
                        modifier = Modifier.padding(horizontal = 6.dp).size(17.dp),
                        tint = colors.brand,
                    )
                }
            }
            if (status.stage == EngineStage.CONNECTED && status.connectedAtMillis != null) {
                Text(
                    String.format(java.util.Locale.ROOT, "%02d:%02d:%02d",
                        elapsed / 3600, (elapsed % 3600) / 60, elapsed % 60),
                    style = AetherTheme.type.Data, color = colors.text2,
                    modifier = Modifier.testTag("home-connected-for"),
                )
            }
            if (status.path.size > 1) {
                CarrierPathRow(status.path)
            } else if (status.attempts.isNotEmpty() && status.stage != EngineStage.CONNECTED) {
                CarrierPathRow(status.attempts, ordered = false)
            }
            if (status.searchStartedAtMillis != null &&
                status.stage in setOf(EngineStage.PREPARING, EngineStage.CONNECTING)
            ) {
                Text(
                    stringResource(R.string.auto_searching_for,
                        String.format(java.util.Locale.ROOT, "%d:%02d", searching / 60, searching % 60)),
                    style = AetherTheme.type.Small, color = colors.text2,
                )
                Text(stringResource(R.string.auto_patience),
                    style = AetherTheme.type.Small, color = colors.text2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        }
        Column {
        val destinationValue = when {
            chainSelection == "DIRECT" || settings.chain.node == "DIRECT" -> stringResource(R.string.warp_direct_destination)
            !chainSelection.isNullOrBlank() -> chainSelection
            !settings.chain.node.isNullOrBlank() -> settings.chain.node.orEmpty()
            else -> stringResource(R.string.warp_direct_destination)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AetherCard(modifier = if (status.stage == EngineStage.CONNECTED) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
                HomeSelectionRow(
                    title = stringResource(R.string.destination),
                    value = destinationValue,
                    tag = "home-destination",
                    forceStacked = true,
                    enabled = status.stage == EngineStage.CONNECTED,
                    onClick = onOpenDestinations,
                )
            }
            if (status.stage != EngineStage.CONNECTED) {
                AetherCard(modifier = Modifier.weight(1f)) {
                    HomeMethodMenu(
                        settings = settings,
                        status = status,
                        onSettingsChange = onSettingsChange,
                        onGoToRoutes = onGoToRoutes,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        AetherCard(modifier = Modifier
            .clickable(role = Role.Button, onClick = { connectionDetailsDialog = true })
            .testTag("home-connection-details")) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.home_details), style = AetherTheme.type.RowTitle, color = colors.text)
                    Text(
                        stringResource(
                            R.string.home_connection_mode_summary,
                            stringResource(actualTransportLabel),
                            stringResource(if (settings.mode == com.connecso.aether.data.EngineMode.PROXY) R.string.home_mode_proxy else R.string.home_mode_vpn),
                        ),
                        style = AetherTheme.type.Small, color = colors.text2,
                    )
                }
                Icon(AetherIcons.ShieldCheck, null, Modifier.size(22.dp), colors.brand)
            }
        }
        Spacer(Modifier.height(10.dp))
        AetherCard(modifier = Modifier.testTag("home-session"), tvFocusable = true) {
            CardHead(stringResource(R.string.this_session))
            if (!traffic.supported) {
                Text(
                    stringResource(R.string.this_phone_does_not_keep_per_app),
                    style = AetherTheme.type.Small,
                    color = colors.text2,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RateColumn(
                        label = stringResource(R.string.download),
                        rate = formatRate(traffic.downloadPerSecond),
                        total = formatBytes(traffic.received),
                        tint = colors.cyan,
                        modifier = Modifier.weight(1f),
                    )
                    RateColumn(
                        label = stringResource(R.string.upload),
                        rate = formatRate(traffic.uploadPerSecond),
                        total = formatBytes(traffic.sent),
                        tint = colors.brand,
                        modifier = Modifier.weight(1f),
                    )
                }
                Divider()
                FactRow(
                    stringResource(R.string.total_usage),
                    formatBytes((traffic.received + traffic.sent).coerceAtLeast(0)),
                )
            }
        }
        ActivationCodeBar(
            settings = settings,
            connected = status.stage == EngineStage.CONNECTED,
            onSettingsChange = onSettingsChange,
            onRefresh = {
                onRefreshSubscriptionUsage()
                if (status.stage == EngineStage.CONNECTED) onRefreshChainNodes()
            },
        )
        if (connectionDetailsDialog) {
            Dialog(onDismissRequest = { connectionDetailsDialog = false }) {
                AetherCard(Modifier.fillMaxWidth().widthIn(max = 440.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.home_details), Modifier.weight(1f), style = AetherTheme.type.CardTitle, color = colors.text)
                        Text("×", Modifier.clickable { connectionDetailsDialog = false }.padding(8.dp), style = AetherTheme.type.PageTitle, color = colors.text2)
                    }
                    Divider()
                    FactRow(stringResource(R.string.connection_state), stringResource(when (status.stage) {
                        EngineStage.IDLE -> R.string.home_state_idle
                        EngineStage.PREPARING -> R.string.home_state_preparing
                        EngineStage.CONNECTING -> R.string.home_state_connecting
                        EngineStage.CONNECTED -> R.string.home_state_connected
                        EngineStage.STOPPING -> R.string.home_state_stopping
                        EngineStage.ERROR -> R.string.couldn_t_connect
                    }))
                    FactRow(stringResource(R.string.connection_transport), stringResource(actualTransportLabel))
                    FactRow(stringResource(R.string.coverage), stringResource(if (settings.mode == com.connecso.aether.data.EngineMode.PROXY) R.string.home_mode_proxy else R.string.home_mode_vpn))
                    FactRow(stringResource(R.string.carrier), stringResource(settings.carrier.label))
                    FactRow(stringResource(R.string.destination), destinationValue)
                    FactRow(stringResource(R.string.endpoint), status.peer ?: stringResource(R.string.fact_unavailable), mono = true)
                    OutlineButton(
                        text = stringResource(R.string.cancel),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                        onClick = { connectionDetailsDialog = false },
                    )
                }
            }
        }

        val attention = homeAttention(settings, status)
        if (attention != null) {
            if (attention.proxyAddress != null) {
                val context = androidx.compose.ui.platform.LocalContext.current
                ProxyModeNotice(address = attention.proxyAddress, onCopy = {
                    context.getSystemService(android.content.ClipboardManager::class.java)
                        ?.setPrimaryClip(android.content.ClipData.newPlainText("SOCKS5", attention.proxyAddress))
                })
            } else AttentionCard(
                tone = attention.tone,
                title = attention.title,
                body = attention.body,
                actions = attention.actions.map { (label, target) ->
                    label to {
                        when (target) {
                            AttentionTarget.ROUTES -> onGoToRoutes()
                            AttentionTarget.ENDPOINT -> onGoToEndpoint()
                            AttentionTarget.TRAFFIC -> onGoToTraffic()
                            AttentionTarget.LOGS -> onGoToDiagnostics()
                        }
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
        }

        // Only route out of a blocked phone. Reached from the notification
        // too, but a user who opens the app first should not have to find the
        // notification again to undo something the app is doing.
        if (status.message == stringResource(R.string.traffic_is_blocked)) {
            AetherCard {
                CardHead(
                    stringResource(R.string.traffic_is_blocked),
                    stringResource(R.string.nothing_reaches_the_internet_until_you_connect),
                )
                Box(Modifier.padding(11.dp)) {
                    OutlineButton(
                        text = stringResource(R.string.lift_the_block),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lift-block-button"),
                        onClick = onLiftBlock,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (update != null) {
            AetherCard {
                CardHead(
                    stringResource(R.string.version_update_version_is_out, update.version),
                    stringResource(R.string.you_are_on_com_whitedns_connecso_buildconfig, com.connecso.aether.BuildConfig.VERSION_NAME),
                )
                Column(
                    Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Only the whole-device tunnel carries the download, so
                    // everywhere else this stays what it always was: a link to
                    // the release page. The explanation is shown only where it
                    // is true -- an F-Droid build never downloads its own
                    // update, and telling those users to change their coverage
                    // would send them looking for a switch that changes nothing.
                    val ready = updateDownload as? UpdateDownload.Ready
                    val running = updateDownload as? UpdateDownload.Running
                    (updateDownload as? UpdateDownload.Failed)?.let { failed ->
                        Text(
                            text = failed.reason,
                            style = AetherTheme.type.Small,
                            color = colors.signalFailed,
                            modifier = Modifier.testTag("update-failure"),
                        )
                    }
                    when {
                        ready != null -> PrimaryButton(
                            text = stringResource(R.string.install_the_update),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update-install-button"),
                            onClick = { onInstallUpdate(ready.apk) },
                        )

                        running != null -> {
                            Text(
                                text = if (running.total > 0) {
                                    stringResource(
                                        R.string.downloading_update,
                                        formatBytes(running.done),
                                        formatBytes(running.total),
                                    )
                                } else {
                                    stringResource(R.string.preparing_the_download)
                                },
                                style = AetherTheme.type.Small,
                                color = colors.text2,
                                modifier = Modifier.testTag("update-progress"),
                            )
                            OutlineButton(
                                text = stringResource(R.string.cancel_the_download),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update-cancel-button"),
                                onClick = onCancelUpdateDownload,
                            )
                        }

                        canInstallUpdate -> PrimaryButton(
                            text = stringResource(R.string.download_and_install),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update-download-button"),
                            onClick = onDownloadUpdate,
                        )

                        updatesInPlace -> Text(
                            text = stringResource(R.string.update_downloads_whole_device_only),
                            style = AetherTheme.type.Small,
                            color = colors.text2,
                        )
                    }
                    if (running == null) {
                        val open = if (ready == null && canInstallUpdate) {
                            R.string.open_the_download_page_instead
                        } else {
                            R.string.open_the_download_page
                        }
                        val modifier = Modifier.fillMaxWidth().testTag("update-open-button")
                        if (canInstallUpdate || ready != null) {
                            OutlineButton(
                                text = stringResource(open),
                                modifier = modifier,
                                onClick = { onOpenUpdate(update.url) },
                            )
                        } else {
                            PrimaryButton(
                                text = stringResource(open),
                                modifier = modifier,
                                onClick = { onOpenUpdate(update.url) },
                            )
                        }
                        OutlineButton(
                            text = stringResource(R.string.not_now),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update-dismiss-button"),
                            onClick = onDismissUpdate,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        }

    }
}

@Composable
private fun ConnecsoConnectionButton(
    state: ConnectState,
    modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    caption: String,
    onClick: () -> Unit,
) {
    val colors = AetherTheme.colors
    val tint = when (state) {
        ConnectState.LIVE -> Color(0xFF31D393)
        ConnectState.FAILED -> Color(0xFFEF6C71)
        else -> Color(0xFF159FE6)
    }
    val infinite = rememberInfiniteTransition(label = "connection-ring")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "connection-ring-rotation",
    )
    val connectedProgress by animateFloatAsState(
        targetValue = if (state == ConnectState.LIVE) 1f else 0f,
        animationSpec = tween(260),
        label = "connection-ring-connected",
    )
    Box(
        modifier = modifier.size(diameter)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = caption, onClick = onClick)
            .semantics {
                contentDescription = caption
                stateDescription = when (state) {
                    ConnectState.IDLE -> "Disconnected"
                    ConnectState.WORKING -> "Connecting"
                    ConnectState.LIVE -> "Connected"
                    ConnectState.FAILED -> "Connection failed"
                }
            }
            .testTag("connect-orb"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * 0.032f
            val radius = size.minDimension * 0.455f
            drawCircle(tint.copy(alpha = 0.12f), radius, style = Stroke(stroke))
            when (state) {
                ConnectState.WORKING -> rotate(rotation) {
                    drawArc(
                        color = tint,
                        startAngle = -82f,
                        sweepAngle = 106f,
                        useCenter = false,
                        style = Stroke(stroke * 1.25f, cap = StrokeCap.Round),
                    )
                }
                ConnectState.LIVE -> drawArc(
                    color = tint.copy(alpha = 0.92f * connectedProgress),
                    startAngle = -90f,
                    sweepAngle = 360f * connectedProgress,
                    useCenter = false,
                    style = Stroke(stroke * 1.25f, cap = StrokeCap.Round),
                )
                ConnectState.FAILED -> drawArc(
                    color = tint,
                    startAngle = -45f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(stroke * 1.25f, cap = StrokeCap.Round),
                )
                ConnectState.IDLE -> Unit
            }
        }
        Box(
            Modifier.size(diameter * 0.76f).background(colors.ink3, CircleShape)
                .border(1.dp, tint.copy(alpha = if (state == ConnectState.IDLE) 0.18f else 0.30f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AetherIcons.Power,
                contentDescription = caption,
                modifier = Modifier.size(diameter * 0.28f),
                tint = if (state == ConnectState.IDLE) colors.text else tint,
            )
        }
    }
}

@Composable
private fun ActivationCodeBar(
    settings: AppSettings,
    connected: Boolean,
    onSettingsChange: (AppSettings) -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = AetherTheme.colors
    val savedCode = settings.chain.activationCode
    var expanded by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable(savedCode) { mutableStateOf(savedCode) }
    val valid = draft.trim().matches(Regex("[A-Za-z0-9_-]{4,128}"))

    AetherCard(modifier = Modifier.testTag("home-activation-code")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(AetherIcons.Key, null, Modifier.size(18.dp), colors.brand)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.activation_code), style = AetherTheme.type.RowTitle, color = colors.text)
                Text(
                    if (savedCode.isNotBlank()) stringResource(R.string.activation_code_active, savedCode.takeLast(4))
                    else stringResource(R.string.activation_code_no_code),
                    style = AetherTheme.type.Small,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (savedCode.isNotBlank() && connected) {
                IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                    Icon(AetherIcons.Refresh, stringResource(R.string.refresh_destinations), Modifier.size(17.dp), colors.brand)
                }
            }
            OutlineButton(
                text = stringResource(if (savedCode.isBlank()) R.string.activation_code_enter else R.string.activation_code_change),
                modifier = Modifier.testTag("home-activation-code-toggle"),
                onClick = { expanded = !expanded },
            )
        }
        if (expanded) {
            Divider()
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.filterNot(Char::isWhitespace).take(128) },
                    modifier = Modifier.fillMaxWidth().testTag("home-activation-code-field"),
                    placeholder = { Text(stringResource(R.string.enter_activation_code)) },
                    textStyle = AetherTheme.type.Data.copy(color = colors.text),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.ink1,
                        unfocusedContainerColor = colors.ink1,
                    ),
                )
                if (draft.isNotBlank() && !valid) Note(stringResource(R.string.activation_code_invalid))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = stringResource(R.string.activate_code),
                        modifier = Modifier.weight(1f).testTag("home-activation-code-apply"),
                        enabled = valid && draft.trim() != savedCode,
                        onClick = {
                            val updated = runCatching { settings.chain.withActivationCode(draft) }.getOrNull() ?: return@PrimaryButton
                            onSettingsChange(settings.copy(chain = updated))
                            expanded = false
                        },
                    )
                    if (savedCode.isNotBlank()) {
                        OutlineButton(
                            text = stringResource(R.string.activation_code_remove),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSettingsChange(settings.copy(chain = settings.chain.withActivationCode("")))
                                draft = ""
                                expanded = false
                            },
                        )
                    }
                }
                Text(
                    stringResource(R.string.activation_code_description),
                    style = AetherTheme.type.Small,
                    color = colors.text3,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun SubscriptionsScreen(
    settings: AppSettings,
    connected: Boolean,
    usage: SubscriptionUsage?,
    onSettingsChange: (AppSettings) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    ScreenColumn {
        CrumbBar(stringResource(R.string.subscriptions_title), onBack = onBack)
        PageTitle(stringResource(R.string.subscriptions_title), stringResource(R.string.subscriptions_settings_summary))
        ActivationCodeBar(
            settings = settings,
            connected = connected,
            onSettingsChange = onSettingsChange,
            onRefresh = onRefresh,
        )
        SubscriptionUsageCard(
            settings = settings,
            usage = usage,
            onClick = {},
            onRefresh = onRefresh,
        )
        Note(stringResource(R.string.subscriptions_chain_note))
    }
}
@Composable
private fun SubscriptionUsageCard(
    settings: AppSettings,
    usage: SubscriptionUsage?,
    onClick: () -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = AetherTheme.colors
    val sources = settings.chain.sources.filter { it.enabled && it.url.isNotBlank() }
    val chosenSource = settings.chain.preferredSubscription()
    val hasManual = settings.chain.manual.isNotBlank()
    val sourceTitle = when {
        sources.size > 1 -> stringResource(R.string.subscription_and_more, chosenSource?.name ?: sources.first().name, sources.size - 1 + if (hasManual) 1 else 0)
        sources.isNotEmpty() -> chosenSource?.name ?: sources.first().name
        hasManual -> stringResource(R.string.manual_nodes)
        else -> stringResource(R.string.home_no_subscription)
    }
    val shownCode = settings.chain.activationCode.takeIf(String::isNotBlank)
        ?.let { "••••${it.takeLast(4)}" }.orEmpty()
    val usedBytes = usage?.usedBytes
    val used = usedBytes?.let(::formatBytes) ?: "—"
    val remaining = when {
        usage == null -> "—"
        usage.unlimited -> stringResource(R.string.subscription_unlimited)
        usage.remainingBytes != null -> usage.remainingBytes?.let(::formatBytes) ?: "—"
        else -> "—"
    }
    val expiry = when {
        usage?.neverExpires == true -> stringResource(R.string.subscription_no_expiry)
        usage?.expiresAtSeconds != null -> androidx.compose.ui.platform.LocalContext.current.let { context ->
            val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(
                java.util.Date(usage.expiresAtSeconds * 1000L),
            )
            stringResource(R.string.subscription_expires, date)
        }
        else -> null
    }
    AetherCard(modifier = Modifier.clickable(role = Role.Button, onClick = onClick).testTag("home-subscription")) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.total_usage), style = AetherTheme.type.Label, color = colors.text3)
                    Text(used, style = AetherTheme.type.RowTitle, color = colors.text)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.remaining), style = AetherTheme.type.Label, color = colors.text3)
                    Text(remaining, style = AetherTheme.type.RowTitle, color = colors.text)
                }
            }
            val total = usage?.totalBytes?.takeIf { it > 0 }
            if (total != null && usedBytes != null) {
                LinearProgressIndicator(
                    progress = { (usedBytes.toDouble() / total).coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp).height(5.dp).clip(CircleShape),
                    color = colors.brand,
                    trackColor = colors.ink3,
                )
            } else {
                Spacer(Modifier.height(12.dp))
            }
            Text(
                expiry ?: stringResource(R.string.subscription_usage_unavailable),
                style = AetherTheme.type.Label,
                color = colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(AetherIcons.Globe, null, Modifier.size(17.dp), colors.brand)
                Text(
                    stringResource(R.string.subscription_metadata_title),
                    style = AetherTheme.type.RowTitle,
                    color = colors.text,
                    maxLines = 1,
                )
                Text(
                    shownCode.ifBlank { sourceTitle },
                    style = AetherTheme.type.Small,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(30.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onRefresh)
                        .testTag("home-subscription-refresh"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AetherIcons.Refresh, stringResource(R.string.refresh), Modifier.size(18.dp), colors.brand)
                }
            }
        }
    }
}

@Composable
fun DestinationsScreen(
    settings: AppSettings,
    chainState: ChainState,
    selected: String,
    onRefresh: () -> Unit,
    onLoad: () -> Unit,
    onPingFavorites: () -> Unit,
    onSettingsChange: (AppSettings) -> Unit,
    onSelect: (String) -> Unit,
    onPing: (List<String>) -> Unit,
    onAutoSelect: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSwipeToHome: () -> Unit,
) {
    LaunchedEffect(settings.chain.fingerprint()) { onLoad() }

    val colors = AetherTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    var selectedTab by rememberSaveable { mutableStateOf(1) } // Favorites opens first
    var search by rememberSaveable { mutableStateOf("") }
    var expandedCountries by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val hidden = remember(settings.chain.hiddenNodes) { settings.chain.hiddenNodes.toSet() }
    val visibleNodes = remember(chainState.nodes, hidden) { chainState.nodes.filterNot { it.name in hidden } }
    val countryGroups = remember(visibleNodes) {
        visibleNodes.groupBy { nodeCountryCode(it.name) }
            .toSortedMap(compareBy<String?> { it == null }.thenBy { countryDisplayName(it) })
    }
    val filteredGroups = remember(countryGroups, search) {
        if (search.isBlank()) countryGroups else countryGroups.mapNotNull { (code, nodes) ->
            val label = countryDisplayName(code)
            val matching = nodes.filter { it.name.contains(search, ignoreCase = true) }
            when {
                label.contains(search, ignoreCase = true) -> code to nodes
                matching.isNotEmpty() -> code to matching
                else -> null
            }
        }.toMap()
    }
    val favoriteCodes = remember(settings.chain.favoriteCountries) { settings.chain.favoriteCountries.toSet() }
    val favoriteGroups = remember(filteredGroups, favoriteCodes) {
        filteredGroups.filterKeys { it != null && it in favoriteCodes }.entries.map { it.key to it.value }
    }
    val pingableNames = remember(visibleNodes, favoriteGroups, selectedTab) {
        val pageNodes = if (selectedTab == 1) favoriteGroups.flatMap { it.second } else visibleNodes
        pageNodes.filter { it.supported }.map { it.name }.distinct()
    }

    LaunchedEffect(selectedTab, favoriteGroups, chainState.busy) {
        if (selectedTab == 1 && !chainState.busy && favoriteGroups.isNotEmpty()) {
            val favoriteNodes = favoriteGroups.flatMap { it.second }.filter { it.supported }
            val now = System.currentTimeMillis()
            val hasExpiredPing = favoriteNodes.any { node ->
                val checkedAt = node.delayUpdatedAt?.toLongOrNull() ?: return@any true
                now - checkedAt >= 30_000L
            }
            if (favoriteNodes.isNotEmpty() && hasExpiredPing) onPingFavorites()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.destinations_title), style = AetherTheme.type.PageTitle, color = colors.text)
            }
            TextButton(onClick = { onPing(pingableNames) }, enabled = pingableNames.isNotEmpty() && !chainState.busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(AetherIcons.Pulse, null, Modifier.size(16.dp), colors.brand)
                    Text(chainState.testProgress?.let { stringResource(R.string.ping_progress, it.first, it.second) }
                        ?: stringResource(R.string.ping_all))
                }
            }
            TextButton(onClick = onRefresh, enabled = !chainState.busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(AetherIcons.Refresh, null, Modifier.size(17.dp), colors.brand)
                    Text(stringResource(R.string.refresh))
                }
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).testTag("destination-search"),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_country_or_server), style = AetherTheme.type.Small) },
            leadingIcon = { Icon(AetherIcons.Search, null, Modifier.size(20.dp), colors.text2) },
            textStyle = AetherTheme.type.Body.copy(color = colors.text),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.ink2,
                unfocusedContainerColor = colors.ink2,
                focusedIndicatorColor = colors.brand,
                unfocusedIndicatorColor = colors.lineSoft,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(stringResource(R.string.all_countries), stringResource(R.string.favorites_count, favoriteGroups.size))
                .forEachIndexed { index, label ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .clickable { selectedTab = index }.padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(label, style = AetherTheme.type.Small,
                            color = if (selectedTab == index) colors.brand else colors.text2,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(3.dp).background(
                            if (selectedTab == index) colors.brand else Color.Transparent,
                            RoundedCornerShape(2.dp),
                        ))
                    }
                }
        }
        Divider()

        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxWidth().weight(1f),
            transitionSpec = {
                val direction = if (targetState > initialState) {
                    if (isRtl) -1 else 1
                } else {
                    if (isRtl) 1 else -1
                }
                (slideInHorizontally(tween(230)) { width -> direction * width / 4 } + fadeIn(tween(170))) togetherWith
                    (slideOutHorizontally(tween(230)) { width -> -direction * width / 4 } + fadeOut(tween(170)))
            },
            label = "destination-tabs",
        ) { tab ->
        if (landscape) LazyRow(
            modifier = Modifier.fillMaxSize().pointerInput(tab, isRtl) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { change, amount -> drag += amount; change.consume() },
                    onDragEnd = {
                        if (kotlin.math.abs(drag) >= 70.dp.toPx()) {
                            val forward = if (isRtl) drag > 0 else drag < 0
                            val next = tab + if (forward) 1 else -1
                            if (next in 0..1) {
                                selectedTab = next
                            } else if (next > 1) onSwipeToHome()
                        }
                    },
                )
            },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "landscape-destination-actions") {
                Column(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(if (tab == 1) R.string.favorites_count else R.string.all_countries), style = AetherTheme.type.Small, color = colors.brand)
                    AetherCard(Modifier.testTag("destination-auto-select").clickable(enabled = !chainState.busy && pingableNames.isNotEmpty()) { onAutoSelect(tab == 1) }) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(AetherIcons.Globe, null, Modifier.size(25.dp), colors.brand)
                            Column { Text(stringResource(R.string.auto_select), style = AetherTheme.type.RowTitle, color = colors.text); Text(stringResource(R.string.auto_select_detail), style = AetherTheme.type.Small, color = colors.text2) }
                        }
                    }
                    AetherCard(Modifier.testTag("destination-warp-direct").clickable(enabled = !chainState.busy) { onSelect("DIRECT") }) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(AetherIcons.ShieldCheck, null, Modifier.size(25.dp), colors.brand)
                            Column(Modifier.weight(1f)) { Text(stringResource(R.string.warp_direct_destination), style = AetherTheme.type.RowTitle, color = colors.text); Text(stringResource(R.string.home_cloudflare_warp), style = AetherTheme.type.Small, color = colors.text2) }
                            if (selected == "DIRECT") Icon(AetherIcons.Check, null, Modifier.size(18.dp), colors.brand)
                        }
                    }
                    if (visibleNodes.isEmpty() && settings.chain.hasNodes) Text(
                        chainState.error ?: stringResource(if (chainState.busy) R.string.reading_the_node_list else R.string.connect_to_load_your_nodes_the_list),
                        style = AetherTheme.type.Small, color = colors.text2,
                    )
                }
            }
            val landscapeGroups: List<Pair<String?, List<ChainNode>>> = if (tab == 1) {
                favoriteGroups
            } else {
                filteredGroups.entries.map { it.key to it.value }
            }
            val landscapeRegions = landscapeGroups.groupBy { destinationRegion(it.first) }
                .toSortedMap(compareBy { destinationRegionOrder(it) })
            landscapeRegions.forEach { (region, entries) ->
                item(key = "landscape-region-$region") {
                    Column(Modifier.width(330.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DestinationSectionLabel(
                            when (region) {
                                "Asia" -> stringResource(R.string.region_asia)
                                "Europe" -> stringResource(R.string.region_europe)
                                "North America" -> stringResource(R.string.region_north_america)
                                else -> stringResource(R.string.region_other)
                            }, entries.size,
                        )
                        entries.forEach { (code, nodes) ->
                            DestinationCountryCard(
                                code = code.orEmpty(), nodes = nodes, selectedName = selected,
                                favorite = code != null && code in favoriteCodes,
                                expanded = code.orEmpty() in expandedCountries,
                                enabled = true, pingingNames = chainState.testingNodes,
                                onExpand = { expandedCountries = flipExpanded(expandedCountries, code.orEmpty()) },
                                onChoose = { nodes.firstOrNull { it.supported }?.let { onSelect(it.name) } },
                                onToggleFavorite = { code?.let { toggleDestinationFavorite(settings, onSettingsChange, it) } },
                                onPing = onPing, onSelectNode = onSelect,
                            )
                        }
                    }
                }
            }
        } else LazyColumn(
            Modifier.fillMaxSize().pointerInput(tab, isRtl) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { change, amount -> drag += amount; change.consume() },
                    onDragEnd = {
                        if (kotlin.math.abs(drag) >= 70.dp.toPx()) {
                            val forward = if (isRtl) drag > 0 else drag < 0
                            val next = tab + if (forward) 1 else -1
                            when {
                        next in 0..1 -> selectedTab = next
                                next > 1 -> onSwipeToHome()
                            }
                        }
                    },
                    onDragCancel = { drag = 0f },
                )
            },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "destination-auto") {
                AetherCard(Modifier.testTag("destination-auto-select").clickable(enabled = !chainState.busy && pingableNames.isNotEmpty()) { onAutoSelect(tab == 1) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Icon(AetherIcons.Globe, null, Modifier.size(26.dp), colors.brand)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.auto_select), style = AetherTheme.type.RowTitle, color = colors.text)
                            Text(stringResource(R.string.auto_select_detail), style = AetherTheme.type.Small, color = colors.text2)
                        }
                    }
                }
            }
            item(key = "destination-warp") {
                AetherCard(Modifier.testTag("destination-warp-direct")) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp)
                            .clickable(enabled = !chainState.busy) { onSelect("DIRECT") },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Icon(AetherIcons.ShieldCheck, null, Modifier.size(26.dp), colors.brand)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.warp_direct_destination), style = AetherTheme.type.RowTitle, color = colors.text)
                            Text(stringResource(R.string.home_cloudflare_warp), style = AetherTheme.type.Small, color = colors.text2)
                        }
                        if (selected == "DIRECT") Icon(AetherIcons.Check, null, Modifier.size(20.dp), colors.brand)
                    }
                }
            }
            if (tab == 0) {
                if (visibleNodes.isEmpty() && settings.chain.hasNodes) item(key = "destination-empty") {
                    Text(chainState.error ?: stringResource(
                        if (chainState.busy) R.string.reading_the_node_list else R.string.connect_to_load_your_nodes_the_list,
                    ), style = AetherTheme.type.Small, color = colors.text2,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
                }
                val regions = filteredGroups.entries.groupBy { destinationRegion(it.key) }
                    .toSortedMap(compareBy { destinationRegionOrder(it) })
                regions.forEach { (region, entries) ->
                    item(key = "destination-region-$region") {
                        DestinationSectionLabel(
                            when (region) {
                                "Asia" -> stringResource(R.string.region_asia)
                                "Europe" -> stringResource(R.string.region_europe)
                                "North America" -> stringResource(R.string.region_north_america)
                                else -> stringResource(R.string.region_other)
                            }, entries.size,
                        )
                    }
                    entries.forEach { (code, nodes) ->
                        item(key = "destination-country-${code ?: "other"}") {
                            DestinationCountryCard(
                                code = code.orEmpty(), nodes = nodes, selectedName = selected,
                                favorite = code != null && code in favoriteCodes,
                                expanded = code.orEmpty() in expandedCountries,
                                enabled = true, pingingNames = chainState.testingNodes,
                                onExpand = { expandedCountries = flipExpanded(expandedCountries, code.orEmpty()) },
                                onChoose = { nodes.firstOrNull { it.supported }?.let { onSelect(it.name) } },
                                onToggleFavorite = { code?.let { toggleDestinationFavorite(settings, onSettingsChange, it) } },
                                onPing = onPing, onSelectNode = onSelect,
                            )
                        }
                    }
                }
            } else {
                if (favoriteGroups.isEmpty()) item(key = "destination-no-favorites") {
                    Text(stringResource(R.string.no_favorites_yet), style = AetherTheme.type.Small, color = colors.text2,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp))
                }
                favoriteGroups.forEach { (code, nodes) ->
                    item(key = "destination-favorite-${code ?: "other"}") {
                        val country = code.orEmpty()
                        DestinationCountryCard(
                            code = country, nodes = nodes, selectedName = selected, favorite = true,
                            expanded = country in expandedCountries,
                            enabled = true, pingingNames = chainState.testingNodes,
                            onExpand = { expandedCountries = flipExpanded(expandedCountries, country) },
                            onChoose = { nodes.firstOrNull { it.supported }?.let { onSelect(it.name) } },
                            onToggleFavorite = { toggleDestinationFavorite(settings, onSettingsChange, country) },
                            onPing = onPing, onSelectNode = onSelect,
                        )
                    }
                }
            }
        }
        }
    }
}

private fun flipExpanded(current: Set<String>, code: String): Set<String> =
    if (code in current) current - code else current + code

private fun toggleDestinationFavorite(settings: AppSettings, onSettingsChange: (AppSettings) -> Unit, code: String) {
    val current = settings.chain.favoriteCountries
    val next = if (code in current) current - code else current + code
    onSettingsChange(settings.copy(chain = settings.chain.copy(favoriteCountries = next)))
}

@Composable
private fun DestinationSectionLabel(title: String, count: Int) {
    val colors = AetherTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 7.dp, bottom = 1.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(AetherIcons.Globe, null, Modifier.size(18.dp), colors.brand)
        Text(title, style = AetherTheme.type.Small, color = colors.text, modifier = Modifier.weight(1f).padding(start = 8.dp))
        Text(count.toString(), style = AetherTheme.type.Small, color = colors.text2)
    }
}

@Composable
private fun DestinationCountryCard(
    code: String,
    nodes: List<ChainNode>,
    selectedName: String,
    favorite: Boolean,
    expanded: Boolean,
    enabled: Boolean,
    pingingNames: Set<String>,
    onExpand: () -> Unit,
    onChoose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPing: (List<String>) -> Unit,
    onSelectNode: (String) -> Unit,
) {
    val colors = AetherTheme.colors
    val bestDelay = nodes.mapNotNull { it.delay }.minOrNull()
    AetherCard(
        modifier = Modifier.fillMaxWidth().testTag("destination-country-${code.lowercase()}"),
        containerColor = colors.ink2,
        borderColor = colors.lineSoft,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f).clickable(enabled = enabled, onClick = onExpand), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (code.length == 2) countryFlagEmoji(code) else "🌐", style = AetherTheme.type.RowTitle)
                    Text(countryDisplayName(code), style = AetherTheme.type.RowTitle, color = colors.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(stringResource(R.string.server_count, nodes.size), style = AetherTheme.type.Small, color = colors.text2)
            }
            IconButton(
                onClick = { onPing(nodes.filter { it.supported }.map { it.name }) },
                enabled = nodes.any { it.supported && it.name !in pingingNames },
                modifier = Modifier.size(34.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    bestDelay?.let { Text("$it", style = AetherTheme.type.Small, color = destinationPingColor(it, colors)) }
                    Text(if (nodes.any { it.name in pingingNames }) "…" else "⚡", style = AetherTheme.type.RowTitle, color = colors.brand)
                }
            }
            Spacer(Modifier.width(10.dp))
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(if (favorite) AetherIcons.StarFilled else AetherIcons.Star,
                    stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                    Modifier.size(20.dp), if (favorite) colors.brand else colors.text2)
            }
        }
        if (expanded) {
            nodes.forEach { node ->
                Divider()
                DestinationNodeOption(
                    node = node,
                    selected = node.name == selectedName,
                    enabled = node.supported,
                    pinging = node.name in pingingNames,
                    onChoose = { onSelectNode(node.name) },
                    onPing = { onPing(listOf(node.name)) },
                )
            }
        }
    }
}

private fun destinationPingColor(delay: Int, colors: com.connecso.aether.ui.theme.AetherColors): Color = when {
    delay < 200 -> colors.signalLive
    delay < 500 -> colors.signalWorking
    else -> colors.signalFailed
}

private fun destinationRegion(code: String?): String = when (code?.uppercase()) {
    "AF", "AM", "AZ", "BD", "BH", "BN", "BT", "CN", "CY", "GE", "HK", "ID", "IL", "IN", "IQ", "IR", "JO", "JP", "KG", "KH", "KP", "KR", "KW", "KZ", "LA", "LB", "LK", "MM", "MN", "MO", "MV", "MY", "NP", "OM", "PH", "PK", "PS", "QA", "RU", "SA", "SG", "SY", "TH", "TJ", "TM", "TW", "UZ", "VN", "YE" -> "Asia"
    "AL", "AD", "AT", "BA", "BE", "BG", "BY", "CH", "CZ", "DE", "DK", "EE", "ES", "FI", "FR", "GB", "GR", "HR", "HU", "IE", "IS", "IT", "LI", "LT", "LU", "LV", "MC", "MD", "ME", "MK", "MT", "NL", "NO", "PL", "PT", "RO", "RS", "SE", "SI", "SK", "SM", "UA", "VA", "XK" -> "Europe"
    "AG", "AR", "BB", "BO", "BR", "BS", "BZ", "CA", "CL", "CO", "CR", "CU", "DM", "DO", "EC", "GD", "GT", "GY", "HN", "HT", "JM", "KN", "LC", "MX", "NI", "PA", "PE", "PY", "SR", "SV", "TT", "US", "UY", "VC", "VE" -> "North America"
    else -> "Other regions"
}

private fun destinationRegionOrder(region: String): Int = when (region) {
    "Asia" -> 0
    "Europe" -> 1
    "North America" -> 2
    else -> 3
}

@Composable
private fun DestinationDialog(
    settings: AppSettings,
    chainState: ChainState,
    selected: String,
    onRefresh: () -> Unit,
    onLoad: () -> Unit,
    onSelect: (String) -> Unit,
    onPing: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AetherTheme.colors
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val countryGroups = remember(chainState.nodes) {
        chainState.nodes.groupBy { nodeCountryCode(it.name) }
            .toSortedMap(compareBy<String?> { it == null }.thenBy { countryDisplayName(it) })
    }
    Dialog(onDismissRequest = onDismiss) {
        AetherCard(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = (screenHeight * 0.80f).coerceAtMost(650.dp)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(AetherIcons.Globe, null, Modifier.size(24.dp), colors.brand)
                Text(
                    stringResource(R.string.destination),
                    style = AetherTheme.type.CardTitle,
                    color = colors.text,
                    modifier = Modifier.weight(1f),
                )
                val pingableNames = remember(chainState.nodes) {
                    chainState.nodes.filter { it.supported }.map { it.name }
                }
                TextButton(
                    onClick = { onPing(pingableNames) },
                    enabled = pingableNames.isNotEmpty() && !chainState.busy,
                ) {
                    val progress = chainState.testProgress
                    Text(
                        if (progress != null) stringResource(R.string.ping_progress, progress.first, progress.second)
                        else stringResource(R.string.ping_all),
                    )
                }
                if (settings.chain.hasNodes) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !chainState.busy,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(AetherIcons.Refresh, stringResource(R.string.refresh_destinations), Modifier.size(20.dp), colors.brand)
                    }
                }
                Text(
                    "×",
                    style = AetherTheme.type.PageTitle,
                    color = colors.text2,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 5.dp),
                )
            }
            Divider()
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = screenHeight * 0.57f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 7.dp),
            ) {
                item {
                    DestinationOption(
                        title = stringResource(R.string.warp_direct_destination),
                        subtitle = stringResource(R.string.warp_direct_destination_detail),
                        selected = selected == "DIRECT" || (selected.isBlank() && !settings.chain.hasNodes),
                        enabled = !chainState.busy,
                        onChoose = { onSelect("DIRECT") },
                    )
                }
                if (chainState.nodes.isEmpty() && settings.chain.hasNodes) {
                    item {
                        Text(
                            text = chainState.error ?: stringResource(
                                if (chainState.busy) R.string.reading_the_node_list
                                else R.string.connect_to_load_your_nodes_the_list,
                            ),
                            style = AetherTheme.type.Small,
                            color = colors.text2,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 12.dp),
                        )
                    }
                }
                countryGroups.forEach { (countryCode, nodes) ->
                    item(key = "country-${countryCode ?: "other"}") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(countryCode?.let(::countryFlagEmoji) ?: "🌐", style = AetherTheme.type.Data)
                            Text(
                                countryDisplayName(countryCode),
                                style = AetherTheme.type.Small,
                                color = colors.text2,
                            )
                        }
                    }
                    nodes.forEach { node ->
                        item(key = "${countryCode ?: "other"}-${node.name}") {
                            DestinationNodeOption(
                                node = node,
                                selected = selected == node.name,
                                enabled = !chainState.busy && node.supported,
                                pinging = node.name in chainState.testingNodes,
                                onChoose = { onSelect(node.name) },
                                onPing = { onPing(listOf(node.name)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun nodeCountryCode(name: String): String? {
    val iso = java.util.Locale.getISOCountries().toSet()
    val aliases = mapOf(
        "USA" to "US", "UK" to "GB", "UAE" to "AE", "KSA" to "SA",
        "CZECH REPUBLIC" to "CZ", "CZECHIA" to "CZ", "CZECH REP." to "CZ",
        "DEU" to "DE", "AUT" to "AT", "FIN" to "FI", "FRA" to "FR",
        "NLD" to "NL", "SWE" to "SE", "NOR" to "NO", "CHE" to "CH",
        "CAN" to "CA", "AUS" to "AU", "JPN" to "JP", "SGP" to "SG",
    )
    val upperName = name.uppercase(java.util.Locale.ROOT)
    aliases.entries.firstOrNull { (alias, _) ->
        Regex("(?:^|[\\s|_:/-])${Regex.escape(alias)}(?=$|[\\s|_:/-])").containsMatchIn(upperName)
    }?.value?.let { return it }
    val code = Regex("(?:^|[\\s|_:/-])([A-Za-z]{2})(?=$|[\\s|_:/-])")
        .find(name)?.groupValues?.getOrNull(1)?.uppercase(java.util.Locale.ROOT)
    if (code != null && code in iso) return code
    val normalized = name.lowercase(java.util.Locale.ROOT)
    return iso.firstOrNull { country ->
        val label = java.util.Locale("", country).getDisplayCountry(java.util.Locale.ENGLISH).lowercase(java.util.Locale.ROOT)
        label.isNotBlank() && normalized.contains(label)
    }
}

private fun countryDisplayName(code: String?): String = code?.let {
    java.util.Locale("", it).getDisplayCountry(java.util.Locale.getDefault()).ifBlank { it }
} ?: "Other locations"

private fun countryFlagEmoji(code: String): String = code.uppercase(java.util.Locale.ROOT)
    .take(2)
    .map { char -> String(Character.toChars(0x1F1E6 + char.code - 'A'.code)) }
    .joinToString("")

@Composable
private fun DestinationOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onChoose: () -> Unit,
) {
    val colors = AetherTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onChoose)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            if (selected) AetherIcons.Check else AetherIcons.Globe,
            null,
            Modifier.size(24.dp),
            if (selected) colors.brand else colors.text3,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = AetherTheme.type.RowTitle, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = AetherTheme.type.Small, color = colors.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DestinationNodeOption(
    node: ChainNode,
    selected: Boolean,
    enabled: Boolean,
    pinging: Boolean,
    onChoose: () -> Unit,
    onPing: () -> Unit,
) {
    val colors = AetherTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 28.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.weight(1f).clickable(enabled = enabled, onClick = onChoose).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val code = nodeCountryCode(node.name).orEmpty()
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (selected) Icon(AetherIcons.Check, null, Modifier.size(19.dp), colors.brand)
                else Text(countryFlagEmoji(code).ifBlank { "🌐" }, style = AetherTheme.type.RowTitle)
            }
            Column(Modifier.weight(1f)) {
                val flag = countryFlagEmoji(code)
                val visibleName = node.name.removePrefix(flag).trim().ifBlank { node.name }
                Text(visibleName, style = AetherTheme.type.RowTitle, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            Modifier.clickable(enabled = enabled && !pinging, onClick = onPing).padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            node.delay?.let { Text("$it", style = AetherTheme.type.Small, color = destinationPingColor(it, colors)) }
            Text(if (pinging) "…" else "⚡", style = AetherTheme.type.RowTitle, color = colors.brand)
        }
    }
}

private enum class AttentionTarget { ROUTES, ENDPOINT, TRAFFIC, LOGS }

private data class Attention(
    val tone: Color,
    val title: String,
    val body: String,
    val actions: List<Pair<String, AttentionTarget>>,
    val proxyAddress: String? = null,
)

@Composable
private fun homeAttention(settings: AppSettings, status: EngineStatus): Attention? {
    val colors = AetherTheme.colors
    val validationError = settings.endpointValidationError()
    // peerFallback lets the engine discard a pinned address and scan instead.
    // It reports the peer it settled on, so the substitution is visible in the
    // facts -- but silently, which reads as the setting being ignored.
    val pinned = if (settings.endpointMode != EndpointMode.AUTOMATIC) {
        EndpointAddress.normalize(settings.customEndpoint)
    } else {
        null
    }
    val substituted = status.stage == EngineStage.CONNECTED &&
        pinned != null && status.peer != null && status.peer != pinned
    val retrying = status.stage == EngineStage.CONNECTING && status.message.contains("retry")
    return when {
        substituted -> Attention(
            tone = colors.cyan,
            title = stringResource(R.string.connected_to_a_different_endpoint),
            body = stringResource(R.string.fallback_substituted, pinned, status.peer.orEmpty()),
            actions = listOf(stringResource(R.string.endpoint_settings) to AttentionTarget.ENDPOINT),
        )
        // The service retries a failed session forever on a fixed delay. Without
        // saying so, an endless spinner looks the same as normal progress.
        retrying -> Attention(
            tone = colors.signalWorking,
            title = stringResource(R.string.the_engine_keeps_retrying),
            body = stringResource(R.string.home_retrying_help),
            actions = listOf(stringResource(R.string.home_view_logs) to AttentionTarget.LOGS),
        )
        status.stage == EngineStage.ERROR -> Attention(
            tone = colors.signalFailed,
            title = stringResource(R.string.the_last_attempt_failed),
            body = stringResource(R.string.home_error_help),
            actions = listOf(
                stringResource(R.string.home_view_logs) to AttentionTarget.LOGS,
                stringResource(R.string.home_change_method) to AttentionTarget.ROUTES,
            ),
        )
        validationError != null -> Attention(
            tone = colors.signalWorking,
            title = stringResource(R.string.endpoint_address_is_incomplete),
            body = stringResource(validationError),
            actions = listOf(stringResource(R.string.finish_setting_it) to AttentionTarget.ENDPOINT),
        )
        settings.mode == EngineMode.PROXY -> Attention(
            tone = colors.cyan,
            title = stringResource(R.string.proxy_only_apps_are_not_routed_for),
            body = stringResource(R.string.proxy_needs_pointing),
            actions = emptyList(),
            // The wildcard used for LAN binding is not an address a local app can dial.
            proxyAddress = "127.0.0.1:${settings.proxyPort}",
        )
        settings.endpointMode == EndpointMode.CUSTOM_ONLY -> Attention(
            tone = colors.signalWorking,
            title = stringResource(R.string.fallback_is_off),
            body = stringResource(R.string.only_the_address_you_pinned_will_be),
            actions = listOf(stringResource(R.string.change_this) to AttentionTarget.ENDPOINT),
        )
        else -> null
    }
}

/** The local proxy is a supported connection mode, with an address apps can use. */
@Composable
internal fun ProxyModeNotice(address: String, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AetherTheme.colors
    var copied by remember(address) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) { delay(2_000); copied = false }
    }
    AetherCard(modifier.testTag("home-proxy-notice")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(AetherIcons.Proxy, null, Modifier.size(19.dp), colors.brand)
                Text(stringResource(R.string.proxy_only_apps_are_not_routed_for),
                    style = AetherTheme.type.RowTitle, color = colors.text)
            }
            Text(stringResource(R.string.proxy_needs_pointing),
                style = AetherTheme.type.Small, color = colors.text2)
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.ink3)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("SOCKS5", style = AetherTheme.type.Label, color = colors.text2)
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(address, modifier = Modifier.testTag("proxy-listener-address"),
                                style = AetherTheme.type.Data.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr),
                                color = colors.text)
                        }
                    }
                    val interaction = remember { MutableInteractionSource() }
                    val copyShape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.size(48.dp).clip(copyShape)
                            .tvControllerActivation { onCopy(); copied = true }
                            .clickable(interaction, LocalIndication.current, role = Role.Button) { onCopy(); copied = true }
                            .controllerFocus(interaction, copyShape)
                            .testTag("proxy-copy-address"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (copied) AetherIcons.Check else AetherIcons.Copy,
                            stringResource(if (copied) R.string.proxy_address_copied else R.string.copy_proxy_address),
                            Modifier.size(20.dp), if (copied) colors.brand else colors.text2)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- routes ----

@Composable
/**
 * A two-letter code as a country name, in the language of [locale].
 *
 * From the platform, not a table of our own: Android already has every name in
 * every language it supports, and a table here would be one more thing to
 * translate and to let go stale.
 *
 * The locale is passed in rather than read from Locale.getDefault(), which does
 * not recompose when the language changes -- and this app changes its own
 * language from a setting, so the names would keep the language the screen was
 * first drawn in.
 */
private fun countryName(code: String, locale: java.util.Locale): String =
    java.util.Locale.Builder().setRegion(code).build()
        .getDisplayCountry(locale)
        .ifBlank { code.uppercase() }

/** What each carrier is, in the one sentence the card has room for. */
@Composable
private fun carrierDetail(carrier: Carrier): String = when (carrier) {
    Carrier.AETHER -> stringResource(R.string.carrier_aether_detail)
    Carrier.PSIPHON -> stringResource(R.string.carrier_psiphon_detail)
    Carrier.TOR -> stringResource(R.string.carrier_tor_detail)
}

@Composable
fun RoutesScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onGoToEndpoint: () -> Unit,
    onGoToRoutingRules: () -> Unit = {},
    onGoToTraffic: () -> Unit = {},
    onFetchBridges: (String) -> Unit = {},
    bridgesFetching: Boolean = false,
    bridgesMessage: BridgeMessage? = null,
    detectedCountry: String = "",
    psiphonRegions: List<String> = emptyList(),
    endpointModifier: Modifier = Modifier,
    routingRulesModifier: Modifier = Modifier,
) {
    // Held locally so typing is not fought by the settings flow round-tripping
    // through DataStore, and refreshed when something else writes them -- which
    // is what the fetch button does.
    var bridgeText by rememberSaveable(settings.torBridges) { mutableStateOf(settings.torBridges) }
    // Read from the composition so a language change redraws the country names
    // with it, which Locale.getDefault() would not.
    val uiLocale = LocalConfiguration.current.locales[0]
    var bridgeCountry by rememberSaveable(detectedCountry) {
        mutableStateOf(detectedCountry.uppercase())
    }

    ScreenColumn {
        PageTitle(stringResource(R.string.routes_transports_title), stringResource(R.string.routes_transports_description))

        // Keep the Aether route controls together and visible even when the
        // carrier is automatic. These settings are serialized into the native
        // engine config, so hiding them under a manual-carrier branch made the
        // mobile Route & transports page look as if the engine had no advanced
        // route controls at all.
        AetherCard(modifier = Modifier.testTag("routes-transports")) {
            CardHead(
                stringResource(R.string.transport_discovery),
                stringResource(R.string.how_hard_to_search_for_a_route),
            )
            Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel(
                    stringResource(R.string.protocol),
                    Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                TunnelProtocol.entries.forEach { protocol ->
                    OptionRow(
                        code = protocol.wireName.uppercase(),
                        title = stringResource(protocol.label),
                        subtitle = when (protocol) {
                            TunnelProtocol.AUTO -> stringResource(R.string.finds_what_this_network_allows_and_remembers)
                            TunnelProtocol.H3 -> stringResource(R.string.quic_faster_where_udp_gets_through)
                            TunnelProtocol.H2 -> stringResource(R.string.tcp_survives_networks_that_block_udp)
                            TunnelProtocol.WIREGUARD -> stringResource(R.string.udp_with_an_obfuscation_sweep_separate_identity)
                            TunnelProtocol.MASQUE_IN_MASQUE -> stringResource(R.string.two_masque_hops_where_one_is_recognised)
                            TunnelProtocol.WARP_IN_WARP,
                            TunnelProtocol.WIREGUARD_OVER_MASQUE -> stringResource(R.string.nested_tunnel_slower_harder_to_classify)
                        },
                        selected = settings.transport == protocol,
                        tag = "routes-transport-${protocol.wireName}",
                        onClick = { onSettingsChange(settings.copy(transport = protocol)) },
                    )
                }

                Divider()
                SectionLabel(
                    stringResource(R.string.discovery_depth),
                    Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                ScanStrategy.entries.forEach { strategy ->
                    OptionRow(
                        code = null,
                        title = stringResource(strategy.label),
                        subtitle = when (strategy) {
                            ScanStrategy.TURBO -> stringResource(R.string.fastest_fewest_endpoints_tested)
                            ScanStrategy.BALANCED -> stringResource(R.string.default_a_good_result_in_a_few)
                            ScanStrategy.THOROUGH -> stringResource(R.string.tests_more_endpoints_before_choosing)
                            ScanStrategy.STEALTH -> stringResource(R.string.quieter_probing_on_watchful_networks)
                            ScanStrategy.VERIFIED -> stringResource(R.string.scan_verified_description)
                            ScanStrategy.IRONCLAD -> stringResource(R.string.slowest_and_most_stubborn)
                        },
                        selected = settings.scanStrategy == strategy,
                        tag = "routes-discovery-${strategy.wireName}",
                        onClick = { onSettingsChange(settings.copy(scanStrategy = strategy)) },
                    )
                }

                Divider()
                SectionLabel(
                    stringResource(R.string.addresses),
                    Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                SegGroup(
                    options = listOf(true, false),
                    selected = settings.dualStack,
                    label = { enabled ->
                        stringResource(if (enabled) R.string.ipv4_ipv6 else R.string.ipv4_only)
                    },
                    onSelect = { enabled -> onSettingsChange(settings.copy(dualStack = enabled)) },
                    modifier = Modifier.testTag("routes-address-family"),
                )
                Text(
                    stringResource(R.string.turn_off_ipv6_if_a_network_handles),
                    Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                    style = AetherTheme.type.Small,
                    color = AetherTheme.colors.text2,
                )

                Divider()
                MasqueSniControl(settings.tlsOptions.masqueSni, "routes-masque-sni") { value ->
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(masqueSni = value)))
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // These settings already existed in the mobile app, but were scattered
        // across the Tools screen. Keep the route-affecting controls together
        // here so this page is a real counterpart to Windows Routes & transports.
        AetherCard {
            CardHead(
                stringResource(R.string.routes_advanced_title),
                stringResource(R.string.routes_advanced_description),
            )
            Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel(stringResource(R.string.obfuscation), Modifier.padding(start = 4.dp, bottom = 4.dp))
                NOIZE_PROFILES.forEach { (value, title, subtitle) ->
                    OptionRow(
                        code = null,
                        title = stringResource(title),
                        subtitle = stringResource(subtitle),
                        selected = settings.noizeProfile == value,
                        onClick = { onSettingsChange(settings.copy(noizeProfile = value)) },
                    )
                }
            }
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.check_the_connection_works),
                subtitle = stringResource(R.string.sends_one_test_request_after_connecting_leave),
                checked = settings.validationEnabled,
                onCheckedChange = { onSettingsChange(settings.copy(validationEnabled = it)) },
                modifier = Modifier.testTag("routes-validation-switch"),
            )
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.split_the_tls_handshake),
                subtitle = stringResource(R.string.sends_the_first_packet_in_pieces_so),
                checked = settings.fragmentTls,
                onCheckedChange = { onSettingsChange(settings.copy(fragmentTls = it)) },
                modifier = Modifier.testTag("routes-fragment-tls-switch"),
            )
            if (settings.fragmentTls) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TlsFragmentMode.entries.forEach { mode ->
                        CheckRow(stringResource(mode.label), "", settings.tlsOptions.fragmentMode == mode) {
                            onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(fragmentMode = mode)))
                        }
                    }
                    if (settings.tlsOptions.fragmentMode == TlsFragmentMode.CUSTOM) {
                        Text(stringResource(R.string.tls_fragment_size), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                        SettingsPlainField(settings.tlsOptions.fragmentSize, "routes-fragment-size") {
                            onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(fragmentSize = it)))
                        }
                        Text(stringResource(R.string.tls_fragment_delay), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                        SettingsPlainField(settings.tlsOptions.fragmentDelay, "routes-fragment-delay") {
                            onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(fragmentDelay = it)))
                        }
                    }
                    CheckRow(stringResource(R.string.tls_split_sni), "", settings.tlsOptions.splitSni) {
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(splitSni = !settings.tlsOptions.splitSni)))
                    }
                }
            }
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.encrypted_client_hello),
                subtitle = stringResource(R.string.hides_which_site_is_being_reached_only),
                checked = settings.encryptedHello,
                onCheckedChange = { onSettingsChange(settings.copy(encryptedHello = it)) },
                modifier = Modifier.testTag("routes-ech-switch"),
            )
            if (settings.encryptedHello) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckRow(stringResource(R.string.protocol_automatic), "", !settings.tlsOptions.customEch) {
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(customEch = false)))
                    }
                    CheckRow(stringResource(R.string.tls_custom), "", settings.tlsOptions.customEch) {
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(customEch = true)))
                    }
                    if (settings.tlsOptions.customEch) {
                        Text(stringResource(R.string.tls_ech_config), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                        SettingsPlainField(settings.tlsOptions.echConfigList, "routes-ech-config") {
                            onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(echConfigList = it)))
                        }
                    }
                    Text(stringResource(R.string.tls_ech_dns), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                    SettingsPlainField(settings.tlsOptions.echDns, "routes-ech-dns") {
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(echDns = it)))
                    }
                    Text(stringResource(R.string.tls_ech_domain), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                    SettingsPlainField(settings.tlsOptions.echDomain, "routes-ech-domain") {
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(echDomain = it)))
                    }
                }
            }
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.replace_a_refused_identity),
                subtitle = stringResource(R.string.if_cloudflare_stops_accepting_the_saved_identity),
                checked = settings.autoReprovision,
                onCheckedChange = { onSettingsChange(settings.copy(autoReprovision = it)) },
            )
            Divider()
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(stringResource(R.string.tls_advanced_options), style = AetherTheme.type.RowTitle, color = AetherTheme.colors.text)
                Text(stringResource(R.string.tls_ciphers), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.tlsCiphers, "routes-tls-ciphers") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(tlsCiphers = it)))
                }
                Text(stringResource(R.string.tls_key_groups), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsGroups, "routes-tls-groups") {
                    onSettingsChange(settings.copy(tlsGroups = it))
                }
                CheckRow(stringResource(R.string.tls_disable_grease), "", settings.tlsOptions.disableGrease) {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(disableGrease = !settings.tlsOptions.disableGrease)))
                }
                Text(stringResource(R.string.tls_enroll_address), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.enrollAddress, "routes-tls-enroll") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(enrollAddress = it)))
                }
                Text(stringResource(R.string.tls13_ciphers), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.tls13Ciphers, "routes-tls13-ciphers") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(tls13Ciphers = it)))
                }
                Text(stringResource(R.string.tls_key_shares), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.tlsKeyShares, "routes-tls-key-shares") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(tlsKeyShares = it)))
                }
                Text(stringResource(R.string.warp_api_host), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.apiHost, "routes-warp-api-host") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(apiHost = it)))
                }
                Text(stringResource(R.string.warp_api_sni), style = AetherTheme.type.Small, color = AetherTheme.colors.text2)
                SettingsPlainField(settings.tlsOptions.apiSni, "routes-warp-api-sni") {
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(apiSni = it)))
                }
                settings.tlsOptions.validationError(settings.fragmentTls, settings.encryptedHello)?.let { Note(stringResource(it)) }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (!settings.automaticCarrier) {
            AetherCard {
                CardHead(stringResource(R.string.home_multi_hop), stringResource(R.string.carrier_chain_settings_summary))
                Column {
                    Divider()

                    // Two lists rather than one, because the pair is ordered and a
                    // pair written side by side does not say which end is which. The
                    // labels do the work an arrow would: what the network sees, and
                    // what the internet sees.
                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel(
                            stringResource(R.string.carrier_first),
                            Modifier.padding(start = 4.dp, bottom = 4.dp),
                        )
                        Carrier.entries.forEach { carrier ->
                            OptionRow(
                                code = carrier.wireName.take(3).uppercase(),
                                title = stringResource(carrier.label),
                                subtitle = carrierDetail(carrier),
                                selected = settings.carrier == carrier,
                                tag = "carrier-first-${carrier.wireName}",
                                onClick = {
                                    // A carrier chained to itself is a hop to nowhere,
                                    // so taking one for the first position gives up
                                    // the second rather than leaving an impossible pair.
                                    onSettingsChange(
                                        settings.copy(
                                            carrier = carrier,
                                            secondCarrier = settings.secondCarrier?.takeIf { it != carrier },
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    Divider()

                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel(
                            stringResource(R.string.carrier_then),
                            Modifier.padding(start = 4.dp, bottom = 4.dp),
                        )
                        OptionRow(
                            code = null,
                            title = stringResource(R.string.carrier_second_none),
                            subtitle = stringResource(R.string.carrier_second_none_detail),
                            selected = settings.secondCarrier == null,
                            onClick = { onSettingsChange(settings.copy(secondCarrier = null)) },
                        )
                        Carrier.entries.filter { it != settings.carrier }.forEach { carrier ->
                            OptionRow(
                                code = carrier.wireName.take(3).uppercase(),
                                title = stringResource(carrier.label),
                                subtitle = carrierDetail(carrier),
                                selected = settings.secondCarrier == carrier,
                                tag = "carrier-second-${carrier.wireName}",
                                onClick = { onSettingsChange(settings.copy(secondCarrier = carrier)) },
                            )
                        }
                    }

                    // One tap, because trying the other order is the whole point of
                    // offering two. Behind two menus nobody tries it.
                    val second = settings.secondCarrier
                    if (second != null) {
                        OutlineButton(
                            text = stringResource(R.string.carrier_swap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 2.dp),
                            icon = AetherIcons.Traffic,
                            onClick = {
                                onSettingsChange(
                                    settings.copy(carrier = second, secondCarrier = settings.carrier),
                                )
                            },
                        )
                    }

                    // Said here rather than left for the user to discover at connect
                    // time. Everything below this card -- the endpoint, the
                    // protocol, the discovery depth -- describes a search for a
                    // Cloudflare gateway, and a path that never looks for one makes
                    // all of it inert. A screen full of controls that quietly do
                    // nothing is worse than a sentence saying so.
                    //
                    // Padded to the card's own inset. Note adds only 2dp of its own,
                    // which is right inside a column that already has padding and
                    // wrong here, where it is a direct child of the card and the text
                    // would sit on the border.
                    val note = when {
                        settings.carrierPath.none { it.usesEngine } ->
                            stringResource(R.string.carrier_not_engine_note)
                        // Aether behind something else cannot use the transports
                        // that are datagrams, so the protocol control below is not
                        // what this session will run.
                        second?.usesEngine == true -> stringResource(R.string.carrier_chain_h2_note)
                        else -> null
                    }
                    if (note != null) Note(note, Modifier.padding(horizontal = 13.dp))
                    if (second == Carrier.TOR && settings.torBridge == TorBridge.SNOWFLAKE) {
                        Note(
                            stringResource(R.string.carrier_chain_snowflake_note),
                            Modifier.padding(horizontal = 13.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Only under Psiphon, and only once Psiphon has said what it has.
        // Before the first connection there is nothing to list, and a picker
        // showing every country in the world would be offering exits that may
        // not exist.
        // Whichever position Psiphon is in. A control that appears only
        // when a carrier is first is one that vanishes when the user swaps
        // the order, and the exit country still decides where the session
        // leaves from when Psiphon is the last hop.
        // Neither this card nor Tor's below under Automatic, which picks the
        // best exit and walks the bridge modes itself: offering the controls
        // would suggest they decide something they do not.
        if (!settings.automaticCarrier && Carrier.PSIPHON in settings.carrierPath) {
            Spacer(Modifier.height(12.dp))
            AetherCard {
                CardHead(
                    stringResource(R.string.psiphon_region),
                    stringResource(R.string.psiphon_region_subtitle),
                )
                if (psiphonRegions.isEmpty()) {
                    Note(
                        stringResource(R.string.psiphon_region_unknown),
                        Modifier.padding(horizontal = 13.dp),
                    )
                }
                Column(
                    Modifier.padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Best available first and always, even with nothing to
                    // list beside it. It used to live inside the branch that
                    // needed countries, so a phone whose cache was empty --
                    // a fresh install, or a session where Psiphon reported
                    // nothing -- was told in the error message to choose it
                    // and then offered no way to. A country already chosen is
                    // listed too, whether or not Psiphon has named it: it is
                    // what the next attempt will ask for, and a setting the
                    // screen hides is one the user cannot take back.
                    val chosen = settings.psiphonRegion
                    val unlisted = chosen.isNotEmpty() && chosen !in psiphonRegions
                    val offered = listOf("") + psiphonRegions + if (unlisted) listOf(chosen) else emptyList()
                    offered.forEach { region ->
                        OptionRow(
                            code = region.ifEmpty { "ANY" }.uppercase(),
                            title = if (region.isEmpty()) {
                                stringResource(R.string.psiphon_region_best)
                            } else {
                                countryName(region, uiLocale)
                            },
                            subtitle = when {
                                region.isEmpty() -> stringResource(R.string.psiphon_region_best_detail)
                                region == chosen && unlisted ->
                                    stringResource(R.string.psiphon_region_unlisted_detail)
                                else -> stringResource(R.string.psiphon_region_detail)
                            },
                            selected = chosen == region,
                            onClick = {
                                onSettingsChange(settings.copy(psiphonRegion = region))
                            },
                        )
                    }
                }
            }
        }

        // Only under Tor, because it is the only carrier that has this choice:
        // Psiphon picks its own protocols and gives no say in it, and offering
        // a control that belongs to one carrier under all of them is how a
        // screen stops meaning anything.
        if (!settings.automaticCarrier && Carrier.TOR in settings.carrierPath) {
            Spacer(Modifier.height(12.dp))
            AetherCard {
                CardHead(
                    stringResource(R.string.tor_bridge),
                    stringResource(R.string.tor_bridge_subtitle),
                )
                Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TorBridge.entries.forEach { bridge ->
                        OptionRow(
                            code = null,
                            title = stringResource(bridge.label),
                            subtitle = when (bridge) {
                                TorBridge.NONE -> stringResource(R.string.tor_bridge_none_detail)
                                TorBridge.OBFS4 -> stringResource(R.string.tor_bridge_obfs4_detail)
                                TorBridge.SNOWFLAKE -> stringResource(R.string.tor_bridge_snowflake_detail)
                                TorBridge.CUSTOM -> stringResource(R.string.tor_bridge_custom_detail)
                            },
                            selected = settings.torBridge == bridge,
                            onClick = { onSettingsChange(settings.copy(torBridge = bridge)) },
                        )
                    }
                }

                if (settings.torBridge == TorBridge.CUSTOM) {
                    Divider()
                    Column(Modifier.padding(15.dp)) {
                        // What the user has, before what they can do about it.
                        // A button above a field they have not filled in reads
                        // as the only way to fill it, and pasting is the way
                        // that works when the fetch cannot reach anything.
                        Text(
                            TorBridges.summarise(settings.torBridges)
                                ?.let { stringResource(R.string.tor_bridges_have, it) }
                                ?: stringResource(R.string.tor_bridges_none_yet),
                            style = AetherTheme.type.Data,
                            color = AetherTheme.colors.text2,
                        )
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(
                            text = if (bridgesFetching) {
                                stringResource(R.string.tor_bridges_fetching)
                            } else {
                                stringResource(R.string.tor_bridges_fetch)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fetch-bridges-button"),
                            enabled = !bridgesFetching,
                            onClick = { onFetchBridges(bridgeCountry) },
                        )
                        Spacer(Modifier.height(8.dp))
                        // Shown so it can be corrected. The country comes from
                        // the network operator, which is right for somebody at
                        // home and wrong for somebody asking on behalf of a
                        // place they are not -- and Tor answers per country, so
                        // asking as the wrong one gets a correct answer to the
                        // wrong question.
                        OutlinedTextField(
                            value = bridgeCountry,
                            onValueChange = { bridgeCountry = it.take(2).uppercase() },
                            label = { Text(stringResource(R.string.tor_bridges_country)) },
                            singleLine = true,
                            textStyle = AetherTheme.type.Data.copy(color = AetherTheme.colors.text),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bridge-country-field"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = AetherTheme.colors.ink1,
                                unfocusedContainerColor = AetherTheme.colors.ink1,
                            ),
                        )
                        bridgesMessage?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                message.text,
                                style = AetherTheme.type.Data,
                                // Red is for a fault. Tor having no
                                // recommendation for a country is Tor saying
                                // the network needs no help, which is true of
                                // most of the world.
                                color = if (message.isError) {
                                    AetherTheme.colors.signalFailed
                                } else {
                                    AetherTheme.colors.text2
                                },
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = bridgeText,
                            onValueChange = {
                                bridgeText = it
                                onSettingsChange(settings.copy(torBridges = it))
                            },
                            label = { Text(stringResource(R.string.tor_bridges_field)) },
                            placeholder = { Text(stringResource(R.string.tor_bridges_hint)) },
                            textStyle = AetherTheme.type.Data.copy(color = AetherTheme.colors.text),
                            minLines = 3,
                            maxLines = 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tor-bridges-field"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = AetherTheme.colors.ink1,
                                unfocusedContainerColor = AetherTheme.colors.ink1,
                            ),
                        )
                        Spacer(Modifier.height(8.dp))
                        Note(stringResource(R.string.tor_bridges_where))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            RowCard(
                icon = AetherIcons.Pin,
                title = stringResource(R.string.endpoint),
                subtitle = settings.endpointSummary(),
                iconTint = AetherTheme.colors.cyan,
                modifier = endpointModifier.testTag("routes-endpoint"),
                onClick = onGoToEndpoint,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Routes,
                title = stringResource(R.string.routing_rules),
                subtitle = settings.routingSummary(),
                iconTint = AetherTheme.colors.cyan,
                modifier = routingRulesModifier.testTag("routes-routing-rules"),
                onClick = onGoToRoutingRules,
            )
        }

    }
}

// -------------------------------------------------------------- endpoint ----

@Composable
fun EndpointScreen(
    settings: AppSettings,
    status: EngineStatus,
    scannerState: EndpointScannerState,
    onSettingsChange: (AppSettings) -> Unit,
    onScanEndpoints: (AppSettings) -> Unit,
    onTestEndpoint: (AppSettings) -> Unit,
    onResetEndpoint: (AppSettings) -> Unit,
    onCancelEndpointScan: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AetherTheme.colors
    val custom = settings.endpointMode != EndpointMode.AUTOMATIC
    var endpointText by rememberSaveable { mutableStateOf(settings.customEndpoint) }
    var focused by remember { mutableStateOf(false) }
    val endpointInteraction = remember { MutableInteractionSource() }
    LaunchedEffect(settings.customEndpoint) {
        if (!focused && settings.customEndpoint != endpointText) endpointText = settings.customEndpoint
    }
    val normalized = EndpointAddress.normalize(endpointText)
    val engineBusy = status.stage !in setOf(EngineStage.IDLE, EngineStage.ERROR)

    ScreenColumn {
        CrumbBar(stringResource(R.string.routes_endpoint), onBack = onBack)
        PageTitle(stringResource(R.string.where_it_connects_to), stringResource(R.string.leave_this_automatic_unless_someone_gave_you))

        settings.endpointProtocolMismatch()?.let { pinnedFor ->
            // Without this the connect fails with a message about the address,
            // which reads as a bad address rather than the right address for a
            // protocol that is no longer selected.
            AttentionCard(
                tone = colors.signalFailed,
                title = stringResource(R.string.this_address_is_not_for_settings_transport, settings.transport.label),
                body = stringResource(R.string.pinned_for_other_protocol, stringResource(pinnedFor.label)),
                actions = listOf(
                    stringResource(R.string.use_automatic) to {
                        onSettingsChange(
                            settings.withoutPinnedEndpoint(),
                        )
                    },
                ),
            )
            Spacer(Modifier.height(12.dp))
        }

        AetherCard {
            Box(Modifier.padding(11.dp)) {
                SegGroup(
                    options = listOf(false, true),
                    selected = custom,
                    label = { if (it) stringResource(R.string.specific_address) else "Automatic" },
                    onSelect = { wantCustom ->
                        onSettingsChange(
                            settings.copy(
                                endpointMode = if (wantCustom) EndpointMode.CUSTOM_FIRST else EndpointMode.AUTOMATIC,
                            ),
                        )
                    },
                )
            }
            if (custom) {
                Column(Modifier.padding(horizontal = 15.dp)) {
                    SectionLabel(stringResource(R.string.address))
                    Spacer(Modifier.height(7.dp))
                    OutlinedTextField(
                        value = endpointText,
                        onValueChange = { value ->
                            endpointText = value.take(96)
                            onSettingsChange(
                                settings.copy(
                                    customEndpoint = endpointText,
                                    customEndpointProtocol = settings.transport,
                                ),
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvTextFieldSupport(endpointInteraction)
                            .onFocusChanged { focused = it.isFocused }
                            .testTag("custom-endpoint-field"),
                        interactionSource = endpointInteraction,
                        placeholder = { Text("162.159.197.3:443", style = AetherTheme.type.Data, color = colors.text3) },
                        textStyle = AetherTheme.type.Data.copy(color = colors.text),
                        supportingText = {
                            Text(
                                when {
                                    endpointText.isBlank() -> stringResource(R.string.endpoint_example)
                                    normalized != null -> stringResource(R.string.valid_address)
                                    else -> stringResource(R.string.needs_an_ip_and_a_port)
                                },
                                style = AetherTheme.type.Small,
                            )
                        },
                        isError = endpointText.isNotBlank() && normalized == null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = colors.ink1,
                            unfocusedContainerColor = colors.ink1,
                            errorContainerColor = colors.ink1,
                        ),
                    )
                }
                Divider(Modifier.padding(top = 6.dp))
                ToggleSettingRow(
                    title = stringResource(R.string.fall_back_automatically),
                    subtitle = stringResource(R.string.if_this_address_stops_working_search_for),
                    checked = settings.endpointMode == EndpointMode.CUSTOM_FIRST,
                    onCheckedChange = {
                        onSettingsChange(
                            settings.copy(
                                endpointMode = if (it) EndpointMode.CUSTOM_FIRST else EndpointMode.CUSTOM_ONLY,
                            ),
                        )
                    },
                    modifier = Modifier.testTag("endpoint-fallback-switch"),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlineButton(
                text = if (scannerState.operation == EndpointOperation.TESTING) stringResource(R.string.testing_ellipsis) else stringResource(R.string.test_this_one),
                modifier = Modifier.weight(1f),
                enabled = custom && normalized != null && scannerState.operation == null && !engineBusy,
                onClick = { onTestEndpoint(settings.copy(customEndpoint = endpointText)) },
            )
            PrimaryButton(
                text = when (scannerState.operation) {
                    EndpointOperation.SCANNING -> stringResource(R.string.stop)
                    EndpointOperation.CANCELLING -> stringResource(R.string.stopping_ellipsis)
                    else -> stringResource(R.string.find_endpoints)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("scan-endpoints-button"),
                enabled = (scannerState.operation == null && !engineBusy) ||
                    scannerState.operation == EndpointOperation.SCANNING,
                onClick = {
                    if (scannerState.operation == EndpointOperation.SCANNING) {
                        onCancelEndpointScan()
                    } else {
                        onScanEndpoints(settings)
                    }
                },
            )
        }

        // Separate from "Find endpoints" above, which searches while leaving a
        // pinned address in place. This drops the pin first, so a phone that
        // keeps returning to an address that no longer answers has a way out
        // that does not involve clearing the field by hand and knowing to.
        Spacer(Modifier.height(9.dp))
        OutlineButton(
            text = stringResource(R.string.forget_and_search_again),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset-endpoint-button"),
            enabled = scannerState.operation == null && !engineBusy,
            onClick = {
                endpointText = ""
                onResetEndpoint(settings)
            },
        )

        Spacer(Modifier.height(12.dp))
        AetherCard {
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                SectionLabel(stringResource(R.string.endpoints_that_worked))
                Spacer(Modifier.height(4.dp))
                Text(
                    scannerState.error
                        ?: scannerState.message
                        ?: stringResource(R.string.not_searched_yet),
                    style = AetherTheme.type.Data,
                    color = if (scannerState.error != null) colors.signalFailed else colors.text2,
                )
                scannerState.discovery?.let { progress ->
                    Spacer(Modifier.height(8.dp))
                    if (scannerState.operation != null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.brand)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        stringResource(R.string.scan_progress_counts, progress.completed, progress.total, progress.elapsedSeconds),
                        style = AetherTheme.type.Small, color = colors.text3,
                    )
                    progress.profile?.let { profile ->
                        Text(
                            stringResource(R.string.scan_profile_details, stringResource(profile.transport.label),
                                stringResource(if (profile.fragmentTls) R.string.scan_on else R.string.scan_off),
                                stringResource(if (profile.encryptedHello) R.string.scan_on else R.string.scan_off)),
                            style = AetherTheme.type.Small, color = colors.text3,
                        )
                    }
                    if (progress.diagnostics.isNotEmpty() || progress.failureSummary.isNotBlank()) {
                        var details by rememberSaveable { mutableStateOf(false) }
                        Spacer(Modifier.height(8.dp))
                        OutlineButton(text = stringResource(R.string.scan_details), onClick = { details = !details })
                        if (details) {
                            if (progress.failureSummary.isNotBlank()) Text(
                                progress.failureSummary, style = AetherTheme.type.Small, color = colors.text3,
                            )
                            progress.diagnostics.forEach { diagnostic ->
                                Text(diagnostic, style = AetherTheme.type.Small, color = colors.text3)
                            }
                        }
                    }
                }
            }
            scannerState.results.forEach { result ->
                Divider()
                val selected = custom && normalized == result.peer &&
                    (result.profile == null || result.profile == EndpointProbeProfile.from(settings))
                val interaction = remember(result.peer, result.profile) { MutableInteractionSource() }
                val shape = RoundedCornerShape(14.dp)
                val selectResult = {
                    endpointText = result.peer
                    onSettingsChange(
                        result.applyTo(settings),
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (selected) colors.brand.copy(alpha = 0.08f) else Color.Transparent)
                        .tvControllerActivation(onClick = { if (scannerState.operation == null) selectResult() })
                        .clickable(interaction, LocalIndication.current, enabled = scannerState.operation == null, onClick = selectResult)
                        .controllerFocus(interaction, shape)
                        .testTag("endpoint-result-${result.peer}-${result.profile?.transport?.wireName}")
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            result.peer,
                            style = AetherTheme.type.Data,
                            color = if (selected) colors.brand else colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource((result.profile?.transport ?: settings.transport.probedAs).label),
                            style = AetherTheme.type.Small,
                            color = colors.text3,
                        )
                        Text(
                            when {
                                result.successfulChecks > 0 -> stringResource(R.string.scan_stable,
                                    result.successfulChecks, result.attemptedChecks, result.jitterMillis)
                                result.attemptedChecks > 0 -> stringResource(R.string.scan_handshake_only)
                                else -> stringResource(R.string.scan_pending_check)
                            },
                            style = AetherTheme.type.Small,
                            color = if (result.successfulChecks > 0) colors.brand else colors.text3,
                        )
                        result.profile?.let { profile ->
                            if (profile.fragmentTls || profile.encryptedHello) Text(
                                stringResource(R.string.scan_profile_details, profile.fragmentMode.wireName,
                                    stringResource(if (profile.fragmentTls) R.string.scan_on else R.string.scan_off),
                                    stringResource(if (profile.encryptedHello) R.string.scan_on else R.string.scan_off)),
                                style = AetherTheme.type.Small, color = colors.text3,
                            )
                        }
                    }
                    Text(stringResource(R.string.result_rttmillis_ms, result.rttMillis), style = AetherTheme.type.Data, color = colors.brand)
                }
            }
        }
        Note(
            stringResource(R.string.scan_help),
        )
        if (settings.transport in listOf(TunnelProtocol.MASQUE_IN_MASQUE, TunnelProtocol.WARP_IN_WARP, TunnelProtocol.WIREGUARD_OVER_MASQUE)) {
            Note(stringResource(R.string.scan_nested_note))
        }
    }
}

// --------------------------------------------------------------- traffic ----

@Composable
fun TrafficScreen(
    settings: AppSettings,
    status: EngineStatus,
    onBack: () -> Unit,
    onSettingsChange: (AppSettings) -> Unit,
    onGoToEndpoint: () -> Unit = {},
    onGoToRoutingRules: () -> Unit = {},
) {
    var upstreamText by remember(settings.upstreamProxy) { mutableStateOf(settings.upstreamProxy) }
    var dnsText by remember(settings.dnsServers) { mutableStateOf(settings.dnsServers) }
    val colors = AetherTheme.colors

    ScreenColumn {
        CrumbBar(stringResource(R.string.settings_traffic_dns), onBack = onBack)
        PageTitle(stringResource(R.string.settings_traffic_dns), stringResource(R.string.settings_traffic_dns_summary))
        AetherCard {
            RowCard(
                AetherIcons.Radar,
                stringResource(R.string.home_scan_endpoints),
                stringResource(R.string.home_scan_endpoints_summary),
                modifier = Modifier.testTag("tools-endpoint"),
                onClick = onGoToEndpoint,
            )
            Divider()
            RowCard(
                AetherIcons.Routes,
                stringResource(R.string.routing_rules),
                settings.routingSummary(),
                modifier = Modifier.testTag("tools-routing-rules"),
                onClick = onGoToRoutingRules,
            )
        }
        Spacer(Modifier.height(12.dp))

        AetherCard {
            CardHead(stringResource(R.string.dns_inside_the_tunnel), stringResource(R.string.comma_separated_leave_empty_for_the_engine))
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                PlainField(
                    value = dnsText,
                    tag = "dns-servers-field",
                    onValueChange = { entered ->
                        dnsText = entered
                        onSettingsChange(settings.copy(dnsServers = entered))
                    },
                )
            }
            Divider()
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                Text(stringResource(R.string.dial_out_through_a_proxy), style = AetherTheme.type.RowTitle, color = colors.text)
                Text(stringResource(R.string.send_everything_the_tunnel_dials_through_a), style = AetherTheme.type.Small, color = colors.text2)
                Spacer(Modifier.height(9.dp))
                PlainField(
                    value = upstreamText,
                    tag = "upstream-proxy-field",
                    onValueChange = { entered ->
                        upstreamText = entered
                        onSettingsChange(settings.copy(upstreamProxy = entered))
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        AetherCard {
            CardHead(stringResource(R.string.traffic_protection), stringResource(R.string.traffic_protection_summary))
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                Text(stringResource(R.string.wireguard_keepalive), style = AetherTheme.type.RowTitle, color = colors.text)
                Text(stringResource(R.string.seconds_between_the_packets_that_hold_the), style = AetherTheme.type.Small, color = colors.text2)
                Spacer(Modifier.height(9.dp))
                SegGroup(
                    options = listOf(5, 15, 25),
                    selected = settings.wgKeepalive,
                    label = { stringResource(R.string.it_s, it) },
                    onSelect = { onSettingsChange(settings.copy(wgKeepalive = it)) },
                )
            }
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.block_traffic_if_the_tunnel_fails),
                subtitle = stringResource(R.string.when_every_retry_is_spent_hold_a),
                checked = settings.killSwitch,
                onCheckedChange = { onSettingsChange(settings.copy(killSwitch = it)) },
                modifier = Modifier.testTag("kill-switch"),
            )
            if (settings.killSwitch) {
                Divider()
                ToggleSettingRow(
                    title = stringResource(R.string.keep_blocking_after_you_disconnect),
                    subtitle = stringResource(R.string.nothing_reaches_the_internet_between_sessions_un),
                    checked = settings.strictKillSwitch,
                    onCheckedChange = { onSettingsChange(settings.copy(strictKillSwitch = it)) },
                    modifier = Modifier.testTag("strict-kill-switch"),
                )
            }
        }
    }
}
/** The three the engine's `from_profile` actually distinguishes. */
// The wire name the engine wants, then the two resource ids the row shows.
// Built once at class-load, so it holds ids rather than resolved text.
private val NOIZE_PROFILES = listOf(
    Triple("firewall", R.string.noize_firewall, R.string.default_padding_tuned_for_ordinary_filtering),
    Triple("gfw", R.string.noize_aggressive, R.string.heavier_padding_for_networks_that_inspect_closel),
    Triple("none", R.string.noize_off, R.string.no_obfuscation_faster_but_easier_to_block),
)

/**
 * One credential row for LAN sharing.
 *
 * Not password-masked. The user is reading this back to type it into another
 * machine, and a field of dots would have to be revealed to be useful -- the
 * threat here is somebody on the network, not somebody holding the phone.
 */
@Composable
private fun LanCredentialField(
    label: String,
    value: String,
    tag: String,
    numeric: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    OutlinedTextField(
        value = value,
        // Whitespace is dropped as it is typed rather than trimmed on save: a
        // trailing space in a password is invisible on screen and rejected by
        // the engine, which looks like the password itself being wrong.
        onValueChange = { entered ->
            onValueChange(if (numeric) entered.filter(Char::isDigit) else entered.filterNot(Char::isWhitespace))
        },
        modifier = Modifier
            .fillMaxWidth()
            .tvTextFieldSupport(interaction)
            .testTag(tag),
        interactionSource = interaction,
        textStyle = AetherTheme.type.Data.copy(color = colors.text),
        label = { Text(label, style = AetherTheme.type.Small) },
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.ink1,
            unfocusedContainerColor = colors.ink1,
            errorContainerColor = colors.ink1,
        ),
    )
}

/**
 * One direction of the live traffic readout.
 *
 * Rate above total, because the rate is what changes and the eye goes to the
 * top of a column. Both use tabular figures so the numbers do not jitter
 * sideways as they tick.
 */
@Composable
private fun RateColumn(
    label: String,
    rate: String,
    total: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val colors = AetherTheme.colors
    // Centred inside its half rather than left-aligned. Two left-aligned
    // columns put both readings in the left two thirds of the card and leave
    // the right third empty, which reads as a layout that has come apart.
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SectionLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(
            rate,
            style = AetherTheme.type.DataLarge.copy(
                textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
            ),
            color = tint,
            // One line, always. Two columns share the width, and a rate that
            // wrapped would push the total below the card's own edge.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            total,
            style = AetherTheme.type.Small.copy(
                textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
            ),
            color = colors.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Keep typing synchronous while DataStore acknowledges earlier saves asynchronously. */
@Composable
internal fun SettingsPlainField(
    value: String,
    tag: String,
    onValueChange: (String) -> Unit,
) {
    var text by rememberSaveable(tag) { mutableStateOf(value) }
    var editing by remember { mutableStateOf(false) }
    // An acknowledgement can contain a prefix of what is now being typed.
    // Accept external changes when idle without replacing an active edit.
    LaunchedEffect(value, editing) {
        if (!editing) text = value
    }
    PlainField(text, tag, Modifier.onFocusChanged { editing = it.isFocused }) { entered ->
        text = entered
        onValueChange(entered)
    }
}

/**
 * A single-line text field bound to a caller-held value.
 *
 * The caller keeps the text: settings are saved through DataStore, which is a
 * round trip, and a field bound straight to that is rewritten with the previous
 * value between keystrokes and cannot be typed into.
 */
@Composable
private fun PlainField(
    value: String,
    tag: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .tvTextFieldSupport(interaction)
            .testTag(tag),
        interactionSource = interaction,
        textStyle = AetherTheme.type.Data.copy(color = colors.text),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.ink1,
            unfocusedContainerColor = colors.ink1,
            errorContainerColor = colors.ink1,
        ),
    )
}

/**
 * Which destinations bypass the tunnel, and which are refused outright.
 *
 * Two free-text lists rather than a row editor. The engine's grammar is richer
 * than a row of dropdowns would expose -- suffixes, keywords, regular
 * expressions, CIDR blocks and port ranges -- and a list is also something a
 * user can paste, share and keep, which a table of rows is not.
 */
@Composable
fun RoutingRulesScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val colors = AetherTheme.colors
    var blockText by remember(settings.routeBlock) { mutableStateOf(settings.routeBlock) }
    var directText by remember(settings.routeDirect) { mutableStateOf(settings.routeDirect) }

    ScreenColumn {
        CrumbBar(stringResource(R.string.routes_rules), onBack = onBack)
        PageTitle(
            stringResource(R.string.routing_rules),
            stringResource(R.string.everything_not_named_here_goes_through_the),
        )

        if (!settings.routeSniff) {
            AetherCard {
                CardHead(
                    stringResource(R.string.domain_rules_will_not_match),
                    stringResource(R.string.this_app_is_always_a_tun_front),
                )
                Spacer(Modifier.height(11.dp))
            }
            Spacer(Modifier.height(12.dp))
        }

        AetherCard {
            ToggleSettingRow(
                title = stringResource(R.string.match_rules_on_domain_names),
                subtitle = stringResource(R.string.reads_the_name_from_a_connection_s),
                checked = settings.routeSniff,
                onCheckedChange = { onSettingsChange(settings.copy(routeSniff = it)) },
                modifier = Modifier.testTag("routing-rules-sniff"),
            )
        }
        Spacer(Modifier.height(12.dp))

        AetherCard {
            CardHead(
                stringResource(R.string.never_connect),
                stringResource(R.string.refused_before_anything_is_dialled_one_rule),
            )
            Box(Modifier.padding(11.dp)) {
                RuleField(
                    value = blockText,
                    tag = "route-block-field",
                    placeholder = stringResource(R.string.ads_example_com_nkeyword_tracker_nport_25),
                    onValueChange = { entered ->
                        blockText = entered
                        onSettingsChange(settings.copy(routeBlock = entered))
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(
                stringResource(R.string.skip_the_tunnel),
                stringResource(R.string.reached_with_this_device_s_real_address),
            )
            Box(Modifier.padding(11.dp)) {
                RuleField(
                    value = directText,
                    tag = "route-direct-field",
                    placeholder = stringResource(R.string.bank_example_ir_nprivate_ncidr_10_0),
                    onValueChange = { entered ->
                        directText = entered
                        onSettingsChange(settings.copy(routeDirect = entered))
                    },
                )
            }
        }

        Note(
            stringResource(R.string.a_plain_name_matches_it_and_everything),
        )

        if (settings.routeDirect.isNotBlank()) {
            Text(
                stringResource(R.string.anything_under_skip_the_tunnel_leaves_with),
                style = AetherTheme.type.Small,
                color = colors.signalWorking,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
            )
        }
    }
}

/** A multi-line rule list. Monospaced, because these are patterns, not prose. */
@Composable
private fun RuleField(
    value: String,
    tag: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 108.dp)
            .tvTextFieldSupport(interaction)
            .testTag(tag),
        interactionSource = interaction,
        textStyle = AetherTheme.type.Data.copy(color = colors.text),
        placeholder = {
            Text(placeholder, style = AetherTheme.type.Data, color = colors.text3)
        },
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.ink1,
            unfocusedContainerColor = colors.ink1,
            errorContainerColor = colors.ink1,
        ),
    )
}

// -------------------------------------------------------------- settings ----

/**
 * Which language the app speaks.
 *
 * Each option is written in its own language rather than translated into the
 * current one. Someone who has landed in a language they cannot read needs a
 * way back out, and "Persian" is no help to a reader who does not read English
 * -- but the word in Persian is.
 *
 * Changing this rebuilds the screen. Resources are resolved when an activity is
 * created, so nothing already drawn can change language in place.
 */
@Composable
private fun LanguageSetting(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Column {
        CardHead(stringResource(R.string.language), stringResource(R.string.the_app_s_language_whatever_your_phone))
        Box(Modifier.padding(11.dp)) {
            SegGroup(
                options = AppLanguage.entries,
                selected = selected,
                label = { language ->
                    when (language) {
                        AppLanguage.SYSTEM -> "System"
                        AppLanguage.ENGLISH -> "English"
                        AppLanguage.PERSIAN -> "فارسی"
                    }
                },
                onSelect = onSelect,
            )
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    batteryExempt: Boolean,
    onRequestBatteryExemption: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onAddTile: () -> Unit,
    onAddWidget: () -> Unit,
    onGoToDiagnostics: () -> Unit,
    onGoToAbout: () -> Unit,
    onGoToLicenses: () -> Unit = {},
    onGoToIdentity: () -> Unit,
    onGoToLanSharing: () -> Unit = {},
    onGoToSubscriptions: () -> Unit = {},
    onGoToRoutingRules: () -> Unit = {},
    onGoToRoutes: () -> Unit = {},
    onGoToEndpoint: () -> Unit = {},
    onGoToTraffic: () -> Unit = {},
    onGoToConnectionMethods: () -> Unit = {},
    isTelevision: Boolean = false,
    identityModifier: Modifier = Modifier,
    diagnosticsModifier: Modifier = Modifier,
    aboutModifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    ScreenColumn {
        CrumbBar(stringResource(R.string.settings), onBack = onBack)
        PageTitle(stringResource(R.string.settings), stringResource(R.string.the_app_itself_nothing_here_changes_how))

        AetherCard {
            CardHead(stringResource(R.string.appearance), stringResource(R.string.system_follows_your_phone_s_light_or))
            Box(Modifier.padding(11.dp)) {
                SegGroup(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    label = { stringResource(it.label) },
                    onSelect = { onSettingsChange(settings.copy(themeMode = it)) },
                )
            }
            Divider()
            LanguageSetting(
                selected = settings.language,
                onSelect = { onSettingsChange(settings.copy(language = it)) },
            )
        }

        AetherCard {
            CardHead(stringResource(R.string.settings_connectivity), stringResource(R.string.settings_connectivity_summary))
            RowCard(
                icon = AetherIcons.Sliders,
                title = stringResource(R.string.settings_connection_methods),
                subtitle = stringResource(R.string.settings_connection_methods_summary),
                onClick = onGoToConnectionMethods,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Routes,
                title = stringResource(R.string.routes_transports_title),
                subtitle = stringResource(R.string.settings_advanced_transports_summary),
                modifier = Modifier.testTag("settings-routes-transports"),
                onClick = onGoToRoutes,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Radar,
                title = stringResource(R.string.settings_endpoints),
                subtitle = stringResource(R.string.settings_endpoints_summary),
                onClick = onGoToEndpoint,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Traffic,
                title = stringResource(R.string.settings_traffic_dns),
                subtitle = stringResource(R.string.settings_traffic_dns_summary),
                onClick = onGoToTraffic,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Routes,
                title = stringResource(R.string.routing_rules),
                subtitle = stringResource(R.string.routing_rules_settings_summary),
                onClick = onGoToRoutingRules,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Globe,
                title = stringResource(R.string.lan_sharing_title),
                subtitle = stringResource(R.string.lan_sharing_settings_summary),
                onClick = onGoToLanSharing,
            )
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(stringResource(R.string.subscriptions_title), stringResource(R.string.subscriptions_settings_summary))
            RowCard(
                icon = AetherIcons.Globe,
                title = stringResource(R.string.subscriptions_title),
                subtitle = stringResource(R.string.subscriptions_settings_summary),
                onClick = onGoToSubscriptions,
            )
        }

        // Only where the platform can ask. Before Android 13 the tile is still
        // there, but the user has to find it in the shade's own edit screen.
        if (!isTelevision && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(12.dp))
            AetherCard {
                SettingRow(
                    title = stringResource(R.string.add_a_quick_settings_tile),
                    subtitle = stringResource(R.string.connect_and_disconnect_from_the_notification_sha),
                ) {
                    OutlineButton(
                        text = stringResource(R.string.add),
                        modifier = Modifier.testTag("add-tile-button"),
                        onClick = onAddTile,
                    )
                }
            }
        }

        // The same offer for people who do not use the shade. Asking to pin is
        // only possible where the launcher supports it, which is why the button
        // is drawn either way and the answer is a message rather than a missing
        // control -- a launcher that cannot pin still shows the widget in its
        // own picker.
        if (!isTelevision) {
            Spacer(Modifier.height(12.dp))
            AetherCard {
                SettingRow(
                    title = stringResource(R.string.add_a_home_screen_widget),
                    subtitle = stringResource(R.string.connect_and_disconnect_from_the_home_screen),
                ) {
                    OutlineButton(
                        text = stringResource(R.string.add),
                        modifier = Modifier.testTag("add-widget-button"),
                        onClick = onAddWidget,
                    )
                }
            }
        }

        // Doze and OEM battery managers drop the tunnel with the screen off.
        // Only offered when it is actually needed, and dropped for good once
        // the user says they have dealt with it -- on a phone that ignores the
        // request there is no platform answer left to wait for.
        if (!batteryExempt && !settings.batteryNoticeDismissed) {
            Spacer(Modifier.height(12.dp))
            AetherCard {
                if (settings.batteryRequestIgnored) {
                    // The dialog was opened and changed nothing, so repeating
                    // it is the one thing already known not to work here.
                    CardHead(
                        stringResource(R.string.set_this_in_your_phone_s_settings),
                        stringResource(R.string.this_phone_keeps_its_own_battery_rules),
                    )
                    Column(
                        Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrimaryButton(
                            text = stringResource(R.string.open_app_settings),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("battery-app-settings-button"),
                            onClick = onOpenAppSettings,
                        )
                        OutlineButton(
                            text = stringResource(R.string.i_ve_done_this),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("battery-dismiss-button"),
                            onClick = {
                                onSettingsChange(settings.copy(batteryNoticeDismissed = true))
                            },
                        )
                    }
                } else {
                    CardHead(
                        stringResource(R.string.keep_running_in_the_background),
                        stringResource(R.string.android_is_allowed_to_suspend_connecso_while),
                    )
                    Box(Modifier.padding(11.dp)) {
                        PrimaryButton(
                            text = stringResource(R.string.allow_background_running),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("battery-exemption-button"),
                            onClick = onRequestBatteryExemption,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            RowCard(
                icon = AetherIcons.Key,
                title = stringResource(R.string.identity_access),
                subtitle = stringResource(R.string.the_device_identity_this_app_was_issued),
                modifier = identityModifier.testTag("settings-identity"),
                onClick = onGoToIdentity,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Pulse,
                title = stringResource(R.string.diagnostics_logs),
                subtitle = stringResource(R.string.see_what_happened_and_send_a_report),
                modifier = diagnosticsModifier.testTag("settings-diagnostics"),
                onClick = onGoToDiagnostics,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Info,
                title = stringResource(R.string.about_connecso),
                subtitle = stringResource(R.string.version_and_engine_details),
                modifier = aboutModifier.testTag("settings-about"),
                onClick = onGoToAbout,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Info,
                title = stringResource(R.string.open_source_licenses),
                subtitle = stringResource(R.string.open_source_licenses_summary),
                onClick = onGoToLicenses,
            )
        }

        Spacer(Modifier.height(20.dp))
        CommunityFooter()
    }
}

@Composable
fun ConnectionMethodsScreen(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    ScreenColumn {
        CrumbBar(stringResource(R.string.settings_connection_methods), onBack = onBack)
        PageTitle(
            stringResource(R.string.settings_connection_methods),
            stringResource(R.string.settings_connection_methods_summary),
        )
        AetherCard {
            CardHead(stringResource(R.string.carrier), stringResource(R.string.settings_connection_methods_summary))
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                MethodChoices(settings, onSettingsChange)
            }
            Divider()
            CardHead(stringResource(R.string.routes_transports_title), stringResource(R.string.how_hard_to_search_for_a_route))
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                TunnelProtocol.entries.forEach { protocol ->
                    OptionRow(
                        code = protocol.wireName.uppercase(),
                        title = stringResource(protocol.label),
                        subtitle = stringResource(when (protocol) {
                            TunnelProtocol.AUTO -> R.string.finds_what_this_network_allows_and_remembers
                            TunnelProtocol.H3 -> R.string.quic_faster_where_udp_gets_through
                            TunnelProtocol.H2 -> R.string.tcp_survives_networks_that_block_udp
                            TunnelProtocol.WIREGUARD -> R.string.udp_with_an_obfuscation_sweep_separate_identity
                            TunnelProtocol.MASQUE_IN_MASQUE -> R.string.two_masque_hops_where_one_is_recognised
                            else -> R.string.nested_tunnel_slower_harder_to_classify
                        }),
                        selected = settings.transport == protocol,
                        onClick = { onSettingsChange(settings.copy(transport = protocol)) },
                    )
                }
                Divider()
                SectionLabel(stringResource(R.string.discovery_depth))
                ScanStrategy.entries.forEach { strategy ->
                    OptionRow(
                        code = null,
                        title = stringResource(strategy.label),
                        subtitle = stringResource(when (strategy) {
                            ScanStrategy.TURBO -> R.string.fastest_fewest_endpoints_tested
                            ScanStrategy.BALANCED -> R.string.default_a_good_result_in_a_few
                            ScanStrategy.THOROUGH -> R.string.tests_more_endpoints_before_choosing
                            ScanStrategy.STEALTH -> R.string.quieter_probing_on_watchful_networks
                            ScanStrategy.VERIFIED -> R.string.scan_verified_description
                            ScanStrategy.IRONCLAD -> R.string.slowest_and_most_stubborn
                        }),
                        selected = settings.scanStrategy == strategy,
                        onClick = { onSettingsChange(settings.copy(scanStrategy = strategy)) },
                    )
                }
                SegGroup(
                    options = listOf(true, false),
                    selected = settings.dualStack,
                    label = { stringResource(if (it) R.string.ipv4_ipv6 else R.string.ipv4_only) },
                    onSelect = { onSettingsChange(settings.copy(dualStack = it)) },
                )
            }
            Divider()
            Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp)) {
                MasqueSniControl(settings.tlsOptions.masqueSni, "connection-method-masque-sni") { value ->
                    onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(masqueSni = value)))
                }
            }
        }
    }
}

@Composable
fun LanSharingScreen(
    settings: AppSettings,
    engineStatus: EngineStatus,
    onSettingsChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val colors = AetherTheme.colors
    var localIp by remember { mutableStateOf(LocalAddress.onLocalNetwork().orEmpty()) }
    var usernameDraft by remember(settings.lanUsername) { mutableStateOf(settings.lanUsername) }
    var passwordDraft by remember(settings.lanPassword) { mutableStateOf(settings.lanPassword) }
    var portDraft by remember(settings.lanPort) { mutableStateOf(settings.lanPort.toString()) }
    var qrProtocol by rememberSaveable { mutableStateOf<String?>(null) }
    val credentialsReady = settings.lanUsername.isNotBlank() && settings.lanPassword.isNotBlank()
    val credentialsHalfFilled = settings.lanUsername.isBlank() != settings.lanPassword.isBlank()
    val sharingConfigReady = !credentialsHalfFilled
    val isRunning = settings.lanSharing && sharingConfigReady && engineStatus.stage == EngineStage.CONNECTED
    val address = localIp.ifBlank { stringResource(R.string.lan_ip_unavailable) }
    val port = settings.lanPort.coerceIn(1_024, 65_535)
    val endpoint = if (localIp.isBlank()) "" else "$localIp:$port"
    fun proxyUri(scheme: String): String =
        if (localIp.isBlank() || !sharingConfigReady) "" else buildString {
            append(scheme).append("://")
            if (credentialsReady) {
                append(android.net.Uri.encode(settings.lanUsername))
                append(':').append(android.net.Uri.encode(settings.lanPassword)).append('@')
            }
            append(localIp).append(':').append(port)
            append("#Connecso-LAN")
        }
    val socksUri = proxyUri("socks")

    ScreenColumn {
        CrumbBar(stringResource(R.string.lan_sharing_title), onBack = onBack)
        PageTitle(stringResource(R.string.lan_sharing_title), stringResource(R.string.lan_sharing_description))

        AetherCard {
            ToggleSettingRow(
                title = stringResource(R.string.allow_connections_from_lan),
                subtitle = stringResource(if (isRunning) R.string.lan_status_running else R.string.lan_status_stopped),
                checked = settings.lanSharing,
                onCheckedChange = { enabled -> onSettingsChange(settings.copy(lanSharing = enabled)) },
                modifier = Modifier.testTag("lan-sharing-toggle"),
            )
            Divider()
            SettingRow(
                title = stringResource(R.string.lan_runtime_status),
                subtitle = stringResource(
                    when {
                        !settings.lanSharing -> R.string.lan_status_disabled
                        !sharingConfigReady -> R.string.lan_half_filled
                        engineStatus.stage != EngineStage.CONNECTED -> R.string.lan_status_engine_required
                        else -> R.string.lan_status_running
                    },
                ),
            ) {
                Text(if (isRunning) "●" else "○", color = if (isRunning) colors.signalLive else colors.text2)
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(stringResource(R.string.lan_connection_details), stringResource(R.string.lan_mixed_proxy_notice))
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LanValueRow(stringResource(R.string.lan_local_address), "$address:$port")
                LanValueRow(stringResource(R.string.lan_protocol), "HTTP + SOCKS5")
                LanValueRow(stringResource(R.string.lan_access), stringResource(if (credentialsReady) R.string.lan_authenticated else R.string.lan_no_authentication))
                LanCredentialField(
                    label = stringResource(R.string.lan_port),
                    value = portDraft,
                    tag = "lan-sharing-port",
                    numeric = true,
                    onValueChange = { portDraft = it.take(5) },
                )
                val parsedPort = portDraft.toIntOrNull()
                if (parsedPort == null || parsedPort !in 1_024..65_535) {
                    Text(stringResource(R.string.lan_port_range), style = AetherTheme.type.Small, color = colors.signalFailed)
                }
                LanCredentialField(
                    label = stringResource(R.string.lan_username),
                    value = usernameDraft,
                    tag = "lan-sharing-username",
                    onValueChange = { usernameDraft = it },
                )
                LanCredentialField(
                    label = stringResource(R.string.lan_password),
                    value = passwordDraft,
                    tag = "lan-sharing-password",
                    onValueChange = { passwordDraft = it },
                )
                OutlineButton(
                    text = stringResource(R.string.lan_save_credentials),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (parsedPort != null && parsedPort in 1_024..65_535) {
                            onSettingsChange(settings.copy(
                                lanPort = parsedPort,
                                lanUsername = usernameDraft,
                                lanPassword = passwordDraft,
                            ))
                        }
                    },
                )
                OutlineButton(
                    text = stringResource(R.string.lan_refresh_address),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { localIp = LocalAddress.onLocalNetwork().orEmpty() },
                )
                if (endpoint.isNotBlank() && sharingConfigReady) {
                    LanValueRow(stringResource(R.string.lan_http_proxy_link), endpoint)
                    LanValueRow(stringResource(R.string.lan_socks5_proxy_link), socksUri)
                    Text(stringResource(if (credentialsReady) R.string.lan_http_manual_auth_setup else R.string.lan_http_manual_setup), style = AetherTheme.type.Small, color = colors.text2)
                    val qrBitmap = remember(socksUri) {
                        runCatching {
                            val hints = mapOf(
                                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                                EncodeHintType.MARGIN to 2,
                                EncodeHintType.CHARACTER_SET to "UTF-8",
                            )
                            val matrix = QRCodeWriter().encode(socksUri, BarcodeFormat.QR_CODE, 900, 900, hints)
                            android.graphics.Bitmap.createBitmap(matrix.width, matrix.height, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
                                for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                                }
                            }
                        }.getOrNull()
                    }
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.lan_connection_qr),
                            modifier = Modifier.align(Alignment.CenterHorizontally).size(208.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).clickable { qrProtocol = "socks5" }.padding(5.dp),
                        )
                    } else {
                        Text(stringResource(R.string.lan_qr_too_large), color = colors.signalFailed, style = AetherTheme.type.Body)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton(
                            text = stringResource(R.string.lan_copy_socks5_link),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Connecso SOCKS5", socksUri))
                            },
                        )
                        OutlineButton(
                            text = stringResource(R.string.lan_share_profile),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val profile = """Connecso LAN Proxy
Address: $endpoint
Protocols: HTTP Proxy, SOCKS5
${if (credentialsReady) "Username: ${settings.lanUsername}\nPassword: ${settings.lanPassword}" else "Authentication: none"}
HTTP: enter the address and port${if (credentialsReady) ", then the credentials" else ""} manually.
SOCKS5: $socksUri"""
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, profile)
                                }
                                context.startActivity(android.content.Intent.createChooser(intent, context.getString(R.string.lan_share_profile)))
                            },
                        )
                    }
                }
            }
        }

        settings.lanSharingNotice()?.let { notice ->
            Spacer(Modifier.height(12.dp))
            AetherCard {
                Text(
                    stringResource(notice.text),
                    modifier = Modifier.padding(15.dp),
                    color = if (notice.level == LanNoticeLevel.PROBLEM) colors.signalFailed else colors.signalWorking,
                    style = AetherTheme.type.Body,
                )
            }
        }
    }

    qrProtocol?.let { protocol ->
        LanQrDialog(
            protocol = protocol,
            payload = socksUri,
            onCopy = {
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Connecso SOCKS5", socksUri))
            },
            onDismiss = { qrProtocol = null },
        )
    }
}

@Composable
private fun LanQrDialog(
    protocol: String,
    payload: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AetherTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        AetherCard {
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.lan_connection_qr), style = AetherTheme.type.CardTitle, color = colors.text)
                Text(protocol.uppercase(), style = AetherTheme.type.RowTitle, color = colors.cyan)
                val qrBitmap = remember(payload) {
                    runCatching {
                        val hints = mapOf(
                            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                            EncodeHintType.MARGIN to 2,
                            EncodeHintType.CHARACTER_SET to "UTF-8",
                        )
                        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 900, 900, hints)
                        android.graphics.Bitmap.createBitmap(matrix.width, matrix.height, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
                            for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                            }
                        }
                    }.getOrNull()
                }
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.lan_connection_qr),
                        modifier = Modifier.size(260.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(5.dp),
                    )
                } else {
                    Text(stringResource(R.string.lan_qr_too_large), color = colors.signalFailed, style = AetherTheme.type.Body)
                }
                Text(
                    stringResource(R.string.lan_scan_socks),
                    style = AetherTheme.type.Small,
                    color = colors.text2,
                )
                OutlineButton(text = stringResource(R.string.lan_copy_proxy_link), modifier = Modifier.fillMaxWidth(), onClick = onCopy)
                OutlineButton(text = stringResource(R.string.close), modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }
}
@Composable
private fun LanValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = AetherTheme.type.Body, color = AetherTheme.colors.text2)
        Text(value, style = AetherTheme.type.Data, color = AetherTheme.colors.text, maxLines = 1)
    }
}

/**
 * Closes the settings list rather than sitting in it as one more row: this is
 * where to go for help or news, not a preference to change.
 */
@Composable
private fun CommunityFooter() {
    val colors = AetherTheme.colors
    val uriHandler = LocalUriHandler.current
    val interaction = remember { MutableInteractionSource() }
    var unavailable by rememberSaveable { mutableStateOf(false) }
    val openCommunity = {
        unavailable = runCatching { uriHandler.openUri("https://t.me/ConnecsoProjects") }.isFailure
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.cyan.copy(alpha = 0.10f))
                .border(1.dp, colors.cyan.copy(alpha = 0.34f), CircleShape)
                .tvControllerActivation(onClick = openCommunity)
                .clickable(interaction, LocalIndication.current, onClick = openCommunity)
                .controllerFocus(interaction, CircleShape)
                .testTag("telegram-link")
                .padding(start = 16.dp, end = 20.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(AetherIcons.Telegram, null, Modifier.size(19.dp), colors.cyan)
            Text(stringResource(R.string.join_us_on_telegram), style = AetherTheme.type.RowTitle, color = colors.cyan)
        }
        if (unavailable) {
            Text(
                stringResource(R.string.no_app_on_this_device_can_open),
                style = AetherTheme.type.Small,
                color = colors.signalFailed,
                modifier = Modifier.padding(top = 8.dp).testTag("telegram-unavailable"),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.t_me_connecso_projects),
            style = AetherTheme.type.Data.copy(fontSize = 12.5f.sp),
            color = colors.text3,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.news_releases_and_help),
            style = AetherTheme.type.Small,
            color = colors.text3,
        )
        Spacer(Modifier.height(18.dp))
        Icon(AetherIcons.Globe, null, Modifier.size(22.dp), colors.text3.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.connecso_com_whitedns_connecso_buildconf, com.connecso.aether.BuildConfig.VERSION_NAME),
            style = AetherTheme.type.Small.copy(fontSize = 12.sp),
            color = colors.text3,
        )
    }
}

@Composable
fun IdentityScreen(
    settings: AppSettings,
    message: IdentityMessage? = null,
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = AetherTheme.colors
    ScreenColumn {
        CrumbBar(stringResource(R.string.settings_identity), onBack = onBack)
        PageTitle(
            stringResource(R.string.identity_access),
            stringResource(R.string.connecso_issues_this_device_its_own_identity),
        )
        AetherCard {
            FactRow(stringResource(R.string.fact_identity), stringResource(R.string.generated_on_first_connect))
            Divider()
            FactRow(stringResource(R.string.private_key), stringResource(R.string.app_private_storage))
            Divider()
            FactRow(stringResource(R.string.leaves_this_device), stringResource(R.string.only_if_you_save_a_backup))
            Divider()
            FactRow(stringResource(R.string.organisation_team), stringResource(R.string.not_configured))
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(
                stringResource(R.string.back_up_your_identity),
                stringResource(R.string.uninstalling_deletes_it_and_a_new_one),
            )
            Divider()
            RowCard(
                icon = AetherIcons.Send,
                title = stringResource(R.string.save_a_backup),
                subtitle = stringResource(R.string.write_this_device_s_identity_to_a),
                iconTint = colors.cyan,
                trailing = false,
                onClick = onExport,
            )
            Divider()
            RowCard(
                icon = AetherIcons.Key,
                title = stringResource(R.string.restore_from_a_backup),
                subtitle = stringResource(R.string.use_an_identity_saved_from_this_or),
                iconTint = colors.brand,
                trailing = false,
                onClick = onImport,
            )
        }

        if (message != null) {
            Spacer(Modifier.height(12.dp))
            AttentionCard(
                tone = if (message.isError) colors.signalFailed else colors.brand,
                title = if (message.isError) stringResource(R.string.that_did_not_work) else stringResource(R.string.done),
                body = message.text,
            )
        }

        Note(
            stringResource(R.string.cloudflare_limits_how_many_identities_one_networ),
        )
        Note(
            stringResource(R.string.treat_the_file_like_a_password_anyone),
        )
    }
}

@Composable
fun AboutScreen(
    nativeVersion: String?,
    settings: AppSettings,
    connected: Boolean,
    update: UpdateChecker.Available?,
    updateCheckState: UpdateCheckUiState,
    onCheckUpdates: () -> Unit,
    onSettingsChange: (AppSettings) -> Unit,
    onOpenUpdate: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = AetherTheme.colors
    ScreenColumn {
        CrumbBar(stringResource(R.string.settings_about), onBack = onBack)
        PageTitle(stringResource(R.string.about_connecso))
        AetherCard {
            FactRow(
                stringResource(R.string.app_version),
                "${com.connecso.aether.BuildConfig.VERSION_NAME} (${com.connecso.aether.BuildConfig.VERSION_CODE})",
                mono = true,
            )
            Divider()
            FactRow(stringResource(R.string.fact_engine), nativeVersion ?: stringResource(R.string.fact_unavailable), mono = true)
            Divider()
            FactRow(stringResource(R.string.fact_package), com.connecso.aether.BuildConfig.APPLICATION_ID, mono = true)
        }
        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(
                stringResource(R.string.updates),
                stringResource(R.string.about_updates_description),
            )
            Divider()
            CheckRow(
                title = stringResource(R.string.automatically_check_for_updates),
                subtitle = stringResource(R.string.about_updates_connection_note),
                checked = settings.automaticUpdateChecks,
                onCheckedChange = { onSettingsChange(settings.copy(automaticUpdateChecks = it)) },
            )
            Divider()
            val statusText = when (updateCheckState) {
                UpdateCheckUiState.CHECKING -> stringResource(R.string.update_checking)
                UpdateCheckUiState.UPDATE_AVAILABLE -> stringResource(R.string.update_available_version, update?.version.orEmpty())
                UpdateCheckUiState.UP_TO_DATE -> stringResource(R.string.update_up_to_date)
                UpdateCheckUiState.FAILED -> stringResource(R.string.update_check_failed)
                UpdateCheckUiState.IDLE -> stringResource(R.string.update_check_idle)
            }
            Text(
                statusText,
                style = AetherTheme.type.Small,
                color = if (updateCheckState == UpdateCheckUiState.FAILED) colors.signalFailed else colors.text2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
            )
            PrimaryButton(
                text = if (update != null) stringResource(R.string.view_update, update.version)
                    else stringResource(if (updateCheckState == UpdateCheckUiState.CHECKING) R.string.update_checking else R.string.check_for_updates_now),
                icon = AetherIcons.Refresh,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                enabled = update != null || updateCheckState != UpdateCheckUiState.CHECKING,
                onClick = { if (update != null) onOpenUpdate(update.url) else onCheckUpdates() },
            )
        }
    }
}

// ----------------------------------------------------------- diagnostics ----

enum class LogDetail(@StringRes val label: Int) {
    BASIC(R.string.detail_basic),
    VERBOSE(R.string.detail_verbose),
}

@Composable
fun DiagnosticsScreen(
    settings: AppSettings,
    status: EngineStatus,
    nativeVersion: String?,
    entries: List<LogEntry>,
    onBack: (() -> Unit)?,
    onShare: (String) -> Unit,
    onCopy: (String) -> Unit,
    onClear: () -> Unit,
) {
    val colors = AetherTheme.colors
    var detail by rememberSaveable { mutableStateOf(LogDetail.BASIC) }
    var includeDevice by rememberSaveable { mutableStateOf(true) }
    var includeEvents by rememberSaveable { mutableStateOf(true) }
    var includeSettings by rememberSaveable { mutableStateOf(false) }
    var redact by rememberSaveable { mutableStateOf(true) }

    val shown = remember(entries, detail) {
        if (detail == LogDetail.VERBOSE) entries else entries.filter { it.level != LogLevel.DEBUG }
    }
    val report = remember(shown, includeDevice, includeEvents, includeSettings, redact, nativeVersion) {
        buildReport(settings, nativeVersion, shown, includeDevice, includeEvents, includeSettings, redact)
    }

    ScreenColumn {
        if (onBack != null) CrumbBar(stringResource(R.string.home_logs_title), onBack = onBack)
        PageTitle(stringResource(R.string.home_logs_title), stringResource(R.string.if_something_is_broken_send_this_to))

        AetherCard {
            CardHead(stringResource(R.string.detail_level), stringResource(R.string.turn_verbose_on_reproduce_the_problem_then))
            Box(Modifier.padding(11.dp)) {
                SegGroup(
                    options = LogDetail.entries,
                    selected = detail,
                    label = { stringResource(it.label) },
                    onSelect = { detail = it },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                SectionLabel(stringResource(R.string.activity))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.shown_size_events, shown.size), style = AetherTheme.type.Data, color = colors.text2)
            }
            if (shown.isEmpty()) {
                Divider()
                Text(
                    stringResource(R.string.nothing_recorded_yet_connect_once_and_the),
                    style = AetherTheme.type.Small,
                    color = colors.text3,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                )
            }
            Column(
                Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                shown.takeLast(60).forEach { entry ->
                    Divider()
                    Column(Modifier.padding(horizontal = 15.dp, vertical = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(entry.formattedTime(), style = AetherTheme.type.LogLine, color = colors.text3)
                            Text(
                                entry.level.name,
                                style = AetherTheme.type.LogLine.copy(fontWeight = FontWeight.Medium),
                                color = when (entry.level) {
                                    LogLevel.ERROR -> colors.signalFailed
                                    LogLevel.WARN -> colors.signalWorking
                                    LogLevel.INFO -> colors.brand
                                    LogLevel.DEBUG -> colors.text3
                                },
                            )
                            Text(entry.tag, style = AetherTheme.type.LogLine, color = colors.cyan)
                        }
                        Text(entry.message, style = AetherTheme.type.LogLine, color = colors.text2)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AetherCard {
            CardHead(stringResource(R.string.send_to_the_developer), stringResource(R.string.nothing_leaves_your_phone_until_you_tap))
            Spacer(Modifier.height(6.dp))
            CheckRow(stringResource(R.string.app_and_engine_version), stringResource(R.string.always_included_a_report_without_it_cannot), true, null)
            Divider()
            CheckRow(stringResource(R.string.phone_model_and_android_version), deviceLine(), includeDevice) { includeDevice = it }
            Divider()
            CheckRow(stringResource(R.string.connection_log), stringResource(R.string.the_events_listed_above), includeEvents) { includeEvents = it }
            Divider()
            CheckRow(stringResource(R.string.your_settings), stringResource(R.string.profile_transport_coverage_and_port), includeSettings) { includeSettings = it }
            Divider()
            ToggleSettingRow(
                title = stringResource(R.string.hide_ip_addresses),
                subtitle = stringResource(R.string.replaces_them_with_placeholders_most_problems_ca),
                checked = redact,
                onCheckedChange = { redact = it },
                modifier = Modifier.testTag("redact-switch"),
            )
            Divider()
            Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                SectionLabel(stringResource(R.string.exactly_what_will_be_sent))
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.ink1)
                        .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(report, style = AetherTheme.type.LogLine, color = colors.text2)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlineButton(
                text = stringResource(R.string.copy),
                icon = AetherIcons.Copy,
                modifier = Modifier.weight(1f),
                onClick = { onCopy(report) },
            )
            PrimaryButton(
                text = stringResource(R.string.open_bug_report),
                icon = AetherIcons.Send,
                modifier = Modifier
                    .weight(1f)
                    .testTag("send-report-button"),
                onClick = { onShare(report) },
            )
        }

        Spacer(Modifier.height(12.dp))
        OutlineButton(text = stringResource(R.string.clear_log), modifier = Modifier.fillMaxWidth(), onClick = onClear)
        Note(stringResource(R.string.reports_are_only_used_to_fix_problems))
    }
}

@Composable
private fun CheckRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .tvControllerActivation { onCheckedChange(!checked) }
                        .toggleable(
                            value = checked,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Checkbox,
                            onValueChange = onCheckedChange,
                        )
                        .controllerFocus(interaction, shape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 15.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) colors.brand else Color.Transparent)
                .border(
                    1.8.dp,
                    if (checked) colors.brand else colors.line,
                    RoundedCornerShape(6.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(AetherIcons.Check, null, Modifier.size(12.dp), colors.onBrand)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = AetherTheme.type.RowTitle,
                color = if (onCheckedChange == null) colors.text2 else colors.text,
            )
            Text(subtitle, style = AetherTheme.type.Small, color = colors.text2)
        }
    }
}

private fun deviceLine(): String = "${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}"

private val IPV4 = Regex("""\b\d{1,3}(\.\d{1,3}){3}\b(:\d+)?""")
private val IPV6 = Regex("""\[[0-9a-fA-F:]+](:\d+)?""")

private fun redactAddresses(line: String): String =
    IPV6.replace(IPV4.replace(line, "0.0.0.0:port"), "[ipv6]:port")

private fun buildReport(
    settings: AppSettings,
    nativeVersion: String?,
    entries: List<LogEntry>,
    includeDevice: Boolean,
    includeEvents: Boolean,
    includeSettings: Boolean,
    redact: Boolean,
): String = buildString {
    appendLine("app ${com.connecso.aether.BuildConfig.VERSION_NAME} (${com.connecso.aether.BuildConfig.VERSION_CODE})")
    appendLine("engine ${nativeVersion ?: "unavailable"}")
    if (includeDevice) appendLine("device ${deviceLine()}")
    if (includeSettings) {
        appendLine(
            "settings profile=${settings.activeProfile().name.lowercase()} transport=${settings.transport.wireName} " +
                "scan=${settings.scanStrategy.wireName} coverage=${settings.mode.wireName} " +
                "noize=${settings.noizeProfile} bind=${settings.proxyBindLabel()} lanAuth=${settings.lanCredentialsUsable()} dualStack=${settings.dualStack}",
        )
    }
    if (includeEvents) {
        appendLine()
        entries.takeLast(120).forEach { entry ->
            val line = "${entry.formattedTime()} ${entry.level} ${entry.tag} ${entry.message}"
            appendLine(if (redact) redactAddresses(line) else line)
        }
    }
    if (redact) {
        appendLine()
        append("# IP addresses replaced")
    }
}

