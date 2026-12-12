package com.collingstudio.netpulse.network

import android.content.Context
import com.collingstudio.netpulse.data.SettingsRepository
import com.collingstudio.netpulse.service.NotificationHelper
import com.collingstudio.netpulse.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class LinkState { UNKNOWN, ONLINE, OFFLINE }
enum class MonitorEventType { STARTED, STOPPED, LOST, RESTORED }

data class MonitorEvent(val timestamp: Long, val type: MonitorEventType, val outageMs: Long? = null)
data class LatencySample(val timestamp: Long, val ms: Double?)

data class MonitorState(
    val running: Boolean = false,
    val link: LinkState = LinkState.UNKNOWN,
    val connType: ConnType = ConnType.NONE,
    val sinceMs: Long? = null,
    val events: List<MonitorEvent> = emptyList(),
    val samples: List<LatencySample> = emptyList(),
    val outages: Int = 0,
)

/**
 * Detects connection loss/recovery from two signals: the system's default-network callback
 * (instant) and periodic TCP probes (catches outages the OS has not noticed yet).
 * All state mutation happens on the main thread, so no locks are needed.
 */
class ConnectivityMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val provider: NetworkInfoProvider,
    private val pinger: PingTester,
    private val notifier: NotificationHelper,
) {
    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state.asStateFlow()
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.Main) {
            val now0 = System.currentTimeMillis()
            var present = provider.snapshot().connected
            var failures = 0
            var probed = false
            val kick = Channel<Unit>(Channel.CONFLATED)

            _state.value = MonitorState(
                running = true,
                connType = provider.snapshot().type,
                events = listOf(MonitorEvent(now0, MonitorEventType.STARTED)),
            )

            suspend fun transition(new: LinkState) {
                val old = _state.value.link
                if (new == old) return
                val now = System.currentTimeMillis()
                val cfg = settings.settings.first()
                when {
                    new == LinkState.OFFLINE -> {
                        _state.update {
                            it.copy(
                                events = (it.events + MonitorEvent(now, MonitorEventType.LOST)).takeLast(MAX_EVENTS),
                                outages = it.outages + 1,
                            )
                        }
                        if (cfg.notifyLost) notifier.notifyLost()
                    }
                    new == LinkState.ONLINE && old == LinkState.OFFLINE -> {
                        val outage = now - (_state.value.sinceMs ?: now)
                        _state.update {
                            it.copy(events = (it.events + MonitorEvent(now, MonitorEventType.RESTORED, outage)).takeLast(MAX_EVENTS))
                        }
                        if (cfg.notifyRestored) notifier.notifyRestored(outage)
                    }
                }
                _state.update { it.copy(link = new, sinceMs = now) }
                WidgetUpdater.updateStatus(context)
            }

            suspend fun evaluate() {
                when {
                    !present || failures >= FAIL_THRESHOLD -> transition(LinkState.OFFLINE)
                    probed && failures == 0 -> transition(LinkState.ONLINE)
                }
            }

            launch {
                provider.changes().collect { snap ->
                    val wasPresent = present
                    present = snap.connected
                    _state.update { it.copy(connType = snap.type) }
                    if (present && !wasPresent) { failures = 0; probed = false }
                    evaluate()
                    kick.trySend(Unit)
                }
            }

            while (isActive) {
                val cfg = settings.settings.first()
                var ms: Double? = null
                if (present) {
                    ms = pinger.probeHost(cfg.monitorHost, 443, 2000)
                    if (ms != null) { failures = 0; probed = true } else failures++
                }
                val sample = LatencySample(System.currentTimeMillis(), ms)
                _state.update { it.copy(samples = (it.samples + sample).takeLast(MAX_SAMPLES)) }
                evaluate()
                withTimeoutOrNull(cfg.monitorIntervalSec.coerceIn(2, 300) * 1000L) { kick.receive() }
                // short pause so a burst of network callbacks cannot cause a probe storm
                delay(300)
            }
        }
    }

    fun stop() {
        val j = job ?: return
        j.cancel()
        job = null
        _state.update {
            it.copy(
                running = false,
                events = (it.events + MonitorEvent(System.currentTimeMillis(), MonitorEventType.STOPPED)).takeLast(MAX_EVENTS),
            )
        }
    }

    private companion object {
        const val FAIL_THRESHOLD = 2
        const val MAX_SAMPLES = 120
        const val MAX_EVENTS = 100
    }
}
