package com.collingstudio.netpulse.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

data class PingStats(
    val sent: Int,
    val received: Int,
    val minMs: Double,
    val avgMs: Double,
    val maxMs: Double,
    val jitterMs: Double,
    val lossPercent: Double,
    val samples: List<Double?>,
)

object PingMath {
    /** [samples] holds the RTT of each probe in ms, or null for a lost probe. */
    fun stats(samples: List<Double?>): PingStats {
        val ok = samples.filterNotNull()
        val sent = samples.size
        if (ok.isEmpty()) {
            return PingStats(sent, 0, 0.0, 0.0, 0.0, 0.0, if (sent == 0) 0.0 else 100.0, samples)
        }
        var jitterSum = 0.0
        for (i in 1 until ok.size) jitterSum += abs(ok[i] - ok[i - 1])
        val jitter = if (ok.size > 1) jitterSum / (ok.size - 1) else 0.0
        return PingStats(
            sent = sent,
            received = ok.size,
            minMs = ok.min(),
            avgMs = ok.average(),
            maxMs = ok.max(),
            jitterMs = jitter,
            lossPercent = (sent - ok.size) * 100.0 / sent,
            samples = samples,
        )
    }
}

/**
 * Latency probe based on the TCP handshake time. Android apps cannot send raw ICMP,
 * and the TCP connect time is an honest, widely used RTT approximation.
 */
class PingTester {

    suspend fun tcpPing(
        host: String,
        port: Int,
        count: Int,
        timeoutMs: Int = 2000,
        intervalMs: Long = 150,
        onSample: (index: Int, rttMs: Double?) -> Unit = { _, _ -> },
    ): PingStats = withContext(Dispatchers.IO) {
        val address = InetAddress.getByName(host) // UnknownHostException is reported to the caller
        val samples = ArrayList<Double?>()
        for (i in 0 until count) {
            ensureActive()
            val rtt = probeOnce(address, port, timeoutMs)
            samples += rtt
            onSample(i, rtt)
            if (i < count - 1) delay(intervalMs)
        }
        PingMath.stats(samples)
    }

    /** Single probe including name resolution; null on any failure. */
    suspend fun probeHost(host: String, port: Int, timeoutMs: Int): Double? = withContext(Dispatchers.IO) {
        try {
            probeOnce(InetAddress.getByName(host), port, timeoutMs)
        } catch (e: IOException) {
            null
        }
    }

    private fun probeOnce(address: InetAddress, port: Int, timeoutMs: Int): Double? = try {
        Socket().use { socket ->
            val t0 = System.nanoTime()
            socket.connect(InetSocketAddress(address, port), timeoutMs)
            (System.nanoTime() - t0) / 1_000_000.0
        }
    } catch (e: IOException) {
        null
    }
}
