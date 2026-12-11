package org.gachichio.capsule.engine

import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity

/** Plain facts pulled from a StatusBarNotification, so the mapping is testable on the JVM. */
data class NotifFacts(
    val key: String,
    val pkg: String,
    val ongoing: Boolean,
    val category: String?,          // Notification.CATEGORY_*
    val title: String?,
    val text: String?,
    val shortCriticalText: String?, // Android 16 Live Update chip text
    val progress: Int = 0,
    val progressMax: Int = 0,
    val indeterminate: Boolean = false,
    val chronometer: Boolean = false,
    val countDown: Boolean = false,
    val whenWallMs: Long = 0L,
    val promoted: Boolean = false,  // Android 16+ promoted ongoing (system chip shows)
    val isMediaStyle: Boolean = false,
)

object NotificationMapper {
    val RIDE_PACKAGES = setOf(
        "com.ubercab", "com.ubercab.eats", "ee.mtakso.client", "com.bolt.deliveryclient",
        "com.glovo", "com.littlecab.little", "com.faras.rider",
    )
    val MAPS_PACKAGES = setOf("com.google.android.apps.maps", "com.waze")
    val CLOCK_PACKAGES = setOf("com.google.android.deskclock")
    val DIALER_PACKAGES = setOf("com.google.android.dialer", "com.android.server.telecom")
    val DEFAULT_ASSISTANTS = setOf(
        "com.google.android.apps.bard",              // Gemini
        "com.google.android.googlequicksearchbox",   // Google app, hosts Gemini overlay and Gemini Live
        "com.anthropic.claude",                      // Claude
        "com.openai.chatgpt",
        "ai.perplexity.app.android",
        "com.microsoft.copilot",
        "com.amazon.dee.app",                        // Alexa
    )

    private val ASSIST_WORDS = Regex("""(?i)\b(listening|speaking|talking|live)\b""")
    private val MINUTES = Regex("""(\d{1,3})\s?(min|mins|minutes)\b""", RegexOption.IGNORE_CASE)
    private val DISTANCE = Regex("""(\d+(?:[.,]\d+)?)\s?(m|km|ft|mi)\b""", RegexOption.IGNORE_CASE)

    /** Strip control characters and cap length: notification text is untrusted input (M7 row 3). */
    fun clean(s: String?, max: Int = 48): String =
        (s ?: "").replace(Regex("""[\p{Cntrl}​-‏‪-‮⁦-⁩]"""), " ").trim().take(max)

    /**
     * Returns null for anything the capsule should not show. Media is skipped here because the media
     * session gives better data (MediaWatcher). [ownPackage] is never shown.
     */
    fun map(
        f: NotifFacts,
        ownPackage: String,
        assistants: Set<String>,
        showOtherOngoing: Boolean,
        nowWallMs: Long,
        nowElapsedMs: Long,
    ): LiveActivity? {
        if (f.pkg == ownPackage) return null
        if (f.isMediaStyle || f.category == "transport") return null
        if (!f.ongoing && f.category != "call") return null

        val title = clean(f.title)
        val text = clean(f.text)
        val chip = clean(f.shortCriticalText, 16)
        val pct = if (f.progressMax > 0 && !f.indeterminate) (f.progress.toFloat() / f.progressMax).coerceIn(0f, 1f) else null
        val elapsedOfWhen = if (f.whenWallMs > 0) nowElapsedMs - (nowWallMs - f.whenWallMs) else null
        fun base(kind: Kind, trailing: String, actions: List<Action> = listOf(Action.OPEN)) = LiveActivity(
            key = "n:${f.key}", kind = kind, sourcePackage = f.pkg, title = title, detail = text,
            trailing = trailing, progress = pct, actions = actions, systemChipLikely = f.promoted,
            startedAtElapsedMs = nowElapsedMs,
        )

        return when {
            f.pkg in assistants && (f.category == "call" || ASSIST_WORDS.containsMatchIn("$title $text")) ->
                base(Kind.ASSISTANT, chip.ifEmpty { "Live" }, listOf(Action.OPEN, Action.HANG_UP))
            f.category == "call" || f.pkg in DIALER_PACKAGES -> base(Kind.CALL, chip, listOf(Action.OPEN, Action.HANG_UP))
                .copy(countUpFromElapsedMs = if (f.chronometer && !f.countDown) elapsedOfWhen else null)
            f.category == "navigation" || f.pkg in MAPS_PACKAGES ->
                base(Kind.NAVIGATION, chip.ifEmpty { firstMatch(DISTANCE, title, text) })
            f.pkg in RIDE_PACKAGES || f.category == "location_sharing" ->
                base(Kind.RIDE, chip.ifEmpty { firstMatch(MINUTES, title, text) })
            f.pkg in CLOCK_PACKAGES || f.category == "stopwatch" || (f.chronometer && f.countDown) -> {
                val a = base(Kind.TIMER, chip, listOf(Action.OPEN, Action.STOP))
                if (f.chronometer && f.countDown) a.copy(countdownToElapsedMs = elapsedOfWhen)
                else if (f.chronometer) a.copy(countUpFromElapsedMs = elapsedOfWhen) else a
            }
            pct != null || f.category == "progress" -> base(Kind.PROGRESS, chip.ifEmpty { pct?.let { "${(it * 100).toInt()}%" } ?: "" })
            showOtherOngoing && f.category != "service" -> base(Kind.GENERIC_ONGOING, chip)
            else -> null
        }
    }

    private fun firstMatch(r: Regex, vararg s: String): String =
        s.firstNotNullOfOrNull { r.find(it)?.value } ?: ""
}
