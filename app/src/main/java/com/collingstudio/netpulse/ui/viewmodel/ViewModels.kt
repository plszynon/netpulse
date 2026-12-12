package com.collingstudio.netpulse.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import com.collingstudio.netpulse.AppContainer
import com.collingstudio.netpulse.data.AppSettings
import com.collingstudio.netpulse.data.CsvExporter
import com.collingstudio.netpulse.data.HostValidator
import com.collingstudio.netpulse.data.SpeedTestEntity
import com.collingstudio.netpulse.network.ConnType
import com.collingstudio.netpulse.network.DnsReport
import com.collingstudio.netpulse.network.PingMath
import com.collingstudio.netpulse.network.PingStats
import com.collingstudio.netpulse.network.TraceError
import com.collingstudio.netpulse.network.TraceFailure
import com.collingstudio.netpulse.network.TraceHop
import com.collingstudio.netpulse.network.WifiAp
import com.collingstudio.netpulse.network.WifiStatus
import com.collingstudio.netpulse.service.MonitorService
import com.collingstudio.netpulse.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.UnknownHostException

@Composable
inline fun <reified VM : ViewModel> appViewModel(container: AppContainer, crossinline factory: (AppContainer) -> VM): VM =
    viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = factory(container) as T
    })

private val whileSubscribed = SharingStarted.WhileSubscribed(5000)

// ------------------------------------------------------------------- Home / Analyzer

class HomeViewModel(c: AppContainer) : ViewModel() {
    val latest: StateFlow<SpeedTestEntity?> = c.historyRepository.observeLatest().stateIn(viewModelScope, whileSubscribed, null)
    val network = c.networkInfoProvider.changes().stateIn(viewModelScope, whileSubscribed, c.networkInfoProvider.snapshot())
}

sealed interface IpState {
    data object Idle : IpState
    data object Loading : IpState
    data class Ok(val ip: String) : IpState
    data class Error(val message: String?) : IpState
}

class AnalyzerViewModel(private val c: AppContainer) : ViewModel() {
    val network = c.networkInfoProvider.changes().stateIn(viewModelScope, whileSubscribed, c.networkInfoProvider.snapshot())
    private val _ip = MutableStateFlow<IpState>(IpState.Idle)
    val ip: StateFlow<IpState> = _ip.asStateFlow()

    fun lookupPublicIp() {
        if (_ip.value == IpState.Loading) return
        _ip.value = IpState.Loading
        viewModelScope.launch {
            val url = c.settingsRepository.settingsOnce().publicIpUrl
            val result = c.networkInfoProvider.publicIp(c.httpClient, url)
            _ip.value = result.fold({ IpState.Ok(it) }, { IpState.Error(it.message) })
        }
    }
}

// ----------------------------------------------------------------------- Ping

enum class PingError { INVALID_HOST, UNRESOLVED }

data class PingUi(
    val running: Boolean = false,
    val samples: List<Double?> = emptyList(),
    val stats: PingStats? = null,
    val error: PingError? = null,
)

class PingViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(PingUi())
    val ui: StateFlow<PingUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun start(host: String, port: Int, count: Int) {
        if (job?.isActive == true) return
        val h = host.trim()
        if (!HostValidator.isValid(h) || port !in 1..65535) {
            _ui.value = PingUi(error = PingError.INVALID_HOST)
            return
        }
        _ui.value = PingUi(running = true)
        job = viewModelScope.launch {
            val samples = ArrayList<Double?>()
            try {
                val stats = c.pinger.tcpPing(h, port, count) { _, rtt ->
                    samples.add(rtt)
                    _ui.update { it.copy(samples = samples.toList()) }
                }
                _ui.update { it.copy(running = false, stats = stats) }
            } catch (e: UnknownHostException) {
                _ui.value = PingUi(error = PingError.UNRESOLVED)
            } catch (e: CancellationException) {
                _ui.update { it.copy(running = false, stats = if (samples.isEmpty()) null else PingMath.stats(samples.toList())) }
                throw e
            }
        }
    }

    fun stop() { job?.cancel() }
}

// ------------------------------------------------------------------------ DNS

data class DnsUi(val running: Boolean = false, val report: DnsReport? = null, val invalid: Boolean = false)

class DnsViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(DnsUi())
    val ui: StateFlow<DnsUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun run(domain: String) {
        if (job?.isActive == true) return
        val d = domain.trim()
        if (!HostValidator.isValid(d)) { _ui.value = DnsUi(invalid = true); return }
        _ui.value = DnsUi(running = true)
        job = viewModelScope.launch {
            try {
                val report = c.dnsDiagnostics.run(d)
                _ui.value = DnsUi(report = report)
            } catch (e: CancellationException) {
                _ui.value = DnsUi()
                throw e
            }
        }
    }
}

// ----------------------------------------------------------------- Traceroute

data class TraceUi(
    val running: Boolean = false,
    val hops: List<TraceHop> = emptyList(),
    val error: TraceError? = null,
    val finished: Boolean = false,
)

class TracerouteViewModel(private val c: AppContainer) : ViewModel() {
    private val _ui = MutableStateFlow(TraceUi())
    val ui: StateFlow<TraceUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun start(host: String, maxHops: Int, timeoutSec: Int) {
        if (job?.isActive == true) return
        _ui.value = TraceUi(running = true)
        job = viewModelScope.launch {
            try {
                c.tracerouteEngine.trace(host, maxHops, timeoutSec)
                    .catch { e ->
                        _ui.update { it.copy(error = (e as? TraceFailure)?.kind ?: TraceError.UNKNOWN) }
                    }
                    .collect { hop -> _ui.update { it.copy(hops = it.hops + hop) } }
                _ui.update { it.copy(finished = it.error == null) }
            } finally {
                _ui.update { it.copy(running = false) }
            }
        }
    }

    fun stop() { job?.cancel() }
}

// ----------------------------------------------------------------------- Wi-Fi

data class WifiUi(
    val status: WifiStatus? = null,
    val scanning: Boolean = false,
    val aps: List<WifiAp> = emptyList(),
    val hasPermission: Boolean = false,
    val locationOn: Boolean = true,
    val scanned: Boolean = false,
)

class WifiViewModel(private val c: AppContainer) : ViewModel() {
    private val analyzer = c.wifiAnalyzer
    private val _ui = MutableStateFlow(WifiUi())
    val ui: StateFlow<WifiUi> = _ui.asStateFlow()

    fun refresh() {
        _ui.update {
            it.copy(
                hasPermission = analyzer.hasLocationPermission(),
                locationOn = analyzer.locationServicesEnabled(),
                status = analyzer.status(),
            )
        }
    }

    fun scan() {
        if (_ui.value.scanning) return
        viewModelScope.launch {
            _ui.update { it.copy(scanning = true) }
            val aps = analyzer.scan()
            _ui.update { it.copy(scanning = false, aps = aps, scanned = true) }
            refresh()
        }
    }
}

// -------------------------------------------------------------------- Monitor

class MonitorViewModel(private val c: AppContainer) : ViewModel() {
    val state = c.connectivityMonitor.state
    fun start(context: Context) = MonitorService.start(context)
    fun stop(context: Context) = MonitorService.stop(context)
}

// -------------------------------------------------------------------- History

enum class TypeFilter { ALL, WIFI, MOBILE, OTHER }
enum class RangeFilter { ALL, DAYS_7, DAYS_30 }

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    val type = MutableStateFlow(TypeFilter.ALL)
    val range = MutableStateFlow(RangeFilter.ALL)

    private val all = c.historyRepository.observeAll()

    val totalCount: StateFlow<Int?> = all.map { it.size }.stateIn(viewModelScope, whileSubscribed, null)

    val items: StateFlow<List<SpeedTestEntity>?> =
        combine(all, type, range) { list, t, r ->
            val cutoff = when (r) {
                RangeFilter.ALL -> 0L
                RangeFilter.DAYS_7 -> System.currentTimeMillis() - 7L * 86_400_000
                RangeFilter.DAYS_30 -> System.currentTimeMillis() - 30L * 86_400_000
            }
            list.filter { e ->
                e.timestamp >= cutoff && when (t) {
                    TypeFilter.ALL -> true
                    TypeFilter.WIFI -> e.connectionType == ConnType.WIFI.key
                    TypeFilter.MOBILE -> e.connectionType == ConnType.MOBILE.key
                    TypeFilter.OTHER -> e.connectionType != ConnType.WIFI.key && e.connectionType != ConnType.MOBILE.key
                }
            }
        }.stateIn(viewModelScope, whileSubscribed, null)

    fun clearAll() {
        viewModelScope.launch {
            c.historyRepository.clear()
            WidgetUpdater.updateAll(c.context)
        }
    }

    /** Writes the currently filtered list through the Storage Access Framework. */
    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = c.context.contentResolver.openOutputStream(uri) ?: return@withContext false
            out.use { CsvExporter.write(it, items.value.orEmpty()) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Writes a temporary CSV in the app cache and returns a shareable content:// URI. */
    suspend fun prepareShare(): Uri? = withContext(Dispatchers.IO) {
        try {
            val dir = File(c.context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "netpulse_history.csv")
            file.outputStream().use { CsvExporter.write(it, items.value.orEmpty()) }
            FileProvider.getUriForFile(c.context, "${c.context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            null
        }
    }
}

// ------------------------------------------------------------------- Settings

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> = c.settingsRepository.settings.stateIn(viewModelScope, whileSubscribed, AppSettings())

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { c.settingsRepository.update(transform) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            c.historyRepository.clear()
            WidgetUpdater.updateAll(c.context)
        }
    }

    /** Removes the database, all settings and temporary export files. */
    fun deleteAllData() {
        viewModelScope.launch {
            MonitorService.stop(c.context)
            withContext(Dispatchers.IO) {
                c.database.clearAllTables()
                File(c.context.cacheDir, "exports").deleteRecursively()
            }
            c.settingsRepository.clear()
            WidgetUpdater.updateAll(c.context)
        }
    }
}
