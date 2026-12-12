package com.collingstudio.netpulse.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class NetworkInfoProvider(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun snapshot(): NetworkSnapshot {
        val network = cm.activeNetwork ?: return NetworkSnapshot.NONE
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkSnapshot.NONE
        val lp = cm.getLinkProperties(network)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return NetworkSnapshot(
            connected = hasInternet,
            validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            type = typeOf(caps),
            localAddresses = lp?.linkAddresses.orEmpty().mapNotNull { it.address.hostAddress?.substringBefore('%') },
            dnsServers = lp?.dnsServers.orEmpty().mapNotNull { it.hostAddress?.substringBefore('%') },
            interfaceName = lp?.interfaceName,
            domains = lp?.domains?.takeIf { it.isNotBlank() },
            downKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 },
            upKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 },
            capabilities = listOf(
                Capability("INTERNET", hasInternet),
                Capability("VALIDATED", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)),
                Capability("NOT_METERED", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)),
                Capability("NOT_ROAMING", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)),
                Capability("NOT_VPN", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)),
                Capability("NOT_RESTRICTED", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)),
            ),
        )
    }

    private fun typeOf(caps: NetworkCapabilities): ConnType = when {
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnType.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnType.MOBILE
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnType.ETHERNET
        caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnType.VPN
        else -> ConnType.OTHER
    }

    /** Emits a fresh snapshot whenever the default network or its properties change. */
    fun changes(): Flow<NetworkSnapshot> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(snapshot()) }
            override fun onLost(network: Network) {
                val active = cm.activeNetwork
                trySend(if (active == null || active == network) NetworkSnapshot.NONE else snapshot())
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) { trySend(snapshot()) }
            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) { trySend(snapshot()) }
        }
        trySend(snapshot())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.conflate()

    /** Public IP lookup. Contacts the configured service ONLY when called (user-initiated). */
    suspend fun publicIp(client: OkHttpClient, url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).header("Accept", "text/plain").build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use Result.failure(IOException("HTTP ${resp.code}"))
                val body = resp.body?.string()?.trim().orEmpty()
                if (body.isEmpty() || body.length > 64) Result.failure(IOException("Unexpected response"))
                else Result.success(body)
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }
}
