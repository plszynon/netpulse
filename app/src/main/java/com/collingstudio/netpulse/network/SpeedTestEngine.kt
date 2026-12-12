package com.collingstudio.netpulse.network

import com.collingstudio.netpulse.data.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random

enum class SpeedPhase { IDLE, PING, DOWNLOAD, UPLOAD, DONE, FAILED }
enum class SpeedError { NO_CONNECTION, PING_FAILED, DOWNLOAD_FAILED, UPLOAD_FAILED, UNKNOWN }

data class SpeedTestConfig(
    val baseUrl: String,
    val pingHost: String,
    val pingPort: Int = 443,
    val pingCount: Int = 10,
    val downloadSeconds: Int,
    val uploadSeconds: Int,
    val streams: Int,
)

fun AppSettings.toSpeedConfig() = SpeedTestConfig(
    baseUrl = speedBaseUrl,
    pingHost = pingHost,
    downloadSeconds = downloadSeconds.coerceIn(3, 30),
    uploadSeconds = uploadSeconds.coerceIn(3, 30),
    streams = parallelStreams.coerceIn(1, 8),
)

data class SpeedTestProgress(
    val phase: SpeedPhase = SpeedPhase.IDLE,
    val progress: Float = 0f,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val lossPercent: Double? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val liveMbps: Double = 0.0,
    val server: String = "",
    val elapsedMs: Long = 0,
    val error: SpeedError? = null,
    val errorDetail: String? = null,
)

private class StepFailure(val error: SpeedError, detail: String?) : Exception(detail)

/**
 * Real, bounded measurements only. Nothing here is simulated:
 *  - ping/jitter/loss: TCP handshake probes against the configured host
 *  - download: parallel streaming GETs (25 MB per request) for a fixed time window
 *  - upload: parallel POSTs of growing, bounded bodies for a fixed time window
 */
class SpeedTestEngine(private val client: OkHttpClient, private val pinger: PingTester = PingTester()) {

    suspend fun run(cfg: SpeedTestConfig, onUpdate: (SpeedTestProgress) -> Unit): SpeedTestProgress {
        val t0 = System.nanoTime()
        var cur = SpeedTestProgress(phase = SpeedPhase.PING, server = hostLabel(cfg.baseUrl))
        fun push(next: SpeedTestProgress): SpeedTestProgress {
            cur = next.copy(elapsedMs = (System.nanoTime() - t0) / 1_000_000)
            onUpdate(cur)
            return cur
        }
        push(cur)
        try {
            val ping = try {
                pinger.tcpPing(cfg.pingHost, cfg.pingPort, cfg.pingCount) { i, _ ->
                    push(cur.copy(progress = 0.2f * (i + 1) / cfg.pingCount))
                }
            } catch (e: IOException) {
                throw StepFailure(SpeedError.PING_FAILED, e.message)
            }
            if (ping.received == 0) throw StepFailure(SpeedError.PING_FAILED, "no replies from ${cfg.pingHost}")

            push(cur.copy(
                phase = SpeedPhase.DOWNLOAD, progress = 0.2f,
                pingMs = ping.avgMs, jitterMs = ping.jitterMs, lossPercent = ping.lossPercent,
            ))
            val down = try {
                measureDownload(cfg) { live, frac, label ->
                    push(cur.copy(liveMbps = live, progress = 0.2f + 0.4f * frac, server = label ?: cur.server))
                }
            } catch (e: IOException) {
                throw StepFailure(SpeedError.DOWNLOAD_FAILED, e.message)
            }

            push(cur.copy(phase = SpeedPhase.UPLOAD, progress = 0.6f, downloadMbps = down, liveMbps = 0.0))
            val up = try {
                measureUpload(cfg) { live, frac ->
                    push(cur.copy(liveMbps = live, progress = 0.6f + 0.4f * frac))
                }
            } catch (e: IOException) {
                throw StepFailure(SpeedError.UPLOAD_FAILED, e.message)
            }

            push(cur.copy(phase = SpeedPhase.DONE, progress = 1f, uploadMbps = up, liveMbps = 0.0))
        } catch (e: CancellationException) {
            throw e
        } catch (e: StepFailure) {
            push(cur.copy(phase = SpeedPhase.FAILED, error = e.error, errorDetail = e.message, liveMbps = 0.0))
        } catch (e: Exception) {
            push(cur.copy(phase = SpeedPhase.FAILED, error = SpeedError.UNKNOWN, errorDetail = e.message, liveMbps = 0.0))
        }
        return cur
    }

    private fun hostLabel(baseUrl: String) = baseUrl.toHttpUrlOrNull()?.host ?: baseUrl

    // ---------------------------------------------------------------- download

    private suspend fun measureDownload(
        cfg: SpeedTestConfig,
        onLive: (mbps: Double, fraction: Float, serverLabel: String?) -> Unit,
    ): Double = withContext(Dispatchers.IO) {
        val total = AtomicLong(0)
        val stop = AtomicBoolean(false)
        val lastError = AtomicReference<String?>(null)
        val serverLabel = AtomicReference<String?>(null)
        val url = cfg.baseUrl.trimEnd('/') + "/__down?bytes=25000000"
        val startNs = System.nanoTime()
        val durNs = cfg.downloadSeconds * 1_000_000_000L
        val warmNs = minOf(1_000_000_000L, durNs / 4)
        var markNs = 0L
        var markBytes = -1L

        coroutineScope {
            val workers = List(cfg.streams) {
                launch { downloadWorker(url, total, stop, lastError, serverLabel, cfg.baseUrl) }
            }
            while (isActive) {
                delay(150)
                val now = System.nanoTime()
                val elapsed = now - startNs
                if (markBytes < 0 && elapsed >= warmNs) { markNs = now; markBytes = total.get() }
                val live = if (markBytes >= 0 && now > markNs)
                    (total.get() - markBytes) * 8.0 / ((now - markNs) / 1e9) / 1e6 else 0.0
                onLive(live, (elapsed.toFloat() / durNs).coerceIn(0f, 1f), serverLabel.get())
                if (elapsed >= durNs || workers.all { !it.isActive }) break
            }
            stop.set(true)
            workers.joinAll()
        }

        val endNs = System.nanoTime()
        val bytes = total.get()
        if (bytes == 0L) throw IOException(lastError.get() ?: "no data received")
        val (windowBytes, windowNs) =
            if (markBytes >= 0 && endNs > markNs) (bytes - markBytes) to (endNs - markNs) else bytes to (endNs - startNs)
        windowBytes * 8.0 / (windowNs / 1e9) / 1e6
    }

    private suspend fun downloadWorker(
        url: String,
        total: AtomicLong,
        stop: AtomicBoolean,
        lastError: AtomicReference<String?>,
        serverLabel: AtomicReference<String?>,
        baseUrl: String,
    ) {
        val ctx = currentCoroutineContext()
        val buf = ByteArray(64 * 1024)
        try {
            while (!stop.get()) {
                ctx.ensureActive()
                val call = client.newCall(Request.Builder().url(url).header("Cache-Control", "no-store").build())
                try {
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        resp.header("cf-meta-colo")?.let { colo ->
                            serverLabel.compareAndSet(null, "${hostLabel(baseUrl)} ($colo)")
                        }
                        val src = resp.body?.source() ?: throw IOException("empty response body")
                        while (!stop.get()) {
                            ctx.ensureActive()
                            val n = src.read(buf)
                            if (n < 0) break
                            total.addAndGet(n.toLong())
                        }
                    }
                } finally {
                    call.cancel()
                }
            }
        } catch (e: IOException) {
            lastError.set(e.message ?: e.javaClass.simpleName)
        }
    }

    // ------------------------------------------------------------------ upload

    private suspend fun measureUpload(
        cfg: SpeedTestConfig,
        onLive: (mbps: Double, fraction: Float) -> Unit,
    ): Double = withContext(Dispatchers.IO) {
        val written = AtomicLong(0)
        val completed = AtomicLong(0)
        val lastDoneNs = AtomicLong(0)
        val stop = AtomicBoolean(false)
        val lastError = AtomicReference<String?>(null)
        val activeCalls: MutableSet<Call> = ConcurrentHashMap.newKeySet()
        val url = cfg.baseUrl.trimEnd('/') + "/__up"
        val startNs = System.nanoTime()
        val durNs = cfg.uploadSeconds * 1_000_000_000L

        coroutineScope {
            val workers = List(cfg.streams) {
                launch { uploadWorker(url, written, completed, lastDoneNs, stop, lastError, activeCalls) }
            }
            while (isActive) {
                delay(150)
                val elapsed = System.nanoTime() - startNs
                val live = written.get() * 8.0 / (elapsed / 1e9) / 1e6
                onLive(live, (elapsed.toFloat() / durNs).coerceIn(0f, 1f))
                if (elapsed >= durNs || workers.all { !it.isActive }) break
            }
            stop.set(true)
            activeCalls.forEach { it.cancel() } // never wait for a slow in-flight body
            workers.joinAll()
        }

        val bytes = completed.get()
        val endNs = lastDoneNs.get()
        if (bytes == 0L || endNs <= startNs) throw IOException(lastError.get() ?: "upload did not complete")
        bytes * 8.0 / ((endNs - startNs) / 1e9) / 1e6
    }

    private suspend fun uploadWorker(
        url: String,
        written: AtomicLong,
        completed: AtomicLong,
        lastDoneNs: AtomicLong,
        stop: AtomicBoolean,
        lastError: AtomicReference<String?>,
        activeCalls: MutableSet<Call>,
    ) {
        val ctx = currentCoroutineContext()
        var size = 256L * 1024
        try {
            while (!stop.get()) {
                ctx.ensureActive()
                val call = client.newCall(Request.Builder().url(url).post(RandomBody(size, written)).build())
                activeCalls.add(call)
                try {
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        resp.body?.bytes()
                    }
                    completed.addAndGet(size)
                    lastDoneNs.set(System.nanoTime())
                    size = minOf(size * 2, MAX_UPLOAD_CHUNK)
                } finally {
                    activeCalls.remove(call)
                }
            }
        } catch (e: IOException) {
            if (!stop.get()) lastError.set(e.message ?: e.javaClass.simpleName)
        }
    }

    private class RandomBody(private val size: Long, private val counter: AtomicLong) : RequestBody() {
        private val chunk = ByteArray(16 * 1024).also { Random.nextBytes(it) }
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength() = size
        override fun writeTo(sink: BufferedSink) {
            var left = size
            while (left > 0) {
                val n = minOf(left, chunk.size.toLong()).toInt()
                sink.write(chunk, 0, n)
                counter.addAndGet(n.toLong())
                left -= n
            }
        }
    }

    private companion object {
        const val MAX_UPLOAD_CHUNK = 2L * 1024 * 1024
    }
}
