package org.gachichio.capsule.service

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService

/** Quick Settings tile: opens the capsule launcher (pinned apps, voice, memo, stopwatch). */
class CapsuleTile : TileService() {
    override fun onClick() {
        val i = Trampoline.intent(this, Trampoline.PANEL)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION") startActivityAndCollapse(i)
        }
    }
}
