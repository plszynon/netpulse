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
fun TestsScreen(
    onSpeed: () -> Unit, onPing: () -> Unit, onDns: () -> Unit, onTrace: () -> Unit,
    onWifi: () -> Unit, onMonitor: () -> Unit, onAnalyzer: () -> Unit,
) {
    val items = listOf(
        Triple(Icons.Filled.Speed, R.string.test_speed to R.string.test_speed_desc, onSpeed),
        Triple(Icons.Filled.Bolt, R.string.test_ping to R.string.test_ping_desc, onPing),
        Triple(Icons.Filled.Dns, R.string.test_dns to R.string.test_dns_desc, onDns),
        Triple(Icons.Filled.Timeline, R.string.test_trace to R.string.test_trace_desc, onTrace),
        Triple(Icons.Filled.Wifi, R.string.test_wifi to R.string.test_wifi_desc, onWifi),
        Triple(Icons.Filled.ShowChart, R.string.test_monitor to R.string.test_monitor_desc, onMonitor),
        Triple(Icons.Filled.Public, R.string.test_analyzer to R.string.test_analyzer_desc, onAnalyzer),
    )
    NpScaffold(title = stringResource(R.string.nav_tests), onBack = null, topLevel = true) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items) { (icon, names, onClick) ->
                NpCard(onClick = onClick) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(names.first), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(names.second), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
