package com.collingstudio.netpulse

import android.content.Context
import androidx.room.Room
import com.collingstudio.netpulse.data.HistoryRepository
import com.collingstudio.netpulse.data.NetPulseDatabase
import com.collingstudio.netpulse.data.SettingsRepository
import com.collingstudio.netpulse.network.ConnectivityMonitor
import com.collingstudio.netpulse.network.DnsDiagnostics
import com.collingstudio.netpulse.network.NetworkInfoProvider
import com.collingstudio.netpulse.network.PingTester
import com.collingstudio.netpulse.network.SpeedTestEngine
import com.collingstudio.netpulse.network.SpeedTestRunner
import com.collingstudio.netpulse.network.TracerouteEngine
import com.collingstudio.netpulse.network.WifiAnalyzer
import com.collingstudio.netpulse.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Tiny manual dependency container (no DI framework needed for an app this size). */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: NetPulseDatabase by lazy {
        Room.databaseBuilder(context, NetPulseDatabase::class.java, "netpulse.db").build()
    }
    val settingsRepository by lazy { SettingsRepository(context) }
    val historyRepository by lazy { HistoryRepository(database.speedTestDao()) }

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    val networkInfoProvider by lazy { NetworkInfoProvider(context) }
    val pinger by lazy { PingTester() }
    val speedTestEngine by lazy { SpeedTestEngine(httpClient, pinger) }
    val speedTestRunner by lazy {
        SpeedTestRunner(context, appScope, speedTestEngine, settingsRepository, networkInfoProvider, historyRepository)
    }
    val dnsDiagnostics by lazy { DnsDiagnostics(networkInfoProvider, pinger) }
    val tracerouteEngine by lazy { TracerouteEngine() }
    val wifiAnalyzer by lazy { WifiAnalyzer(context) }
    val notifications by lazy { NotificationHelper(context) }
    val connectivityMonitor by lazy {
        ConnectivityMonitor(context, appScope, settingsRepository, networkInfoProvider, pinger, notifications)
    }
}
