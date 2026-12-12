package com.collingstudio.netpulse.data

import java.io.OutputStream
import java.time.Instant
import java.util.Locale

/** RFC 4180 style CSV writer for the speed test history. UTF-8, CRLF line endings. */
object CsvExporter {
    val HEADER = listOf(
        "id", "timestamp_utc", "download_mbps", "upload_mbps", "ping_ms",
        "jitter_ms", "packet_loss_percent", "connection_type", "server", "duration_ms",
    )

    fun escape(field: String): String {
        val needsQuotes = field.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
            field.startsWith(" ") || field.endsWith(" ")
        return if (needsQuotes) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    private fun num(v: Double) = String.format(Locale.ROOT, "%.2f", v)

    fun row(e: SpeedTestEntity): String = listOf(
        e.id.toString(),
        Instant.ofEpochMilli(e.timestamp).toString(),
        num(e.downloadMbps),
        num(e.uploadMbps),
        num(e.pingMs),
        num(e.jitterMs),
        num(e.packetLossPercent),
        e.connectionType,
        e.server,
        e.durationMs.toString(),
    ).joinToString(",") { escape(it) }

    fun toCsv(items: List<SpeedTestEntity>): String {
        val sb = StringBuilder()
        sb.append(HEADER.joinToString(",")).append("\r\n")
        items.forEach { sb.append(row(it)).append("\r\n") }
        return sb.toString()
    }

    fun write(out: OutputStream, items: List<SpeedTestEntity>) {
        out.write(toCsv(items).toByteArray(Charsets.UTF_8))
        out.flush()
    }
}
