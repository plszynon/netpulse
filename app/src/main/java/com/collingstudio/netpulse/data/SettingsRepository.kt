package com.collingstudio.netpulse.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.npDataStore by preferencesDataStore(name = "netpulse_settings")

/** All user-configurable settings. Everything is stored locally with DataStore. */
data class AppSettings(
    val language: String = "system",          // system | pl | en
    val theme: String = "system",             // system | dark | light
    val notifyLost: Boolean = true,
    val notifyRestored: Boolean = true,
    val notifyMonitoring: Boolean = true,
    val monitorIntervalSec: Int = 5,
    val monitorHost: String = "1.1.1.1",
    val speedBaseUrl: String = "https://speed.cloudflare.com",
    val pingHost: String = "1.1.1.1",
    val downloadSeconds: Int = 8,
    val uploadSeconds: Int = 6,
    val parallelStreams: Int = 4,
    val publicIpUrl: String = "https://api.ipify.org",
)

class SettingsRepository(private val context: Context) {

    private object K {
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val notifyLost = booleanPreferencesKey("notify_lost")
        val notifyRestored = booleanPreferencesKey("notify_restored")
        val notifyMonitoring = booleanPreferencesKey("notify_monitoring")
        val monitorInterval = intPreferencesKey("monitor_interval")
        val monitorHost = stringPreferencesKey("monitor_host")
        val speedBaseUrl = stringPreferencesKey("speed_base_url")
        val pingHost = stringPreferencesKey("ping_host")
        val downloadSeconds = intPreferencesKey("download_seconds")
        val uploadSeconds = intPreferencesKey("upload_seconds")
        val streams = intPreferencesKey("parallel_streams")
        val publicIpUrl = stringPreferencesKey("public_ip_url")
    }

    val settings: Flow<AppSettings> = context.npDataStore.data.map { it.toSettings() }

    suspend fun settingsOnce(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.npDataStore.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    suspend fun clear() {
        context.npDataStore.edit { it.clear() }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            language = this[K.language] ?: d.language,
            theme = this[K.theme] ?: d.theme,
            notifyLost = this[K.notifyLost] ?: d.notifyLost,
            notifyRestored = this[K.notifyRestored] ?: d.notifyRestored,
            notifyMonitoring = this[K.notifyMonitoring] ?: d.notifyMonitoring,
            monitorIntervalSec = this[K.monitorInterval] ?: d.monitorIntervalSec,
            monitorHost = this[K.monitorHost] ?: d.monitorHost,
            speedBaseUrl = this[K.speedBaseUrl] ?: d.speedBaseUrl,
            pingHost = this[K.pingHost] ?: d.pingHost,
            downloadSeconds = this[K.downloadSeconds] ?: d.downloadSeconds,
            uploadSeconds = this[K.uploadSeconds] ?: d.uploadSeconds,
            parallelStreams = this[K.streams] ?: d.parallelStreams,
            publicIpUrl = this[K.publicIpUrl] ?: d.publicIpUrl,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[K.language] = s.language
        this[K.theme] = s.theme
        this[K.notifyLost] = s.notifyLost
        this[K.notifyRestored] = s.notifyRestored
        this[K.notifyMonitoring] = s.notifyMonitoring
        this[K.monitorInterval] = s.monitorIntervalSec
        this[K.monitorHost] = s.monitorHost
        this[K.speedBaseUrl] = s.speedBaseUrl
        this[K.pingHost] = s.pingHost
        this[K.downloadSeconds] = s.downloadSeconds
        this[K.uploadSeconds] = s.uploadSeconds
        this[K.streams] = s.parallelStreams
        this[K.publicIpUrl] = s.publicIpUrl
    }
}
