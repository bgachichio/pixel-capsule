package org.gachichio.capsule.engine

import android.os.SystemClock

/** Monotonic time only (critic F4): changing the wall clock never moves a countdown. Swappable in tests. */
fun interface Clock { fun elapsedMs(): Long }

object SystemElapsed : Clock { override fun elapsedMs(): Long = SystemClock.elapsedRealtime() }

fun formatMmSs(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000 // floor, as Android's own chip and Chronometer do (seen 1 s apart on the Pixel)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
