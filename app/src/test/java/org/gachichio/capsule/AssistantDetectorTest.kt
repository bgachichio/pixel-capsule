package org.gachichio.capsule

import org.gachichio.capsule.engine.AssistantDetector
import org.gachichio.capsule.engine.AudioSignals
import org.gachichio.capsule.model.Kind
import org.junit.Assert.*
import org.junit.Test

class AssistantDetectorTest {
    private val asst = setOf("com.anthropic.claude", "com.google.android.apps.bard")
    private fun e(mic: Boolean = false, asstAudio: Boolean = false, voice: Boolean = false, fg: String = "", notif: String? = null, ours: Boolean = false, showMic: Boolean = true) =
        AssistantDetector.evaluate(AudioSignals(mic, asstAudio, voice, fg, notif, ours), asst, 0L, showMic)

    @Test fun claudeListening() { val a = e(mic = true, fg = "com.anthropic.claude")!!; assertEquals(Kind.ASSISTANT, a.kind); assertEquals("Listening", a.title) }
    @Test fun claudeSpeaking() = assertEquals("Speaking", e(voice = true, fg = "com.anthropic.claude")!!.title)
    @Test fun bothIsLive() = assertEquals("Live", e(mic = true, voice = true, fg = "com.anthropic.claude")!!.title)
    @Test fun geminiByNotificationInBackground() = assertEquals("com.google.android.apps.bard", e(mic = true, notif = "com.google.android.apps.bard")!!.sourcePackage)
    @Test fun unknownAppMicIsNotNamed() { val a = e(mic = true, fg = "com.whatsapp")!!; assertEquals(Kind.MIC_IN_USE, a.kind); assertEquals("", a.sourcePackage) }
    @Test fun ourOwnRecordingIsNotAnAssistant() = assertNull(e(mic = true, ours = true))
    @Test fun assistantUsageAudioWithoutAppIsUnnamed() = assertEquals("", e(asstAudio = true)!!.sourcePackage)
    @Test fun micHiddenWhenOff() = assertNull(e(mic = true, fg = "com.whatsapp", showMic = false))
    @Test fun idle() = assertNull(e())
}
