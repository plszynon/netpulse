package com.collingstudio.netpulse.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.collingstudio.netpulse.BuildConfig
import com.collingstudio.netpulse.data.AppSettings
import com.collingstudio.netpulse.data.HostValidator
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
private fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
fun SettingsScreen(container: AppContainer, onAbout: () -> Unit) {
    val vm = appViewModel(container) { SettingsViewModel(it) }
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmHistory by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    NpScaffold(title = stringResource(R.string.nav_settings), onBack = null, topLevel = true) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                NpCard {
                    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ChipRow(
                        listOf("system" to stringResource(R.string.system_default), "pl" to "Polski", "en" to "English"),
                        s.language,
                    ) { v -> vm.update { it.copy(language = v) } }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ChipRow(
                        listOf("system" to stringResource(R.string.system_default), "dark" to stringResource(R.string.theme_dark), "light" to stringResource(R.string.theme_light)),
                        s.theme,
                    ) { v -> vm.update { it.copy(theme = v) } }
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.notifications), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    SwitchRow(stringResource(R.string.notify_lost), s.notifyLost) { v -> vm.update { it.copy(notifyLost = v) } }
                    SwitchRow(stringResource(R.string.notify_restored), s.notifyRestored) { v -> vm.update { it.copy(notifyRestored = v) } }
                    SwitchRow(stringResource(R.string.notify_monitoring), s.notifyMonitoring) { v -> vm.update { it.copy(notifyMonitoring = v) } }
                    if (Build.VERSION.SDK_INT >= 33) {
                        OutlinedButton(onClick = { notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, shape = RoundedCornerShape(14.dp)) {
                            Text(stringResource(R.string.allow_notifications))
                        }
                    }
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.monitoring), style = MaterialTheme.typography.titleMedium)
                    Label(stringResource(R.string.check_interval))
                    ChipRow(listOf(5, 10, 30, 60).map { it to "${it}s" }, s.monitorIntervalSec) { v -> vm.update { it.copy(monitorIntervalSec = v) } }
                    Label(stringResource(R.string.monitor_host))
                    var host by remember { mutableStateOf(s.monitorHost) }
                    OutlinedTextField(
                        value = host, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        isError = !HostValidator.isValid(host),
                        onValueChange = { host = it; if (HostValidator.isValid(it)) vm.update { st -> st.copy(monitorHost = it.trim()) } },
                    )
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.speed_config), style = MaterialTheme.typography.titleMedium)
                    Label(stringResource(R.string.speed_server_url))
                    var url by remember { mutableStateOf(s.speedBaseUrl) }
                    val urlOk = url.toHttpUrlOrNull()?.isHttps == true
                    OutlinedTextField(
                        value = url, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = !urlOk,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        supportingText = { Text(stringResource(R.string.speed_server_hint)) },
                        onValueChange = { url = it; if (it.toHttpUrlOrNull()?.isHttps == true) vm.update { st -> st.copy(speedBaseUrl = it.trim().trimEnd('/')) } },
                    )
                    Label(stringResource(R.string.ping_host))
                    var ph by remember { mutableStateOf(s.pingHost) }
                    OutlinedTextField(
                        value = ph, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = !HostValidator.isValid(ph),
                        onValueChange = { ph = it; if (HostValidator.isValid(it)) vm.update { st -> st.copy(pingHost = it.trim()) } },
                    )
                    Label(stringResource(R.string.download_duration))
                    ChipRow(listOf(5, 8, 12).map { it to "${it}s" }, s.downloadSeconds) { v -> vm.update { it.copy(downloadSeconds = v) } }
                    Label(stringResource(R.string.upload_duration))
                    ChipRow(listOf(4, 6, 10).map { it to "${it}s" }, s.uploadSeconds) { v -> vm.update { it.copy(uploadSeconds = v) } }
                    Label(stringResource(R.string.parallel_streams))
                    ChipRow(listOf(2, 4, 6).map { it to "$it" }, s.parallelStreams) { v -> vm.update { it.copy(parallelStreams = v) } }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = {
                        val d = AppSettings()
                        vm.update { it.copy(speedBaseUrl = d.speedBaseUrl, pingHost = d.pingHost, downloadSeconds = d.downloadSeconds, uploadSeconds = d.uploadSeconds, parallelStreams = d.parallelStreams) }
                        url = d.speedBaseUrl; ph = d.pingHost
                    }) { Text(stringResource(R.string.reset_defaults)) }
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.history_management), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { confirmHistory = true }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.clear_history))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { confirmAll = true }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.delete_all_data), color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.delete_all_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                NpCard(onClick = onAbout) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NetPulseLogo(logoSize = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.about_netpulse), style = MaterialTheme.typography.titleMedium)
                            Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
            }
        }
    }

    if (confirmHistory) ConfirmDialog(R.string.clear_history, R.string.clear_history_confirm, { vm.clearHistory(); confirmHistory = false }) { confirmHistory = false }
    if (confirmAll) ConfirmDialog(R.string.delete_all_data, R.string.delete_all_confirm, { vm.deleteAllData(); confirmAll = false }) { confirmAll = false }
}

@Composable
private fun ConfirmDialog(title: Int, text: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    NpScaffold(title = stringResource(R.string.about_netpulse), onBack = onBack) { pad ->
        LazyColumn(contentPadding = contentPad(pad), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NetPulseLogo(logoSize = 88.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, letterSpacing = 2.sp)
                    Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                NpCard {
                    InfoRow(stringResource(R.string.developer), "Colling Studio")
                    InfoRow(stringResource(R.string.platform), "Android 8.0+")
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                NpCard {
                    Text(stringResource(R.string.privacy), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.external_services), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.external_services_text), style = MaterialTheme.typography.bodyMedium)
                }
            }
            item { Text("© 2026 Colling Studio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
