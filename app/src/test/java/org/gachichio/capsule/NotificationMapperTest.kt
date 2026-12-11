package org.gachichio.capsule

import org.gachichio.capsule.engine.NotifFacts
import org.gachichio.capsule.engine.NotificationMapper
import org.gachichio.capsule.model.Kind
import org.junit.Assert.*
import org.junit.Test

class NotificationMapperTest {
    private val me = "org.gachichio.capsule"
    private val assistants = NotificationMapper.DEFAULT_ASSISTANTS
    private fun map(f: NotifFacts, other: Boolean = false) = NotificationMapper.map(f, me, assistants, other, 1_000_000L, 50_000L)
    private fun f(pkg: String, cat: String? = null, title: String = "", text: String = "", ongoing: Boolean = true, chip: String? = null) =
        NotifFacts("k", pkg, ongoing, cat, title, text, chip)

    @Test fun call() = assertEquals(Kind.CALL, map(f("com.google.android.dialer", "call", "Mum"))!!.kind)
    @Test fun navigationTakesDistance() {
        val a = map(f("com.google.android.apps.maps", "navigation", "Turn left", "in 200 m onto Ngong Rd"))!!
        assertEquals(Kind.NAVIGATION, a.kind); assertEquals("200 m", a.trailing)
    }
    @Test fun rideTakesMinutes() {
        val a = map(f("com.ubercab", null, "Your driver is 3 min away", "Toyota Axio KDA 123X"))!!
        assertEquals(Kind.RIDE, a.kind); assertEquals("3 min", a.trailing)
    }
    @Test fun liveUpdateChipWins() = assertEquals("12 min", map(f("com.ubercab", null, "Arriving", "soon", chip = "12 min"))!!.trailing)
    @Test fun geminiLiveIsAssistant() = assertEquals(Kind.ASSISTANT, map(f("com.google.android.googlequicksearchbox", "call", "Gemini", "Listening"))!!.kind)
    @Test fun googleAppDownloadIsNotAssistant() =
        assertNotEquals(Kind.ASSISTANT, map(f("com.google.android.googlequicksearchbox", "progress", "Downloading update", ""))?.kind)
    @Test fun ownNotificationsIgnored() = assertNull(map(f(me, "call")))
    @Test fun mediaLeftToSession() = assertNull(map(f("com.spotify.music", "transport")))
    @Test fun nonOngoingIgnored() = assertNull(map(f("com.whatsapp", "msg", ongoing = false)))
    @Test fun otherOngoingOnlyWhenAllowed() {
        assertNull(map(f("com.example.vpn", null)))
        assertEquals(Kind.GENERIC_ONGOING, map(f("com.example.vpn", null), other = true)!!.kind)
    }
    @Test fun controlCharactersStripped() {
        val a = map(f("com.google.android.dialer", "call", "Mum‮\nevil"))!!
        assertFalse(a.title.any { it.isISOControl() || it == '‮' })
    }
    @Test fun lengthCapped() = assertTrue(map(f("com.google.android.dialer", "call", "x".repeat(500)))!!.title.length <= 48)

    /** Android 17 Clock posts its timer as MetricStyle with no title, text or chronometer (seen on the Pixel 2026-12-11). */
    @Test fun android17MetricTimerCountsDown() {
        val f = NotifFacts(key = "k", pkg = "com.google.android.deskclock", ongoing = true, category = null,
            title = null, text = null, shortCriticalText = null, metricTimerEndElapsedMs = 90_000L)
        val a = NotificationMapper.map(f, "me", emptySet(), false, 0L, 10_000L)!!
        assertEquals(Kind.TIMER, a.kind); assertEquals(90_000L, a.countdownToElapsedMs); assertEquals("Timer", a.title)
    }

    @Test fun pausedMetricTimerShowsTimeLeft() {
        val f = NotifFacts(key = "k", pkg = "com.example", ongoing = true, category = null,
            title = null, text = null, shortCriticalText = null, metricLabel = "Pasta", metricPausedMs = 245_000L)
        val a = NotificationMapper.map(f, "me", emptySet(), false, 0L, 0L)!!
        assertEquals("4:05", a.trailing); assertEquals("Pasta", a.title); assertEquals(null, a.countdownToElapsedMs)
    }
}
