package com.collingstudio.netpulse.network

import com.collingstudio.netpulse.data.HostValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class TraceError { INVALID_HOST, UNRESOLVED, TOOL_UNAVAILABLE, UNKNOWN }
class TraceFailure(val kind: TraceError) : Exception(kind.name)

/** One traceroute line. [address] is null for a timeout ("*"). [last] marks the end of the trace. */
data class TraceHop(val ttl: Int, val address: String?, val rttMs: Double?, val last: Boolean) {
    val timedOut: Boolean get() = address == null
}

object TracerouteParser {
    private val fromRegex = Regex("""(?i)from\s+(?:[^\s(]+\s+\()?([0-9a-f.:]+)""")
    private val timeRegex = Regex("""(?i)time[=<]\s*([0-9]+(?:\.[0-9]+)?)\s*ms""")
    private val replyRegex = Regex("""(?i)\bbytes from\b""")

    fun looksLikeUsageError(output: String): Boolean {
        val o = output.lowercase()
        return o.contains("usage:") || o.contains("invalid option") || o.contains("unknown option")
    }

    /**
     * Parses the output of one `ping -c 1 -t <ttl>` run.
     * [wallMs] is the wall time of the process and [overheadMs] the measured process-spawn overhead.
     */
    fun parse(ttl: Int, output: String, wallMs: Double, destination: String, overheadMs: Double): TraceHop {
        val address = fromRegex.find(output)?.groupValues?.get(1)?.trim(':', '.')
        val replyTime = timeRegex.find(output)?.groupValues?.get(1)?.toDoubleOrNull()
        return when {
            replyRegex.containsMatchIn(output) && replyTime != null ->
                TraceHop(ttl, address ?: destination, replyTime, true)
            output.contains("exceeded", ignoreCase = true) && address != null ->
                TraceHop(ttl, address, (wallMs - overheadMs).coerceAtLeast(0.1), false)
            output.contains("unreachable", ignoreCase = true) && address != null ->
                TraceHop(ttl, address, null, true)
            else -> TraceHop(ttl, null, null, false)
        }
    }
}

/**
 * Android apps cannot open raw ICMP sockets, so each hop is probed with the system `ping`
 * binary and a limited TTL. Devices without a usable `ping -t` are reported as unsupported.
 */
class TracerouteEngine {

    fun trace(host: String, maxHops: Int, timeoutSec: Int): Flow<TraceHop> = flow {
        val h = host.trim()
        if (!HostValidator.isValid(h)) throw TraceFailure(TraceError.INVALID_HOST)
        val ip = withContext(Dispatchers.IO) {
            try { InetAddress.getByName(h).hostAddress } catch (e: UnknownHostException) { null }
        } ?: throw TraceFailure(TraceError.UNRESOLVED)

        val overhead = measureOverhead()
        for (ttl in 1..maxHops) {
            val hop = probe(ip, ttl, timeoutSec, overhead)
            emit(hop)
            if (hop.last) break
        }
    }.flowOn(Dispatchers.IO)

    private data class PingRun(val output: String, val wallMs: Double)

    private suspend fun runPing(ip: String, ttl: Int, timeoutSec: Int): PingRun {
        val cmd = listOf("ping", "-c", "1", "-W", timeoutSec.toString(), "-t", ttl.toString(), ip)
        val t0 = System.nanoTime()
        val process = try {
            ProcessBuilder(cmd).redirectErrorStream(true).start()
        } catch (e: IOException) {
            throw TraceFailure(TraceError.TOOL_UNAVAILABLE)
        }
        try {
            val out = runInterruptible(Dispatchers.IO) {
                if (process.waitFor(timeoutSec + 2L, TimeUnit.SECONDS)) process.inputStream.bufferedReader().readText() else ""
            }
            return PingRun(out, (System.nanoTime() - t0) / 1e6)
        } finally {
            process.destroyForcibly()
        }
    }

    private suspend fun measureOverhead(): Double = try {
        val run = runPing("127.0.0.1", 64, 1)
        val reported = Regex("""(?i)time[=<]\s*([0-9.]+)""").find(run.output)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        (run.wallMs - reported).coerceAtLeast(0.0)
    } catch (e: TraceFailure) {
        throw e
    } catch (e: Exception) {
        0.0
    }

    private suspend fun probe(ip: String, ttl: Int, timeoutSec: Int, overheadMs: Double): TraceHop {
        kotlin.coroutines.coroutineContext.ensureActive()
        val run = runPing(ip, ttl, timeoutSec)
        if (TracerouteParser.looksLikeUsageError(run.output)) throw TraceFailure(TraceError.TOOL_UNAVAILABLE)
        return TracerouteParser.parse(ttl, run.output, run.wallMs, ip, overheadMs)
    }
}
