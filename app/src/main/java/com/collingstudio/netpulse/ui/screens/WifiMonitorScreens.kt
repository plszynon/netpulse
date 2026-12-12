package com.collingstudio.netpulse.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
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
fun WifiScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { WifiViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    LaunchedEffect(Unit) {
        while (true) {
            vm.refresh()
            delay(2000)
        }
    }

    NpScaffold(title = stringResource(R.string.test_wifi), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!ui.hasPermission) {
                item {
                    NpCard {
                        Text(stringResource(R.string.wifi_permission_title), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.wifi_permission_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        BigButton(stringResource(R.string.grant_permission), { permission.launch(Manifest.permission.ACCESS_FINE_LOCATION) }, icon = Icons.Filled.Security)
                    }
                }
            } else if (!ui.locationOn) {
                item {
                    NpCard {
                        Text(stringResource(R.string.wifi_location_off), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) {
                            Text(stringResource(R.string.open_location_settings))
                        }
                    }
                }
            }

            item {
                val st = ui.status
                NpCard {
                    Text(stringResource(R.string.current_connection), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (st == null || !st.enabled) {
                        InfoRow(stringResource(R.string.connection_status), stringResource(R.string.wifi_disabled))
                    } else if (!st.connected) {
                        InfoRow(stringResource(R.string.connection_status), stringResource(R.string.not_connected))
                    } else {
                        val unavailable = stringResource(R.string.unavailable)
                        InfoRow(stringResource(R.string.connection_status), stringResource(R.string.connected))
                        InfoRow(stringResource(R.string.ssid), st.ssid ?: unavailable)
                        InfoRow(stringResource(R.string.bssid), st.bssid ?: unavailable)
                        InfoRow(stringResource(R.string.signal), st.rssiDbm?.let { "$it dBm" } ?: unavailable)
                        InfoRow(stringResource(R.string.frequency), st.frequencyMhz?.let { "$it MHz (${st.band ?: ""})" } ?: unavailable)
                        InfoRow(stringResource(R.string.channel), st.channel?.toString() ?: unavailable)
                        InfoRow(stringResource(R.string.link_speed), st.linkSpeedMbps?.let { "$it Mbps" } ?: unavailable)
                    }
                }
            }

            item {
                BigButton(
                    stringResource(if (ui.scanning) R.string.scanning else R.string.scan_networks),
                    { vm.scan() }, enabled = ui.hasPermission && !ui.scanning, icon = Icons.Filled.Refresh,
                )
            }

            if (ui.scanned && ui.aps.isEmpty()) {
                item { Text(stringResource(R.string.no_networks), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }

            if (ui.aps.isNotEmpty()) {
                item {
                    NpCard {
                        Text(stringResource(R.string.channel_usage), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        val channelWord = stringResource(R.string.channel)
                        val usage = ui.aps.groupingBy { "${it.band} · $channelWord ${it.channel}" }.eachCount().toList().sortedByDescending { it.second }.take(8)
                        val maxCount = usage.maxOf { it.second }
                        usage.forEach { (label, count) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.45f))
                                Box(Modifier.weight(0.55f)) {
                                    Box(
                                        Modifier.fillMaxWidth(count / maxCount.toFloat()).height(10.dp)
                                            .clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                                Text("  $count", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                items(ui.aps) { ap ->
                    NpCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(ap.ssid.ifBlank { stringResource(R.string.hidden_network) }, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${ap.bssid}\n${ap.band} · ${stringResource(R.string.channel)} ${ap.channel} · ${ap.frequencyMhz} MHz",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("${ap.rssiDbm} dBm", style = MaterialTheme.typography.titleMedium, color = signalColor(ap.rssiDbm))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun signalColor(dbm: Int): Color = when {
    dbm >= -60 -> NpTheme.colors.good
    dbm >= -75 -> NpTheme.colors.warn
    else -> NpTheme.colors.bad
}

@Composable
fun MonitorScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = appViewModel(container) { MonitorViewModel(it) }
    val st by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = NpTheme.colors

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start(context) }
    val startMonitoring = {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.start(context)
    }

    NpScaffold(title = stringResource(R.string.test_monitor), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                val (dot, text) = when (st.link) {
                    LinkState.ONLINE -> colors.good to R.string.status_online
                    LinkState.OFFLINE -> colors.bad to R.string.status_offline
                    LinkState.UNKNOWN -> colors.warn to (if (st.running) R.string.monitor_checking else R.string.monitor_stopped)
                }
                NpCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulseDot(dot, active = st.running)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(text), style = MaterialTheme.typography.titleLarge)
                            Text(st.connType.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (st.running) BigButton(stringResource(R.string.stop_monitoring), { vm.stop(context) }, icon = Icons.Filled.Stop)
                    else BigButton(stringResource(R.string.start_monitoring), { startMonitoring() }, icon = Icons.Filled.PlayArrow)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.monitor_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (st.samples.isNotEmpty()) {
                item {
                    val ok = st.samples.count { it.ms != null }
                    val uptime = ok * 100.0 / st.samples.size
                    NpCard {
                        Text(stringResource(R.string.stability), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LineChart(st.samples.map { it.ms }, unit = "ms")
                        Spacer(Modifier.height(10.dp))
                        TileRow {
                            MetricTile(stringResource(R.string.uptime), Fmt.pct(uptime), "%", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.outages), "${st.outages}", "", Modifier.weight(1f))
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.events)) }
            if (st.events.isEmpty()) {
                item { Text(stringResource(R.string.no_events), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(st.events.reversed()) { ev ->
                    NpCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val (icon, tint) = when (ev.type) {
                                MonitorEventType.LOST -> Icons.Filled.WifiOff to colors.bad
                                MonitorEventType.RESTORED -> Icons.Filled.CheckCircle to colors.good
                                MonitorEventType.STARTED -> Icons.Filled.PlayArrow to MaterialTheme.colorScheme.primary
                                MonitorEventType.STOPPED -> Icons.Filled.Stop to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Icon(icon, null, tint = tint)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(
                                        when (ev.type) {
                                            MonitorEventType.LOST -> R.string.event_lost
                                            MonitorEventType.RESTORED -> R.string.event_restored
                                            MonitorEventType.STARTED -> R.string.event_started
                                            MonitorEventType.STOPPED -> R.string.event_stopped
                                        }
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (ev.outageMs != null) {
                                    Text(stringResource(R.string.outage_lasted, Fmt.duration(ev.outageMs)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(Fmt.time(ev.timestamp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
