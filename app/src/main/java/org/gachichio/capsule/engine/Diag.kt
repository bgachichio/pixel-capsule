package org.gachichio.capsule.engine

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The one error path (critic F6): every failure is logged here and counted on the About screen.
 * On-device only, 200 lines, never notification text (callers pass a package name or a reason, not content).
 */
object Diag {
    private const val MAX = 200
    private val lines = ArrayDeque<String>()
    private val _problems = MutableStateFlow(0)
    val problems: StateFlow<Int> = _problems

    @Synchronized fun warn(where: String, what: String, e: Throwable? = null) {
        val line = "${System.currentTimeMillis()} $where: $what" + (e?.let { " (${it.javaClass.simpleName})" } ?: "")
        Log.w("Capsule", line)
        if (lines.size >= MAX) lines.removeFirst()
        lines.addLast(line)
        _problems.value = _problems.value + 1
    }

    /** A fact worth keeping for diagnosis that is not a problem (geometry readings, for example). Not counted. */
    @Synchronized fun info(where: String, what: String) {
        val line = "${System.currentTimeMillis()} $where: $what"
        Log.i("Capsule", line)
        if (lines.size >= MAX) lines.removeFirst()
        lines.addLast(line)
    }

    @Synchronized fun snapshot(): List<String> = lines.toList()
    /** For the Copy button: package names become <app>, so the clipboard never says which apps were active (red team F8). */
    @Synchronized fun snapshotRedacted(): List<String> = lines.map { it.replace(PKG, "<app>") }
    private val PKG = Regex("""\b[a-z][a-z0-9_]*(\.[a-z0-9_]+){1,}\b""")

    @Synchronized fun clear() { lines.clear(); _problems.value = 0 }
}

/**
 * Run [block]; on failure log it and return null. Never swallow silently. Catches checked Android exceptions
 * too (PendingIntent.CanceledException, CameraAccessException, NameNotFoundException, IOException: critic C1-C5),
 * but never coroutine cancellation.
 */
inline fun <T> guarded(where: String, block: () -> T): T? = try { block() } catch (e: kotlin.coroutines.cancellation.CancellationException) {
    throw e
} catch (e: SecurityException) {
    Diag.warn(where, "permission missing", e); null
} catch (e: Exception) {
    Diag.warn(where, "failed", e); null
}
