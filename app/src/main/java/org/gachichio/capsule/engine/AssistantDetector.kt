package org.gachichio.capsule.engine

import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity

/**
 * Decides whether an AI assistant is listening, speaking or both, from signals Android gives any app:
 *  - the microphone is in use by another app (AudioRecordingCallback; the app's name is hidden by Android),
 *  - audio is playing with USAGE_ASSISTANT (AudioPlaybackCallback),
 *  - which app is in front (window-state event),
 *  - an ongoing notification from an assistant app (Gemini Live posts a call-style one).
 * The assistant is named only when one of the last two places it; otherwise the capsule says "Microphone in use".
 */
data class AudioSignals(
    val otherAppMicActive: Boolean,
    val assistantUsagePlaying: Boolean,
    val voiceCommPlaying: Boolean,
    val foregroundPkg: String,
    val assistantNotifPkg: String?,   // package of an ongoing assistant notification, if any
    val weAreRecording: Boolean,
)

object AssistantDetector {
    const val KEY_ASSISTANT = "assistant"
    const val KEY_MIC = "mic"

    fun evaluate(s: AudioSignals, assistants: Set<String>, nowElapsedMs: Long, showMic: Boolean): LiveActivity? {
        val mic = s.otherAppMicActive && !s.weAreRecording
        val assistantPkg = when {
            s.foregroundPkg in assistants -> s.foregroundPkg
            s.assistantNotifPkg != null -> s.assistantNotifPkg
            else -> null
        }
        val speaking = s.assistantUsagePlaying || (assistantPkg != null && s.voiceCommPlaying)
        if (assistantPkg != null && (mic || speaking)) {
            val state = when { mic && speaking -> "Live"; mic -> "Listening"; else -> "Speaking" }
            return LiveActivity(
                key = KEY_ASSISTANT, kind = Kind.ASSISTANT, sourcePackage = assistantPkg,
                title = state, trailing = state, actions = listOf(Action.OPEN), startedAtElapsedMs = nowElapsedMs,
            )
        }
        if (s.assistantUsagePlaying) {
            // Android said "assistant audio" but no app is placed: show it unnamed rather than guess.
            return LiveActivity(KEY_ASSISTANT, Kind.ASSISTANT, "", "Assistant speaking", trailing = "Speaking",
                actions = emptyList(), startedAtElapsedMs = nowElapsedMs)
        }
        if (mic && showMic) {
            return LiveActivity(KEY_MIC, Kind.MIC_IN_USE, "", "Microphone in use", trailing = "Mic",
                actions = emptyList(), startedAtElapsedMs = nowElapsedMs)
        }
        return null
    }
}
