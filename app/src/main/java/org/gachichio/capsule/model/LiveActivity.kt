package org.gachichio.capsule.model

/** What a capsule can show. Default priority follows the draft's bus (recording highest) plus new kinds. */
enum class Kind(val defaultPriority: Int, val argb: Long) {
    RECORDING(100, 0xFFFF453A),   // our own voice memo
    ASSISTANT(97, 0xFFBF5AF2),    // an AI assistant listening or speaking
    CALL(96, 0xFF30D158),
    VOICE_COMMAND(95, 0xFFBF5AF2),
    MIC_IN_USE(90, 0xFFFF9F0A),   // another app using the microphone (not an assistant)
    NAVIGATION(70, 0xFF0A84FF),
    RIDE(68, 0xFFFFB020),         // rides and deliveries
    TIMER(66, 0xFFFF9F0A),        // Clock timers and stopwatch
    MEDIA(64, 0xFFFF375F),
    TRIP(60, 0xFF64D2FF),         // our GPS speed pill
    PROGRESS(58, 0xFF5E5CE6),     // downloads, uploads: indigo, so it never reads as Trip
    TORCH(55, 0xFFFFD60A),
    GENERIC_ONGOING(40, 0xFF8E8E93),
}

/** One-off events that grow out of the capsule for two seconds (iOS "bloom"). */
enum class BloomKind { CHARGING, UNPLUGGED, RINGER_SILENT, RINGER_VIBRATE, RINGER_NORMAL, AUDIO_DEVICE, MEMO_SAVED, HIDDEN, LOCKED, ERROR }

/** [undoKey] is set on a HIDDEN bloom: a tap while it shows brings that activity back. */
data class Bloom(val kind: BloomKind, val label: String, val atElapsedMs: Long, val undoKey: String? = null)

enum class Action { OPEN, PLAY, PAUSE, NEXT, PREVIOUS, STOP, HANG_UP, CANCEL }

/**
 * A live activity. Text fields are display strings held in memory only; nothing here is persisted.
 * [key] is stable per source (package + notification key) so a repost updates instead of duplicating.
 */
data class LiveActivity(
    val key: String,
    val kind: Kind,
    val sourcePackage: String,
    val title: String,
    val detail: String = "",
    val trailing: String = "",            // the short number right of the camera, e.g. "3 min", "4:59"
    val progress: Float? = null,          // 0..1 for the ring, null for none
    val countdownToElapsedMs: Long? = null, // live countdown target on the elapsedRealtime clock
    val countUpFromElapsedMs: Long? = null, // live count-up origin (calls, stopwatch, memo)
    val actions: List<Action> = listOf(Action.OPEN),
    val priority: Int = kind.defaultPriority,
    val systemChipLikely: Boolean = false, // Android 16+ promoted Live Update: the system chip may also show
    val startedAtElapsedMs: Long = 0L,
    /** Notification.visibility: 1 public, 0 private, -1 secret. On the lock screen private shows no text, secret shows nothing. */
    val lockVisibility: Int = 1,
)
