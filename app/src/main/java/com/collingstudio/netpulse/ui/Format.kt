package com.collingstudio.netpulse.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.network.ConnType
import java.text.DateFormat
import java.util.Date
import java.util.Locale

object Fmt {
    private fun f(pattern: String, v: Double) = String.format(Locale.getDefault(), pattern, v)

    fun mbps(v: Double?): String = when {
        v == null -> "—"
        v >= 100 -> f("%.0f", v)
        else -> f("%.1f", v)
    }

    fun ms(v: Double?): String = when {
        v == null -> "—"
        v >= 100 -> f("%.0f", v)
        else -> f("%.1f", v)
    }

    fun pct(v: Double?): String = if (v == null) "—" else f("%.0f", v)

    fun dateTime(ts: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()).format(Date(ts))

    fun time(ts: Long): String =
        DateFormat.getTimeInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(ts))

    fun seconds(ms: Long): String = f("%.1f s", ms / 1000.0)

    fun duration(ms: Long): String {
        val s = ms / 1000
        return when {
            s < 60 -> "${s}s"
            s < 3600 -> "${s / 60}m ${s % 60}s"
            else -> "${s / 3600}h ${(s % 3600) / 60}m"
        }
    }
}

@Composable
fun ConnType.label(): String = stringResource(
    when (this) {
        ConnType.WIFI -> R.string.conn_wifi
        ConnType.MOBILE -> R.string.conn_mobile
        ConnType.ETHERNET -> R.string.conn_ethernet
        ConnType.VPN -> R.string.conn_vpn
        ConnType.OTHER -> R.string.conn_other
        ConnType.NONE -> R.string.conn_none
    }
)
