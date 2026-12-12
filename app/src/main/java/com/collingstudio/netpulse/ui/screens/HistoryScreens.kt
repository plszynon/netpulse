package com.collingstudio.netpulse.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import com.collingstudio.netpulse.data.SpeedTestEntity
import com.collingstudio.netpulse.network.ConnType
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
fun HistoryScreen(container: AppContainer, onOpenDetail: (Long) -> Unit) {
    val vm = appViewModel(container) { HistoryViewModel(it) }
    val items by vm.items.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NpTheme.colors
    var confirmClear by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val ok = vm.exportTo(uri)
            Toast.makeText(context, if (ok) R.string.export_done else R.string.export_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val hasData = (total ?: 0) > 0
    val shown = items.orEmpty()

    NpScaffold(
        title = stringResource(R.string.nav_history), onBack = null, topLevel = true,
        actions = {
            if (hasData) {
                IconButton(onClick = { saveLauncher.launch("netpulse_history.csv") }) { Icon(Icons.Filled.FileDownload, stringResource(R.string.export_csv)) }
                IconButton(onClick = {
                    scope.launch {
                        val uri = vm.prepareShare()
                        if (uri == null) {
                            Toast.makeText(context, R.string.export_failed, Toast.LENGTH_SHORT).show()
                        } else {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                this.type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, context.getString(R.string.share_csv)))
                        }
                    }
                }) { Icon(Icons.Filled.Share, stringResource(R.string.share_csv)) }
                IconButton(onClick = { confirmClear = true }) { Icon(Icons.Filled.DeleteForever, stringResource(R.string.clear_history)) }
            }
        },
    ) { pad ->
        if (total == null) return@NpScaffold
        if (!hasData) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                EmptyState(Icons.Filled.History, stringResource(R.string.empty_history_title), stringResource(R.string.empty_history_text))
            }
            return@NpScaffold
        }
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == TypeFilter.ALL, { vm.type.value = TypeFilter.ALL }, { Text(stringResource(R.string.filter_all)) })
                        FilterChip(type == TypeFilter.WIFI, { vm.type.value = TypeFilter.WIFI }, { Text(stringResource(R.string.conn_wifi)) })
                        FilterChip(type == TypeFilter.MOBILE, { vm.type.value = TypeFilter.MOBILE }, { Text(stringResource(R.string.conn_mobile)) })
                        FilterChip(type == TypeFilter.OTHER, { vm.type.value = TypeFilter.OTHER }, { Text(stringResource(R.string.conn_other)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(range == RangeFilter.ALL, { vm.range.value = RangeFilter.ALL }, { Text(stringResource(R.string.range_all)) })
                        FilterChip(range == RangeFilter.DAYS_7, { vm.range.value = RangeFilter.DAYS_7 }, { Text(stringResource(R.string.range_7)) })
                        FilterChip(range == RangeFilter.DAYS_30, { vm.range.value = RangeFilter.DAYS_30 }, { Text(stringResource(R.string.range_30)) })
                    }
                }
            }
            if (shown.isEmpty()) {
                item { Text(stringResource(R.string.no_results_filter), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)) }
            } else {
                item {
                    val chrono = shown.reversed().takeLast(30)
                    NpCard {
                        Text(stringResource(R.string.history_graphs), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.download) + " (Mbps)", style = MaterialTheme.typography.labelMedium, color = colors.download)
                        LineChart(chrono.map { it.downloadMbps }, color = colors.download, unit = "Mbps")
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.upload) + " (Mbps)", style = MaterialTheme.typography.labelMedium, color = colors.upload)
                        LineChart(chrono.map { it.uploadMbps }, color = colors.upload, unit = "Mbps")
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.ping) + " (ms)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LineChart(chrono.map { it.pingMs }, color = MaterialTheme.colorScheme.onSurfaceVariant, unit = "ms")
                    }
                }
                items(shown, key = { it.id }) { e -> HistoryRow(e) { onOpenDetail(e.id) } }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.clear_history_confirm)) },
            confirmButton = { TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun HistoryRow(e: SpeedTestEntity, onClick: () -> Unit) {
    val colors = NpTheme.colors
    NpCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.dateTime(e.timestamp), style = MaterialTheme.typography.titleMedium)
                Text(
                    ConnType.fromKey(e.connectionType).label() + " · " + e.server,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("↓ ${Fmt.mbps(e.downloadMbps)}", color = colors.download, fontWeight = FontWeight.Bold)
            Text("↑ ${Fmt.mbps(e.uploadMbps)}", color = colors.upload, fontWeight = FontWeight.Bold)
            Text("${Fmt.ms(e.pingMs)} ms", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HistoryDetailScreen(container: AppContainer, id: Long, onBack: () -> Unit) {
    val item by produceState<SpeedTestEntity?>(null, id) { value = container.historyRepository.get(id) }
    val scope = rememberCoroutineScope()
    val colors = NpTheme.colors
    var confirm by remember { mutableStateOf(false) }

    NpScaffold(
        title = stringResource(R.string.test_details), onBack = onBack,
        actions = {
            if (item != null) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
        },
    ) { pad ->
        val e = item
        if (e != null) {
            LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileRow {
                            MetricTile(stringResource(R.string.download), Fmt.mbps(e.downloadMbps), "Mbps", Modifier.weight(1f), colors.download)
                            MetricTile(stringResource(R.string.upload), Fmt.mbps(e.uploadMbps), "Mbps", Modifier.weight(1f), colors.upload)
                        }
                        TileRow {
                            MetricTile(stringResource(R.string.ping), Fmt.ms(e.pingMs), "ms", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.jitter), Fmt.ms(e.jitterMs), "ms", Modifier.weight(1f))
                        }
                        TileRow {
                            MetricTile(stringResource(R.string.packet_loss), Fmt.pct(e.packetLossPercent), "%", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.duration), Fmt.seconds(e.durationMs), "", Modifier.weight(1f))
                        }
                    }
                }
                item {
                    NpCard {
                        InfoRow(stringResource(R.string.date_time), Fmt.dateTime(e.timestamp))
                        InfoRow(stringResource(R.string.connection_type), ConnType.fromKey(e.connectionType).label())
                        InfoRow(stringResource(R.string.server), e.server)
                    }
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.delete_test)) },
            text = { Text(stringResource(R.string.delete_test_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    scope.launch { container.historyRepository.delete(id); onBack() }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
