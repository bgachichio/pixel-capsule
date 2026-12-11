package org.gachichio.capsule

import org.gachichio.capsule.engine.Command
import org.gachichio.capsule.engine.VoiceGrammar
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceGrammarTest {
    private fun p(s: String) = VoiceGrammar.parse(s)

    @Test fun timers() {
        assertEquals(Command.Timer(300), p("timer 5 minutes"))
        assertEquals(Command.Timer(300), p("Set a timer for five minutes."))
        assertEquals(Command.Timer(45), p("timer 45 seconds"))
        assertEquals(Command.Timer(7200), p("timer two hours"))
        assertEquals(Command.Timer(600), p("10 minute timer"))
        assertEquals(Command.Timer(1800), p("half an hour timer"))
    }

    // critic F12: the draft matched words anywhere in a sentence; these must not act.
    @Test fun unanchoredPhrasesDoNothing() {
        assertEquals(Command.NoMatch, p("I said don't set a timer"))
        assertEquals(Command.NoMatch, p("the torch is on the table"))
        assertEquals(Command.NoMatch, p("play it cool"))
        assertEquals(Command.NoMatch, p("timer 0 minutes"))
        assertEquals(Command.NoMatch, p("timer 99 hours"))
        assertEquals(Command.NoMatch, p(""))
        assertEquals(Command.NoMatch, p("a".repeat(200)))
    }

    @Test fun controls() {
        assertEquals(Command.Torch(true), p("Torch on"))
        assertEquals(Command.Torch(false), p("turn off the flashlight"))
        assertEquals(Command.Next, p("next song"))
        assertEquals(Command.Pause, p("pause"))
        assertEquals(Command.MemoStart, p("record a memo"))
        assertEquals(Command.TripStart, p("show speed"))
        assertEquals(Command.Open("maps"), p("Open Maps"))
        assertEquals(Command.StopwatchStart, p("start the stopwatch"))
    }
}
