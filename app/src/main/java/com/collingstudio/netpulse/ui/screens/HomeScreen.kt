package com.collingstudio.netpulse.ui.screens

import com.collingstudio.netpulse.data.SpeedTestEntity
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
fun HomeScreen(
    container: AppContainer,
    onStartTest: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    val vm = appViewModel(container) { HomeViewModel(it) }
    val latest by vm.latest.collectAsStateWithLifecycle()
    val net by vm.network.collectAsStateWithLifecycle()
    val test by container.speedTestRunner.state.collectAsStateWithLifecycle()
    val running = test.phase == SpeedPhase.PING || test.phase == SpeedPhase.DOWNLOAD || test.phase == SpeedPhase.UPLOAD

    NpScaffold(
        title = stringResource(R.string.app_name),
        onBack = null,
        topLevel = true,
        navigationIcon = { NetPulseLogo(Modifier.padding(start = 16.dp, end = 4.dp), 32.dp) },
    ) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { StatusCard(net, onOpenAnalyzer) }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    StartButton(
                        label = stringResource(if (running) R.string.running else R.string.start_test),
                        running = running,
                    ) {
                        container.speedTestRunner.start()
                        onStartTest()
                    }
                }
            }
            item { LatestCard(latest, onOpenDetail) }
        }
    }
}

@Composable
private fun StatusCard(net: NetworkSnapshot, onDetails: () -> Unit) {
    val colors = NpTheme.colors
    val (dot, text) = when {
        !net.connected -> colors.bad to R.string.status_offline
        net.validated -> colors.good to R.string.status_online
        else -> colors.warn to R.string.status_limited
    }
    NpCard(onClick = onDetails) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulseDot(dot, active = net.connected)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.connection_type) + ": " + net.type.label(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LatestCard(latest: SpeedTestEntity?, onOpenDetail: (Long) -> Unit) {
    if (latest == null) {
        NpCard {
            EmptyState(Icons.Filled.Speed, stringResource(R.string.empty_home_title), stringResource(R.string.empty_home_text))
        }
        return
    }
    val colors = NpTheme.colors
    NpCard(onClick = { onOpenDetail(latest.id) }) {
        Text(stringResource(R.string.latest_measurement), style = MaterialTheme.typography.titleMedium)
        Text(
            Fmt.dateTime(latest.timestamp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TileRow {
                MetricTile(stringResource(R.string.download), Fmt.mbps(latest.downloadMbps), "Mbps", Modifier.weight(1f), colors.download)
                MetricTile(stringResource(R.string.upload), Fmt.mbps(latest.uploadMbps), "Mbps", Modifier.weight(1f), colors.upload)
            }
            TileRow {
                MetricTile(stringResource(R.string.ping), Fmt.ms(latest.pingMs), "ms", Modifier.weight(1f))
                MetricTile(stringResource(R.string.jitter), Fmt.ms(latest.jitterMs), "ms", Modifier.weight(1f))
            }
            TileRow {
                MetricTile(stringResource(R.string.packet_loss), Fmt.pct(latest.packetLossPercent), "%", Modifier.weight(1f))
                MetricTile(stringResource(R.string.connection_type), ConnType.fromKey(latest.connectionType).label(), "", Modifier.weight(1f))
            }
        }
    }
}
