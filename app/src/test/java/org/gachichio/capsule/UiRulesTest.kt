package org.gachichio.capsule

import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity
import org.gachichio.capsule.ui.capsule.expandedHeight
import org.gachichio.capsule.ui.capsule.visibleActions
import org.junit.Assert.*
import org.junit.Test

/** UI review fixes that are pure logic (critic F5, F11, F12, colour tidy). */
class UiRulesTest {
    private val call = LiveActivity("n:call", Kind.CALL, "com.whatsapp", "Mum", actions = listOf(Action.OPEN, Action.HANG_UP))
    private val song = LiveActivity("m:spotify", Kind.MEDIA, "com.spotify.music", "Song",
        actions = listOf(Action.OPEN, Action.PREVIOUS, Action.PAUSE, Action.NEXT))

    @Test fun hangUpHiddenWithoutARealOne() = assertEquals(emptyList<Action>(), visibleActions(call))

    /** Clock's Android 17 timer has Pause and +1:00 but no Stop (seen on the Pixel 2026-12-11): no dead Stop button. */
    @Test fun stopHiddenWithoutARealOne() = assertFalse(Action.STOP in visibleActions(
        org.gachichio.capsule.model.LiveActivity("n:clock", org.gachichio.capsule.model.Kind.TIMER, "com.google.android.deskclock", "Timer",
            actions = listOf(Action.OPEN, Action.STOP))))

    @Test fun openIsTheHeaderNotAButton() = assertFalse(Action.OPEN in visibleActions(song))

    @Test fun cardGrowsWithTextButCapsAt130Percent() {
        assertTrue(expandedHeight(song, 1.3f) > expandedHeight(song, 1f))
        // header 52 x 1.3 = 67.6 beats the 56 dp art; 28 padding + 67.6 + 72 for the buttons
        assertEquals(167.6f, expandedHeight(song, 1.3f), 0.01f)
    }

    @Test fun cardWithNoButtonsIsShort() =
        assertEquals(28f + 52f, expandedHeight(LiveActivity("mic", Kind.MIC_IN_USE, "", "Mic", actions = emptyList()), 1f), 0.01f)

    @Test fun progressAndTripNoLongerShareAColour() = assertNotEquals(Kind.PROGRESS.argb, Kind.TRIP.argb)
}
