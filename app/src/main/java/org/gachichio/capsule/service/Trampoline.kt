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
        // Invisible and untouchable, and alive ~0.8 s so the service reaches startForeground while we are
        // still in front (critic U3). Touches pass straight through to whatever is below.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        try {
            when (intent?.getStringExtra(EXTRA)) {
                // Re-checked here: a service started without its permission would crash on startForeground (C3).
                MEMO -> if (has(android.Manifest.permission.RECORD_AUDIO)) startForegroundService(Intent(this, MemoService::class.java))
                TRIP -> if (has(android.Manifest.permission.ACCESS_FINE_LOCATION)) startForegroundService(Intent(this, TripService::class.java))
                PANEL -> Engine.openPanel()
            }
        } catch (e: RuntimeException) {
            Diag.warn("trampoline", "could not start ${intent?.getStringExtra(EXTRA)}", e)
        }
        window.decorView.postDelayed({ finish(); @Suppress("DEPRECATION") overridePendingTransition(0, 0) }, 800)
    }

    private fun has(p: String) = checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA = "what"; const val MEMO = "memo"; const val TRIP = "trip"; const val PANEL = "panel"
        fun intent(ctx: Context, what: String) = Intent(ctx, Trampoline::class.java)
            .putExtra(EXTRA, what).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        fun go(ctx: Context, what: String) = ctx.startActivity(intent(ctx, what))
    }
}
