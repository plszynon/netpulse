package com.collingstudio.netpulse.network

import android.content.Context
import com.collingstudio.netpulse.data.HistoryRepository
import com.collingstudio.netpulse.data.SettingsRepository
import com.collingstudio.netpulse.data.SpeedTestEntity
import com.collingstudio.netpulse.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** App-scoped runner so the Home button and the Speed Test screen share one running test. */
class SpeedTestRunner(
    private val context: Context,
    private val scope: CoroutineScope,
    private val engine: SpeedTestEngine,
    private val settings: SettingsRepository,
    private val provider: NetworkInfoProvider,
    private val history: HistoryRepository,
) {
    private val _state = MutableStateFlow(SpeedTestProgress())
    val state: StateFlow<SpeedTestProgress> = _state.asStateFlow()
    private var job: Job? = null

    val isRunning: Boolean get() = job?.isActive == true

    fun start() {
        if (isRunning) return
        _state.value = SpeedTestProgress(phase = SpeedPhase.PING)
        job = scope.launch {
            val snapshot = provider.snapshot()
            if (!snapshot.connected) {
                _state.value = SpeedTestProgress(phase = SpeedPhase.FAILED, error = SpeedError.NO_CONNECTION)
                return@launch
            }
            val cfg = settings.settings.first().toSpeedConfig()
            val startedAt = System.currentTimeMillis()
            val result = engine.run(cfg) { _state.value = it }
            if (result.phase == SpeedPhase.DONE) {
                history.insert(
                    SpeedTestEntity(
                        timestamp = startedAt,
                        downloadMbps = result.downloadMbps ?: 0.0,
                        uploadMbps = result.uploadMbps ?: 0.0,
                        pingMs = result.pingMs ?: 0.0,
                        jitterMs = result.jitterMs ?: 0.0,
                        packetLossPercent = result.lossPercent ?: 0.0,
                        connectionType = snapshot.type.key,
                        server = result.server,
                        durationMs = result.elapsedMs,
                    )
                )
                WidgetUpdater.updateAll(context)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = SpeedTestProgress()
    }

    fun reset() {
        if (!isRunning) _state.value = SpeedTestProgress()
    }
}
