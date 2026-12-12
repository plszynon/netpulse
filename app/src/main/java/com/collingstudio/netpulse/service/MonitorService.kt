package com.collingstudio.netpulse.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.collingstudio.netpulse.NetPulseApp
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.network.LinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the live monitor alive while the user has it switched on.
 * It is only ever started from the visible UI (Android 12+ background-start rules) and is
 * not sticky: if Android kills the process, monitoring stays off until the user restarts it.
 */
class MonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as NetPulseApp).container
        val notification: Notification = container.notifications.monitorNotification(getString(R.string.monitor_notif_starting))
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        else ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        ServiceCompat.startForeground(this, NotificationHelper.ID_MONITOR, notification, type)

        container.connectivityMonitor.start()
        watcher?.cancel()
        watcher = scope.launch {
            combine(container.connectivityMonitor.state, container.settingsRepository.settings) { st, cfg -> st to cfg }
                .collect { (st, cfg) ->
                    val text = if (!cfg.notifyMonitoring) getString(R.string.monitor_notif_active) else when (st.link) {
                        LinkState.ONLINE -> getString(R.string.monitor_notif_online)
                        LinkState.OFFLINE -> getString(R.string.monitor_notif_offline)
                        LinkState.UNKNOWN -> getString(R.string.monitor_notif_starting)
                    }
                    container.notifications.updateMonitor(text)
                }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        (application as NetPulseApp).container.connectivityMonitor.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }
    }
}
