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
fun SpeedTestScreen(container: AppContainer, onBack: () -> Unit) {
    val runner = container.speedTestRunner
    val s by runner.state.collectAsStateWithLifecycle()
    val colors = NpTheme.colors
    val running = s.phase == SpeedPhase.PING || s.phase == SpeedPhase.DOWNLOAD || s.phase == SpeedPhase.UPLOAD

    NpScaffold(title = stringResource(R.string.test_speed), onBack = onBack) { pad ->
        LazyColumn(
            contentPadding = contentPad(pad),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                val center = when (s.phase) {
                    SpeedPhase.DOWNLOAD, SpeedPhase.UPLOAD -> Fmt.mbps(s.liveMbps)
                    SpeedPhase.DONE -> Fmt.mbps(s.downloadMbps)
                    else -> "—"
                }
                val caption = when (s.phase) {
                    SpeedPhase.IDLE -> stringResource(R.string.phase_idle)
                    SpeedPhase.PING -> stringResource(R.string.phase_ping)
                    SpeedPhase.DOWNLOAD -> stringResource(R.string.phase_download)
                    SpeedPhase.UPLOAD -> stringResource(R.string.phase_upload)
                    SpeedPhase.DONE -> stringResource(R.string.phase_done)
                    SpeedPhase.FAILED -> stringResource(R.string.phase_failed)
                }
                val gaugeValue = when (s.phase) {
                    SpeedPhase.DONE -> s.downloadMbps ?: 0.0
                    else -> s.liveMbps
                }
                SpeedGauge(gaugeValue, center, "$caption · Mbps")
            }
            if (running) {
                item {
                    LinearProgressIndicator(
                        progress = { s.progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
            if (s.phase == SpeedPhase.FAILED) {
                item {
                    NpCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Error, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(errorText(s.error)), style = MaterialTheme.typography.titleMedium)
                        }
                        if (!s.errorDetail.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(s.errorDetail!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (s.pingMs != null) {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TileRow {
                            MetricTile(stringResource(R.string.download), Fmt.mbps(s.downloadMbps), "Mbps", Modifier.weight(1f), colors.download)
                            MetricTile(stringResource(R.string.upload), Fmt.mbps(s.uploadMbps), "Mbps", Modifier.weight(1f), colors.upload)
                        }
                        TileRow {
                            MetricTile(stringResource(R.string.ping), Fmt.ms(s.pingMs), "ms", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.jitter), Fmt.ms(s.jitterMs), "ms", Modifier.weight(1f))
                        }
                        TileRow {
                            MetricTile(stringResource(R.string.packet_loss), Fmt.pct(s.lossPercent), "%", Modifier.weight(1f))
                            MetricTile(stringResource(R.string.duration), Fmt.seconds(s.elapsedMs), "", Modifier.weight(1f))
                        }
                    }
                }
            }
            if (s.server.isNotEmpty()) {
                item {
                    NpCard {
                        InfoRow(stringResource(R.string.server), s.server)
                        if (s.phase == SpeedPhase.DONE) InfoRow(stringResource(R.string.saved_to_history), "✓")
                    }
                }
            }
            item {
                if (running) {
                    BigButton(stringResource(R.string.stop), { runner.cancel() }, icon = Icons.Filled.Stop)
                } else {
                    BigButton(
                        stringResource(if (s.phase == SpeedPhase.DONE || s.phase == SpeedPhase.FAILED) R.string.test_again else R.string.start_test),
                        { runner.start() },
                        icon = Icons.Filled.PlayArrow,
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.speed_privacy_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun errorText(e: SpeedError?): Int = when (e) {
    SpeedError.NO_CONNECTION -> R.string.err_no_connection
    SpeedError.PING_FAILED -> R.string.err_ping
    SpeedError.DOWNLOAD_FAILED -> R.string.err_download
    SpeedError.UPLOAD_FAILED -> R.string.err_upload
    else -> R.string.err_unknown
}
