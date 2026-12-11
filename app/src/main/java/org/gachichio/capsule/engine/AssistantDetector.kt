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
    val mediaPlaying: Boolean = false,          // USAGE_MEDIA audio from anyone
    val otherAppMediaSession: Boolean = false,  // a media session from a non-assistant app is playing
)

object AssistantDetector {
    const val KEY_ASSISTANT = "assistant"
    const val KEY_MIC = "mic"
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"

    fun evaluate(s: AudioSignals, assistants: Set<String>, nowElapsedMs: Long, showMic: Boolean): LiveActivity? {
        val mic = s.otherAppMicActive && !s.weAreRecording
        val assistantPkg = when {
            s.foregroundPkg in assistants -> s.foregroundPkg
            s.assistantNotifPkg != null -> s.assistantNotifPkg
            else -> null
        }
        // Media audio is the assistant's voice only when it is in front, is not the Google app (which hosts
        // Discover), and no music app is playing (critic L1: Spotify over Discover read as "Assistant speaking").
        val mediaIsVoice = s.mediaPlaying && assistantPkg != null && s.foregroundPkg == assistantPkg &&
            assistantPkg != GOOGLE_APP && !s.otherAppMediaSession
        val speaking = s.assistantUsagePlaying || (assistantPkg != null && s.voiceCommPlaying) || mediaIsVoice
        if (assistantPkg != null && (mic || speaking)) {
            val state = when { mic && speaking -> "Live"; mic -> "Listening"; else -> "Speaking" }
            // Android never says which app holds the mic. Placed only by "in front", the card says exactly that,
            // so a recorder behind the assistant is not passed off as it (fresh red team S6).
            val how = if (s.assistantNotifPkg == assistantPkg) "" else if (mic) "Microphone in use while it is in front" else ""
            return LiveActivity(
                key = KEY_ASSISTANT, kind = Kind.ASSISTANT, sourcePackage = assistantPkg,
                title = state, detail = how, trailing = state, actions = listOf(Action.OPEN), startedAtElapsedMs = nowElapsedMs,
            )
        }
        // Assistant-usage audio with no app placed shows nothing named: never an unnamed orb (fresh red team S6).
        if (mic && showMic) {
            return LiveActivity(KEY_MIC, Kind.MIC_IN_USE, "", "Microphone in use", trailing = "Mic",
                actions = emptyList(), startedAtElapsedMs = nowElapsedMs)
        }
        return null
    }
}
