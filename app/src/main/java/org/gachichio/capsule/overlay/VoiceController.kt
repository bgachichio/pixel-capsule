package org.gachichio.capsule.overlay

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.gachichio.capsule.engine.Command
import org.gachichio.capsule.engine.Diag
import org.gachichio.capsule.engine.Engine
import org.gachichio.capsule.engine.VoiceGrammar

/**
 * One utterance at a time. A recognised command is shown for 3 seconds with Cancel before it runs (critic F12),
 * so a misheard phrase never acts silently. Offline recognition is preferred; the words never reach this app's
 * storage, and this app has no internet access.
 */
class VoiceController(private val ctx: Context) {
    sealed interface State {
        data object Idle : State
        data object Listening : State
        data class Pending(val heard: String, val command: Command, val runsAtUptimeMs: Long) : State
        data class Failed(val message: String) : State
    }

    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private var recognizer: SpeechRecognizer? = null
    private var runToken: Runnable? = null

    fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { fail("Speech recognition is not available on this phone"); return }
        cancel()
        val r = SpeechRecognizer.createSpeechRecognizer(ctx).also { recognizer = it }
        Engine.audio?.let { it.ownRecordingSessions++ }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                release()
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                val cmd = VoiceGrammar.parse(heard)
                if (cmd == Command.NoMatch) { fail("Didn't catch a command"); return }
                val at = android.os.SystemClock.uptimeMillis() + 3000
                _state.value = State.Pending(heard.take(60), cmd, at)
                runToken = Runnable { Engine.execute(ctx, cmd); _state.value = State.Idle }.also { main.postAtTime(it, at) }
            }
            override fun onError(error: Int) { release(); fail(if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) "Allow the microphone in Pixel Capsule" else "Didn't catch that") }
            override fun onReadyForSpeech(params: Bundle?) { _state.value = State.Listening }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        _state.value = State.Listening
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
    }

    /** Cancels listening or a pending command. Safe to call any time. */
    fun cancel() {
        runToken?.let { main.removeCallbacks(it) }; runToken = null
        recognizer?.let { it.cancel(); release() }
        _state.value = State.Idle
    }

    private fun release() {
        recognizer?.destroy(); recognizer = null
        Engine.audio?.let { if (it.ownRecordingSessions > 0) it.ownRecordingSessions-- }
    }

    private fun fail(msg: String) {
        Diag.warn("voice", msg)
        _state.value = State.Failed(msg)
        main.postDelayed({ if (_state.value is State.Failed) _state.value = State.Idle }, 2500)
    }
}
