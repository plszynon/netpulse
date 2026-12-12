package com.collingstudio.netpulse.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.collingstudio.netpulse.MainActivity
import com.collingstudio.netpulse.R

class NotificationHelper(private val context: Context) {

    fun createChannels() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MONITOR, context.getString(R.string.channel_monitor), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun monitorNotification(text: String): Notification =
        NotificationCompat.Builder(context, CH_MONITOR)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    private fun canNotify() = NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    fun updateMonitor(text: String) {
        if (canNotify()) NotificationManagerCompat.from(context).notify(ID_MONITOR, monitorNotification(text))
    }

    /** Fixed notification IDs make repeated events replace each other instead of piling up. */
    @SuppressLint("MissingPermission")
    fun notifyLost() {
        if (!canNotify()) return
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(ID_RESTORED)
        nm.notify(
            ID_LOST,
            NotificationCompat.Builder(context, CH_ALERTS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notif_lost_title))
                .setContentText(context.getString(R.string.notif_lost_text))
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        )
    }

    @SuppressLint("MissingPermission")
    fun notifyRestored(outageMs: Long) {
        if (!canNotify()) return
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(ID_LOST)
        val seconds = (outageMs / 1000).coerceAtLeast(1)
        nm.notify(
            ID_RESTORED,
            NotificationCompat.Builder(context, CH_ALERTS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notif_restored_title))
                .setContentText(context.getString(R.string.notif_restored_text, seconds))
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .setTimeoutAfter(120_000)
                .build()
        )
    }

    companion object {
        const val CH_ALERTS = "alerts"
        const val CH_MONITOR = "monitor"
        const val ID_MONITOR = 1000
        const val ID_LOST = 1001
        const val ID_RESTORED = 1002
    }
}
