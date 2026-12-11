package org.gachichio.capsule.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Microphone and assistant-audio signals for AssistantDetector. Android hides which app records,
 * so this reports only that another app has the microphone, and whether assistant-usage audio is playing.
 */
class AudioWatcher(ctx: Context) {
    private val am = ctx.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    data class State(val otherMic: Boolean = false, val assistantPlaying: Boolean = false, val voiceCommPlaying: Boolean = false, val mediaPlaying: Boolean = false)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    /** Set by MemoService and the voice recogniser while we hold the microphone ourselves. */
    @Volatile var ownRecordingSessions = 0

    private val rec = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) = refresh()
    }
    private val play = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) = refresh()
    }

    fun start() {
        guarded("audio.start") {
            am.registerAudioRecordingCallback(rec, main)
            am.registerAudioPlaybackCallback(play, main)
            refresh()
        }
    }

    fun stop() {
        guarded("audio.stop") { am.unregisterAudioRecordingCallback(rec); am.unregisterAudioPlaybackCallback(play) }
    }

    fun refresh() {
        guarded("audio.refresh") {
            // Unsilenced recordings beyond our own sessions mean another app has the microphone.
            val active = am.activeRecordingConfigurations.count { !it.isClientSilenced }
            val plays = am.activePlaybackConfigurations
            fun usage(u: Int) = plays.any { it.audioAttributes.usage == u }
            _state.value = State(
                otherMic = active > ownRecordingSessions,
                assistantPlaying = usage(AudioAttributes.USAGE_ASSISTANT),
                voiceCommPlaying = usage(AudioAttributes.USAGE_VOICE_COMMUNICATION),
                mediaPlaying = usage(AudioAttributes.USAGE_MEDIA),
            )
        }
    }
}
