package org.gachichio.capsule.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import org.gachichio.capsule.R

/** The ongoing notification Android requires for a microphone or location service, with a Stop button. */
object Notifications {
    private const val CHANNEL = "running"

    fun ongoing(svc: Service, title: String, stopAction: String): Notification {
        val nm = svc.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, svc.getString(R.string.channel_running), NotificationManager.IMPORTANCE_LOW))
        }
        val stop = PendingIntent.getService(svc, stopAction.hashCode(),
            Intent(svc, svc.javaClass).setAction(stopAction), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(svc, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_capsule)
            .setContentTitle(title)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(Notification.Action.Builder(null, svc.getString(R.string.stop), stop).build())
            .build()
    }

    fun stopIntent(ctx: Context, cls: Class<*>, action: String) = Intent(ctx, cls).setAction(action)
}
