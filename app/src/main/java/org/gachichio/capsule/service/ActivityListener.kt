package org.gachichio.capsule.service

import android.app.Notification
import android.content.ComponentName
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.gachichio.capsule.engine.*

/**
 * Turns ongoing notifications into capsules (critic F3) and hosts the media-session watcher.
 * Only facts needed for display are copied out; the notification object and its text are never stored or logged.
 */
class ActivityListener : NotificationListenerService() {
    private var media: MediaWatcher? = null

    override fun onListenerConnected() {
        Engine.listener = this
        media = MediaWatcher(this, ComponentName(this, ActivityListener::class.java)).also { it.start(); Engine.media = it }
        guarded("listener.initial") { activeNotifications?.forEach { handle(it) } }
    }

    override fun onListenerDisconnected() {
        media?.stop(); media = null; Engine.media = null; Engine.listener = null
        ActivityBus.removeWhere { it.key.startsWith("n:") }
        Engine.pending.clear()
        Diag.warn("listener", "disconnected by Android")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) { guarded("listener.posted") { handle(sbn) } }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        ActivityBus.remove("n:${sbn.key}"); Engine.pending.remove("n:${sbn.key}")
        Engine.refreshAssistant()
    }

    private fun handle(sbn: StatusBarNotification) {
        val s = Engine.settings.value
        if (sbn.packageName in s.disabledPackages) { ActivityBus.remove("n:${sbn.key}"); return }
        val n = sbn.notification
        val e = n.extras
        val facts = NotifFacts(
            key = sbn.key, pkg = sbn.packageName, ongoing = sbn.isOngoing, category = n.category,
            title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            shortCriticalText = if (Build.VERSION.SDK_INT >= 36) n.shortCriticalText else null,
            progress = e.getInt(Notification.EXTRA_PROGRESS), progressMax = e.getInt(Notification.EXTRA_PROGRESS_MAX),
            indeterminate = e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE),
            chronometer = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER),
            countDown = e.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
            whenWallMs = n.`when`,
            promoted = Build.VERSION.SDK_INT >= 36 && (n.flags and Notification.FLAG_PROMOTED_ONGOING) != 0,
            isMediaStyle = e.containsKey(Notification.EXTRA_MEDIA_SESSION),
            visibility = n.visibility,
        ).let { if (Build.VERSION.SDK_INT >= 37) guarded("listener.metric") { withMetric(it, n) } ?: it else it }
        val a = NotificationMapper.map(facts, packageName, s.assistantPackages, s.showOtherOngoing,
            System.currentTimeMillis(), SystemElapsed.elapsedMs())
        if (a == null) { ActivityBus.remove("n:${sbn.key}"); Engine.pending.remove("n:${sbn.key}"); return }
        Engine.pending["n:${sbn.key}"] = Engine.Intents(
            open = n.contentIntent,
            hangUp = n.actions?.firstOrNull { matches(it, HANG_UP) }?.actionIntent,
            stop = n.actions?.firstOrNull { matches(it, STOP) }?.actionIntent,
        )
        ActivityBus.upsert(a)
        Engine.refreshAssistant()
    }

    /** Android 17 MetricStyle: the critical metric, or the first, as a timer, stopwatch or text. */
    @androidx.annotation.RequiresApi(37)
    private fun withMetric(f: NotifFacts, n: Notification): NotifFacts {
        val style = Notification.Builder.recoverBuilder(this, n).style as? Notification.MetricStyle ?: return f
        val m = style.criticalMetric ?: style.metrics.firstOrNull() ?: return f
        val label = m.label?.toString()
        return when (val v = m.value) {
            is Notification.Metric.TimeDifference -> {
                val paused = v.pausedDuration?.toMillis()
                val zero = v.zeroElapsedRealtime ?: v.zeroTime?.let { SystemElapsed.elapsedMs() - (System.currentTimeMillis() - it.toEpochMilli()) }
                when {
                    paused != null -> f.copy(metricLabel = label, metricPausedMs = paused)
                    v.isTimer -> f.copy(metricLabel = label, metricTimerEndElapsedMs = zero)
                    else -> f.copy(metricLabel = label, metricStopwatchStartElapsedMs = zero)
                }
            }
            is Notification.Metric.FixedText -> f.copy(metricLabel = label, metricText = listOfNotNull(v.value, v.unit).joinToString(" "))
            else -> f.copy(metricLabel = label)
        }
    }

    private fun matches(a: Notification.Action, words: Regex) = words.containsMatchIn(a.title?.toString().orEmpty())

    companion object {
        // Exact phrases only: a bare "End" or "Reset" could be anything (red team F1; Clock's Reset wiped a stopwatch).
        private val HANG_UP = Regex("""(?i)^\s*(hang up|end call|decline)\s*$""")
        private val STOP = Regex("""(?i)^\s*(stop|cancel|dismiss)\s*$""")
    }
}
