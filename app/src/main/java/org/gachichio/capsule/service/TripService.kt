package org.gachichio.capsule.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import org.gachichio.capsule.engine.*
import org.gachichio.capsule.model.*

/** GPS speed in the capsule. Positions stay in memory; only speed and distance are shown, nothing is saved. */
class TripService : Service(), LocationListener {
    private var lm: LocationManager? = null
    private var last: Location? = null
    private var metres = 0.0
    private var startedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission") // checked by the Studio before the feature can be turned on; guarded here too
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { end(); return START_NOT_STICKY }
        if (lm != null) return START_NOT_STICKY
        startForeground(ID, Notifications.ongoing(this, "Showing trip speed", ACTION_STOP), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        startedAt = SystemElapsed.elapsedMs()
        val ok = guarded("trip.start") {
            lm = getSystemService(LocationManager::class.java).also {
                it.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
            }; true
        } ?: false
        if (!ok) { end(); return START_NOT_STICKY }
        publish(null)
        return START_NOT_STICKY
    }

    override fun onLocationChanged(l: Location) {
        // Ignore fixes worse than 30 m; they turn standing still into phantom distance.
        if (l.hasAccuracy() && l.accuracy > 30f) return
        last?.let { metres += it.distanceTo(l) }
        last = l
        publish(if (l.hasSpeed()) l.speed * 3.6f else null)
    }

    private fun publish(kmh: Float?) {
        ActivityBus.upsert(LiveActivity(KEY, Kind.TRIP, "", "Trip",
            detail = "%.1f km".format(metres / 1000), trailing = kmh?.let { "${it.toInt()} km/h" } ?: "GPS…",
            countUpFromElapsedMs = null, actions = listOf(Action.STOP), startedAtElapsedMs = startedAt))
    }

    private fun end() {
        guarded("trip.stop") { lm?.removeUpdates(this) }
        lm = null; last = null; metres = 0.0
        ActivityBus.remove(KEY)
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    override fun onDestroy() { if (lm != null) end(); super.onDestroy() }

    companion object {
        const val KEY = "trip"; private const val ID = 42; private const val ACTION_STOP = "stop"
        fun start(ctx: Context) = Trampoline.go(ctx, Trampoline.TRIP)
        fun stop(ctx: Context) { ctx.startService(Notifications.stopIntent(ctx, TripService::class.java, ACTION_STOP)) }
    }
}
