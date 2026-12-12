package com.collingstudio.netpulse.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.collingstudio.netpulse.MainActivity
import com.collingstudio.netpulse.NetPulseApp
import com.collingstudio.netpulse.R
import com.collingstudio.netpulse.network.ConnType
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val bgColor = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF161618))
private val fgColor = ColorProvider(day = Color(0xFF141416), night = Color(0xFFF2F2F3))
private val mutedColor = ColorProvider(day = Color(0xFF6B6B72), night = Color(0xFFA0A0A8))
private val redColor = ColorProvider(day = Color(0xFFE5262F), night = Color(0xFFFF4B54))
private val greenColor = ColorProvider(day = Color(0xFF1E9E55), night = Color(0xFF3DDC84))

private fun Context.container() = (applicationContext as NetPulseApp).container

private fun connLabel(context: Context, type: ConnType): String = context.getString(
    when (type) {
        ConnType.WIFI -> R.string.conn_wifi
        ConnType.MOBILE -> R.string.conn_mobile
        ConnType.ETHERNET -> R.string.conn_ethernet
        ConnType.VPN -> R.string.conn_vpn
        ConnType.OTHER -> R.string.conn_other
        ConnType.NONE -> R.string.conn_none
    }
)

object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        try {
            NetworkStatusWidget().updateAll(context)
            LastSpeedTestWidget().updateAll(context)
        } catch (e: Exception) { /* widgets are optional */ }
    }

    suspend fun updateStatus(context: Context) {
        try { NetworkStatusWidget().updateAll(context) } catch (e: Exception) { /* widgets are optional */ }
    }
}

class RefreshWidgetsCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetUpdater.updateAll(context)
    }
}

class NetworkStatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = context.container().networkInfoProvider.snapshot()
        val monitoring = context.container().connectivityMonitor.state.value.running
        val title = context.getString(R.string.app_name)
        val statusText = context.getString(
            when {
                !snap.connected -> R.string.status_offline
                snap.validated -> R.string.status_online
                else -> R.string.status_limited
            }
        )
        val detail = connLabel(context, snap.type)
        val ip = snap.localAddresses.firstOrNull { !it.contains(':') } ?: snap.localAddresses.firstOrNull() ?: "—"
        val monitorText = context.getString(if (monitoring) R.string.widget_monitor_on else R.string.widget_monitor_off)
        val refresh = context.getString(R.string.widget_refresh)

        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize().background(bgColor).cornerRadius(20.dp).padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = TextStyle(color = redColor, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text(refresh, style = TextStyle(color = mutedColor, fontSize = 12.sp),
                        modifier = GlanceModifier.clickable(actionRunCallback<RefreshWidgetsCallback>()))
                }
                Spacer(GlanceModifier.height(8.dp))
                Text(statusText, style = TextStyle(color = if (snap.connected) greenColor else redColor, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.height(4.dp))
                Text("$detail · $ip", style = TextStyle(color = fgColor, fontSize = 13.sp))
                Spacer(GlanceModifier.height(2.dp))
                Text(monitorText, style = TextStyle(color = mutedColor, fontSize = 12.sp))
            }
        }
    }
}

class LastSpeedTestWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val last = context.container().historyRepository.getLatest()
        val title = context.getString(R.string.widget_last_title)
        val refresh = context.getString(R.string.widget_refresh)
        val empty = context.getString(R.string.widget_no_tests)
        val fmt = { v: Double -> String.format(Locale.getDefault(), if (v >= 100) "%.0f" else "%.1f", v) }

        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize().background(bgColor).cornerRadius(20.dp).padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = TextStyle(color = redColor, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text(refresh, style = TextStyle(color = mutedColor, fontSize = 12.sp),
                        modifier = GlanceModifier.clickable(actionRunCallback<RefreshWidgetsCallback>()))
                }
                Spacer(GlanceModifier.height(8.dp))
                if (last == null) {
                    Text(empty, style = TextStyle(color = fgColor, fontSize = 14.sp))
                } else {
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Text("↓ ${fmt(last.downloadMbps)}", style = TextStyle(color = fgColor, fontSize = 20.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.width(14.dp))
                        Text("↑ ${fmt(last.uploadMbps)}", style = TextStyle(color = fgColor, fontSize = 20.sp, fontWeight = FontWeight.Bold))
                    }
                    Spacer(GlanceModifier.height(2.dp))
                    Text("Mbps · ${String.format(Locale.getDefault(), "%.0f", last.pingMs)} ms", style = TextStyle(color = mutedColor, fontSize = 12.sp))
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault()).format(Date(last.timestamp)),
                        style = TextStyle(color = mutedColor, fontSize = 12.sp),
                    )
                }
            }
        }
    }
}

class NetworkStatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NetworkStatusWidget()
}

class LastSpeedTestWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LastSpeedTestWidget()
}
