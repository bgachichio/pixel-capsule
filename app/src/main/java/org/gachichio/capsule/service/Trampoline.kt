package org.gachichio.capsule.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import org.gachichio.capsule.engine.Diag
import org.gachichio.capsule.engine.Engine

/**
 * An invisible activity that starts a microphone or location service. Android lets those start only while the
 * app is in front; this puts it in front for one frame. The accessibility service may launch it from the
 * background (a documented exemption for bound accessibility services). Also used by the Quick Settings tile,
 * so the shade collapses before the launcher opens.
 */
class Trampoline : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            when (intent?.getStringExtra(EXTRA)) {
                MEMO -> startForegroundService(Intent(this, MemoService::class.java))
                TRIP -> startForegroundService(Intent(this, TripService::class.java))
                PANEL -> Engine.openPanel()
            }
        } catch (e: RuntimeException) {
            Diag.warn("trampoline", "could not start ${intent?.getStringExtra(EXTRA)}", e)
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA = "what"; const val MEMO = "memo"; const val TRIP = "trip"; const val PANEL = "panel"
        fun intent(ctx: Context, what: String) = Intent(ctx, Trampoline::class.java)
            .putExtra(EXTRA, what).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        fun go(ctx: Context, what: String) = ctx.startActivity(intent(ctx, what))
    }
}
