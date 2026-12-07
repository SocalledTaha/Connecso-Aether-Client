package com.connecso.aether.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.connecso.aether.R
import com.connecso.aether.data.AppSettings
import com.connecso.aether.data.Carrier
import com.connecso.aether.data.ScanStrategy
import com.connecso.aether.data.TunnelProtocol
import com.connecso.aether.service.EngineStage
import com.connecso.aether.service.EngineStatus
import com.connecso.aether.service.TrafficSample
import com.connecso.aether.service.formatRate
import com.connecso.aether.ui.theme.AetherTheme

@Composable
internal fun AppSettings.methodSummary(): String = when {
    automaticCarrier -> stringResource(R.string.carrier_automatic)
    secondCarrier != null -> stringResource(
        R.string.home_method_pair, stringResource(carrier.label), stringResource(secondCarrier.label),
    )
    carrier == Carrier.AETHER && transport.endpointFamily == com.connecso.aether.data.EndpointFamily.WARP ->
        stringResource(R.string.home_method_pair, stringResource(carrier.label), stringResource(transport.label))
    carrier == Carrier.AETHER -> stringResource(R.string.home_method_pair, stringResource(carrier.label), stringResource(R.string.protocol_masque_h2))
    else -> stringResource(carrier.label)
}

@Composable
internal fun HomeMethodMenu(
    settings: AppSettings,
    status: EngineStatus,
    onSettingsChange: (AppSettings) -> Unit,
    onGoToRoutes: () -> Unit,
) {
    val editable = status.stage == EngineStage.IDLE || status.stage == EngineStage.ERROR
    val colors = AetherTheme.colors
    val television = LocalTvMode.current
    var chooseMethod by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(editable) { if (!editable) chooseMethod = false }
    Box {
        HomeSelectionRow(
            stringResource(R.string.home_method), settings.methodSummary(),
            "home-method", editable, forceStacked = true, onClick = {
                if (television) onGoToRoutes() else chooseMethod = true
            },
        )
        DropdownMenu(
            expanded = chooseMethod && editable,
            onDismissRequest = { chooseMethod = false },
            modifier = Modifier.widthIn(min = 300.dp, max = 420.dp).heightIn(max = 680.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = colors.ink2,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, colors.lineSoft),
        ) {
            Text(
                stringResource(R.string.home_method),
                style = AetherTheme.type.CardTitle,
                color = colors.text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            AetherCard {
                CardHead(stringResource(R.string.profile), stringResource(R.string.describes_your_network_connecso_picks_the_re))
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ConnectionProfile.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            pair.forEach { profile ->
                                ChoiceCard(
                                    icon = profile.icon,
                                    name = stringResource(profile.label),
                                    description = stringResource(profile.description),
                                    tag = profile.tag?.let { stringResource(it) },
                                    selected = profile == settings.activeProfile(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (profile == ConnectionProfile.MANUAL) onGoToRoutes()
                                        else onSettingsChange(settings.applyProfile(profile))
                                    },
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Divider()
                CardHead(stringResource(R.string.carrier), stringResource(R.string.settings_connection_methods_summary))
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    MethodChoices(settings, onSettingsChange)
                }
                Divider()
                CardHead(stringResource(R.string.routes_transports_title), stringResource(R.string.tried_first_on_every_connect_the_profile))
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    TunnelProtocol.entries.forEach { transport ->
                        OptionRow(
                            code = transport.wireName.uppercase(),
                            title = stringResource(transport.label),
                            subtitle = when (transport) {
                                com.connecso.aether.data.TunnelProtocol.AUTO -> stringResource(R.string.finds_what_this_network_allows_and_remembers)
                                com.connecso.aether.data.TunnelProtocol.H3 -> stringResource(R.string.quic_faster_where_udp_gets_through)
                                com.connecso.aether.data.TunnelProtocol.H2 -> stringResource(R.string.tcp_survives_networks_that_block_udp)
                                com.connecso.aether.data.TunnelProtocol.WIREGUARD -> stringResource(R.string.udp_with_an_obfuscation_sweep_separate_identity)
                                com.connecso.aether.data.TunnelProtocol.WARP_IN_WARP -> stringResource(R.string.nested_tunnel_slower_harder_to_classify)
                                com.connecso.aether.data.TunnelProtocol.MASQUE_IN_MASQUE -> stringResource(R.string.two_masque_hops_where_one_is_recognised)
                                com.connecso.aether.data.TunnelProtocol.WIREGUARD_OVER_MASQUE -> stringResource(R.string.warp_wireguard_carried_inside_masque)
                            },
                            selected = settings.transport == transport,
                            onClick = { onSettingsChange(settings.copy(transport = transport)) },
                        )
                    }
                }
                if (settings.transport.endpointFamily == com.connecso.aether.data.EndpointFamily.WARP) {
                    Note(stringResource(R.string.settings_transport_label_runs_over_udp_on, settings.transport.label))
                }
                Divider()
                CardHead(stringResource(R.string.discovery_depth), stringResource(R.string.how_hard_to_search_for_a_route))
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    ScanStrategy.entries.forEachIndexed { index, strategy ->
                        OptionRow(
                            code = (index + 1).toString(),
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
                            onClick = { onSettingsChange(settings.copy(scanStrategy = strategy)) },
                        )
                    }
                }
                Divider()
                CardHead(stringResource(R.string.addresses), stringResource(R.string.turn_off_ipv6_if_a_network_handles))
                Box(Modifier.padding(10.dp)) {
                    SegGroup(
                        options = listOf(true, false), selected = settings.dualStack,
                        label = { if (it) stringResource(R.string.ipv4_ipv6) else stringResource(R.string.ipv4_only) },
                        onSelect = { onSettingsChange(settings.copy(dualStack = it)) },
                    )
                }
                Divider()
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    MasqueSniControl(settings.tlsOptions.masqueSni, "home-method-masque-sni") { value ->
                        onSettingsChange(settings.copy(tlsOptions = settings.tlsOptions.copy(masqueSni = value)))
                    }
                }
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_method_settings), color = colors.text) },
                onClick = { chooseMethod = false; onGoToRoutes() },
            )
        }
    }
}

@Composable
internal fun MethodChoices(settings: AppSettings, onSelect: (AppSettings) -> Unit) {
    OptionRow(
        code = "AUTO", title = stringResource(R.string.carrier_automatic),
        subtitle = stringResource(R.string.home_automatic_description),
        selected = settings.automaticCarrier,
        onClick = { onSelect(settings.copy(automaticCarrier = true)) },
    )
    OptionRow(
        code = "AETH", title = stringResource(R.string.carrier_aether),
        subtitle = stringResource(R.string.carrier_aether_detail),
        selected = !settings.automaticCarrier && settings.carrier == Carrier.AETHER &&
            settings.transport.endpointFamily != com.connecso.aether.data.EndpointFamily.WARP,
        onClick = {
            onSelect(settings.copy(
                automaticCarrier = false,
                carrier = Carrier.AETHER,
                secondCarrier = null,
                transport = com.connecso.aether.data.TunnelProtocol.H2,
            ))
        },
    )
    OptionRow(
        code = "WARP", title = stringResource(R.string.home_cloudflare_warp),
        subtitle = stringResource(R.string.home_cloudflare_warp_detail),
        selected = !settings.automaticCarrier && settings.carrier == Carrier.AETHER &&
            settings.transport == com.connecso.aether.data.TunnelProtocol.WIREGUARD,
        onClick = {
            onSelect(settings.copy(
                automaticCarrier = false,
                carrier = Carrier.AETHER,
                secondCarrier = null,
                transport = com.connecso.aether.data.TunnelProtocol.WIREGUARD,
            ))
        },
    )
    Carrier.entries.forEach { carrier ->
        if (carrier == Carrier.AETHER) return@forEach
        OptionRow(
            code = carrier.wireName.take(3).uppercase(),
            title = stringResource(carrier.label),
            subtitle = stringResource(when (carrier) {
                Carrier.AETHER -> R.string.carrier_aether_detail
                Carrier.PSIPHON -> R.string.carrier_psiphon_detail
                Carrier.TOR -> R.string.carrier_tor_detail
            }),
            selected = !settings.automaticCarrier && settings.carrier == carrier && settings.secondCarrier == null,
            onClick = { onSelect(settings.copy(automaticCarrier = false, carrier = carrier, secondCarrier = null)) },
        )
    }
    if (!settings.automaticCarrier && settings.secondCarrier != null) {
        OptionRow(
            code = null, title = stringResource(R.string.home_multi_hop),
            subtitle = settings.methodSummary(), selected = true,
            onClick = { onSelect(settings) },
        )
    }
}

@Composable
internal fun HomeSelectionRow(
    title: String,
    value: String,
    tag: String,
    enabled: Boolean = true,
    forceStacked: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = AetherTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)
    val configuration = LocalConfiguration.current
    val stacked = forceStacked || configuration.fontScale > 1.3f || configuration.screenWidthDp < 360
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .tvControllerActivation(enabled, onClick)
            .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .controllerFocus(interaction, shape, enabled).testTag(tag)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (stacked) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = AetherTheme.type.Small, color = colors.text2)
                Text(value, style = AetherTheme.type.RowTitle, color = if (enabled) colors.text else colors.text2,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(title, style = AetherTheme.type.Small, color = colors.text2, modifier = Modifier.weight(0.9f))
            Text(
                value, style = AetherTheme.type.RowTitle,
                color = if (enabled) colors.text else colors.text2,
                modifier = Modifier.weight(1.1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(AetherIcons.Chevron, null, Modifier.size(19.dp), colors.text2)
    }
}

@Composable
internal fun HomeTrafficStrip(traffic: TrafficSample, active: Boolean) {
    val colors = AetherTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("home-traffic-strip"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(
            R.string.download to traffic.downloadPerSecond,
            R.string.upload to traffic.uploadPerSecond,
        ).forEach { (label, rate) ->
            Column(
                Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(stringResource(label), style = AetherTheme.type.Small, color = colors.text2)
                Text(
                    if (active && traffic.supported) formatRate(rate) else "—",
                    style = AetherTheme.type.Data, color = colors.text,
                )
            }
        }
    }
}
