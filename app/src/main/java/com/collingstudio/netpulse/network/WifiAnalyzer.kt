package com.collingstudio.netpulse.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.delay

data class WifiStatus(
    val enabled: Boolean,
    val connected: Boolean,
    val ssid: String?,
    val bssid: String?,
    val rssiDbm: Int?,
    val frequencyMhz: Int?,
    val channel: Int?,
    val band: String?,
    val linkSpeedMbps: Int?,
)

data class WifiAp(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: String,
)

object WifiChannels {
    fun channelFor(freqMhz: Int): Int = when {
        freqMhz == 2484 -> 14
        freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
        freqMhz in 5000..5895 -> (freqMhz - 5000) / 5
        freqMhz in 5925..7125 -> (freqMhz - 5950) / 5
        else -> -1
    }

    fun bandFor(freqMhz: Int): String = when {
        freqMhz < 3000 -> "2.4 GHz"
        freqMhz < 5925 -> "5 GHz"
        else -> "6 GHz"
    }
}

@Suppress("DEPRECATION")
class WifiAnalyzer(context: Context) {
    private val appContext = context.applicationContext
    private val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val location = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    /** Android only reveals SSID/BSSID and scan results when location permission is granted. */
    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun locationServicesEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(location)

    fun status(): WifiStatus {
        val enabled = wifi.isWifiEnabled
        val info = try { wifi.connectionInfo } catch (e: SecurityException) { null }
        val connected = enabled && info != null && info.networkId != -1
        if (!connected || info == null) {
            return WifiStatus(enabled, false, null, null, null, null, null, null, null)
        }
        val freq = info.frequency.takeIf { it > 0 }
        return WifiStatus(
            enabled = true,
            connected = true,
            ssid = info.ssid?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != "<unknown ssid>" },
            bssid = info.bssid?.takeIf { it != "02:00:00:00:00:00" },
            rssiDbm = info.rssi.takeIf { it > -127 },
            frequencyMhz = freq,
            channel = freq?.let { WifiChannels.channelFor(it) }?.takeIf { it > 0 },
            band = freq?.let { WifiChannels.bandFor(it) },
            linkSpeedMbps = info.linkSpeed.takeIf { it > 0 },
        )
    }

    /** Requests a scan (throttled by Android) and returns whatever results the system holds. */
    suspend fun scan(): List<WifiAp> {
        if (!hasLocationPermission()) return emptyList()
        try { wifi.startScan() } catch (e: SecurityException) { /* use cached results */ }
        delay(2500)
        val results = try { wifi.scanResults } catch (e: SecurityException) { emptyList() }
        return results.map {
            WifiAp(
                ssid = it.SSID.orEmpty(),
                bssid = it.BSSID.orEmpty(),
                rssiDbm = it.level,
                frequencyMhz = it.frequency,
                channel = WifiChannels.channelFor(it.frequency),
                band = WifiChannels.bandFor(it.frequency),
            )
        }.sortedByDescending { it.rssiDbm }
    }
}
