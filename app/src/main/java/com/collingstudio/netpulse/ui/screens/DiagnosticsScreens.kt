package com.collingstudio.netpulse.ui.screens

import com.collingstudio.netpulse.network.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.collingstudio.netpulse.AppContainer
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.ui.*
import com.collingstudio.netpulse.ui.components.*
import com.collingstudio.netpulse.ui.theme.NpTheme
import com.collingstudio.netpulse.ui.viewmodel.*

@Composable
fun AnalyzerScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { AnalyzerViewModel(it) }
    val net by vm.network.collectAsStateWithLifecycle()
    val ip by vm.ip.collectAsStateWithLifecycle()
    val colors = NpTheme.colors
    val none = "—"

    NpScaffold(title = stringResource(R.string.test_analyzer), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                NpCard {
                    InfoRow(stringResource(R.string.internet_availability), stringResource(
                        when {
                            !net.connected -> R.string.status_offline
                            net.validated -> R.string.status_online
                            else -> R.string.status_limited
                        }
                    ))
                    InfoRow(stringResource(R.string.connection_type), net.type.label())
                    InfoRow(stringResource(R.string.wifi_status), stringResource(if (net.type == ConnType.WIFI) R.string.connected else R.string.not_connected))
                    InfoRow(stringResource(R.string.mobile_status), stringResource(if (net.type == ConnType.MOBILE) R.string.connected else R.string.not_connected))
                    InfoRow(stringResource(R.string.network_interface), net.interfaceName ?: none)
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.addresses), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    InfoRow(stringResource(R.string.local_ip), if (net.localAddresses.isEmpty()) none else net.localAddresses.joinToString("\n"))
                    InfoRow(stringResource(R.string.dns_servers), if (net.dnsServers.isEmpty()) none else net.dnsServers.joinToString("\n"))
                    InfoRow(stringResource(R.string.search_domains), net.domains ?: none)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    InfoRow(
                        stringResource(R.string.public_ip),
                        when (val s = ip) {
                            IpState.Idle -> none
                            IpState.Loading -> stringResource(R.string.loading)
                            is IpState.Ok -> s.ip
                            is IpState.Error -> stringResource(R.string.lookup_failed)
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { vm.lookupPublicIp() }, enabled = net.connected && ip != IpState.Loading, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.Public, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.lookup_public_ip))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.public_ip_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.capabilities), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    InfoRow(stringResource(R.string.reported_down), net.downKbps?.let { "${it / 1000} Mbps" } ?: none)
                    InfoRow(stringResource(R.string.reported_up), net.upKbps?.let { "${it / 1000} Mbps" } ?: none)
                    net.capabilities.forEach { cap ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (cap.enabled) Icons.Filled.CheckCircle else Icons.Filled.Cancel, null,
                                tint = if (cap.enabled) colors.good else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(cap.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.reported_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PingScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { PingViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var host by remember { mutableStateOf("1.1.1.1") }
    var port by remember { mutableStateOf("443") }
    var count by remember { mutableIntStateOf(10) }

    NpScaffold(title = stringResource(R.string.test_ping), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                NpCard {
                    OutlinedTextField(
                        value = host, onValueChange = { host = it }, singleLine = true,
                        label = { Text(stringResource(R.string.host)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = port, onValueChange = { port = it.filter(Char::isDigit).take(5) }, singleLine = true,
                        label = { Text(stringResource(R.string.port)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 20).forEach { n ->
                            FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n") })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (ui.running) BigButton(stringResource(R.string.stop), { vm.stop() }, icon = Icons.Filled.Stop)
                    else BigButton(stringResource(R.string.start), { vm.start(host, port.toIntOrNull() ?: 443, count) }, icon = Icons.Filled.PlayArrow)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.ping_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ui.error?.let { err ->
                item {
                    NpCard {
                        Text(
                            stringResource(if (err == PingError.INVALID_HOST) R.string.err_invalid_host else R.string.err_unresolved),
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            if (ui.samples.isNotEmpty()) {
                item {
                    NpCard {
                        Text(stringResource(R.string.latency), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LineChart(ui.samples, unit = "ms")
                    }
                }
            }
            ui.stats?.let { st ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileRow {
                            MetricTile(stringResource(R.string.min), Fmt.ms(st.minMs), "ms", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.avg), Fmt.ms(st.avgMs), "ms", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.max), Fmt.ms(st.maxMs), "ms", Modifier.weight(1f))
                        }
                        TileRow {
                            MetricTile(stringResource(R.string.jitter), Fmt.ms(st.jitterMs), "ms", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.packet_loss), Fmt.pct(st.lossPercent), "%", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.received), "${st.received}/${st.sent}", "", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DnsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { DnsViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var domain by remember { mutableStateOf("example.com") }

    NpScaffold(title = stringResource(R.string.test_dns), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                NpCard {
                    OutlinedTextField(
                        value = domain, onValueChange = { domain = it }, singleLine = true,
                        label = { Text(stringResource(R.string.domain)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    BigButton(stringResource(R.string.run_diagnostics), { vm.run(domain) }, enabled = !ui.running, icon = Icons.Filled.PlayArrow)
                    if (ui.running) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (ui.invalid) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.err_invalid_host), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            ui.report?.let { r ->
                item {
                    val colors = NpTheme.colors
                    val (color, msg) = when (r.verdict) {
                        DnsVerdict.OK -> colors.good to R.string.dns_verdict_ok
                        DnsVerdict.DOMAIN_PROBLEM -> colors.warn to R.string.dns_verdict_domain
                        DnsVerdict.DNS_UNAVAILABLE -> colors.bad to R.string.dns_verdict_dns
                        DnsVerdict.NO_CONNECTION -> colors.bad to R.string.dns_verdict_offline
                    }
                    NpCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.diagnostic_result), style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(msg), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item { LookupCard(stringResource(R.string.dns_target), r.target) }
                r.control?.let { c -> item { LookupCard(stringResource(R.string.dns_control), c) } }
                item {
                    NpCard {
                        Text(stringResource(R.string.dns_servers), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (r.dnsServers.isEmpty()) stringResource(R.string.dns_servers_unavailable) else r.dnsServers.joinToString("\n"),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.dns_cache_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun LookupCard(title: String, l: DnsLookup) {
    NpCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        InfoRow(stringResource(R.string.domain), l.domain)
        if (l.ok) {
            InfoRow(stringResource(R.string.first_lookup), "${Fmt.ms(l.firstMs)} ms")
            InfoRow(stringResource(R.string.repeat_lookup), "${Fmt.ms(l.repeatMs)} ms")
            InfoRow(stringResource(R.string.addresses), l.addresses.joinToString("\n"))
        } else {
            InfoRow(
                stringResource(R.string.error),
                stringResource(
                    when (l.errorKind) {
                        DnsErrorKind.NOT_FOUND -> R.string.dns_err_not_found
                        DnsErrorKind.TIMEOUT -> R.string.dns_err_timeout
                        else -> R.string.dns_err_other
                    }
                ),
            )
        }
    }
}

@Composable
fun TracerouteScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { TracerouteViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var host by remember { mutableStateOf("example.com") }
    var maxHops by remember { mutableIntStateOf(20) }
    var timeout by remember { mutableIntStateOf(2) }

    NpScaffold(title = stringResource(R.string.test_trace), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                NpCard {
                    OutlinedTextField(
                        value = host, onValueChange = { host = it }, singleLine = true,
                        label = { Text(stringResource(R.string.host)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.max_hops), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30).forEach { n -> FilterChip(selected = maxHops == n, onClick = { maxHops = n }, label = { Text("$n") }) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.hop_timeout), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { n -> FilterChip(selected = timeout == n, onClick = { timeout = n }, label = { Text("${n}s") }) }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (ui.running) BigButton(stringResource(R.string.stop), { vm.stop() }, icon = Icons.Filled.Stop)
                    else BigButton(stringResource(R.string.start), { vm.start(host, maxHops, timeout) }, icon = Icons.Filled.PlayArrow)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.trace_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ui.error?.let { err ->
                item {
                    NpCard {
                        Text(
                            stringResource(
                                when (err) {
                                    TraceError.INVALID_HOST -> R.string.err_invalid_host
                                    TraceError.UNRESOLVED -> R.string.err_unresolved
                                    TraceError.TOOL_UNAVAILABLE -> R.string.err_trace_tool
                                    TraceError.UNKNOWN -> R.string.err_unknown
                                }
                            ),
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            if (ui.hops.isNotEmpty()) {
                item {
                    NpCard {
                        ui.hops.forEachIndexed { i, hop ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${hop.ttl}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(34.dp))
                                Text(
                                    hop.address ?: "*  " + stringResource(R.string.timeout),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    hop.rttMs?.let { "≈ ${Fmt.ms(it)} ms" } ?: "",
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (ui.running) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        if (ui.finished && ui.hops.lastOrNull()?.last == true) {
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.trace_done), color = NpTheme.colors.good, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
