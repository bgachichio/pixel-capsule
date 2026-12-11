package org.gachichio.capsule.service

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService

/** Quick Settings tile: opens the capsule launcher (pinned apps, voice, memo, stopwatch). */
class CapsuleTile : TileService() {
    // On the lock screen the launcher waits for unlock: Memo, Voice and pinned apps are not for whoever holds the phone (red team U2).
    override fun onClick() { if (isLocked) unlockAndRun { open() } else open() }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated") // the Intent form runs only below API 34
    private fun open() {
        val i = Trampoline.intent(this, Trampoline.PANEL)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION") startActivityAndCollapse(i)
        }
    }
}
