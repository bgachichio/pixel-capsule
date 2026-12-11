package org.gachichio.capsule

import org.gachichio.capsule.engine.*
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity
import org.junit.Assert.*
import org.junit.Test

class RankerAndBusTest {
    private fun a(key: String, k: Kind, t: Long = 0, pkg: String = "") = LiveActivity(key, k, pkg, key, startedAtElapsedMs = t)

    @Test fun priorityThenRecency() {
        val r = Ranker.rank(listOf(a("m", Kind.MEDIA, 9), a("c", Kind.CALL, 1), a("t", Kind.TIMER, 5)))
        assertEquals(listOf("c", "t", "m"), r.map { it.key })
    }
    @Test fun stackCappedAtFour() = assertEquals(4, Ranker.rank((1..9).map { a("$it", Kind.PROGRESS, it.toLong()) }).size)
    @Test fun userPriorityOverrides() =
        assertEquals("m", Ranker.rank(listOf(a("m", Kind.MEDIA, pkg = "x"), a("c", Kind.CALL)), mapOf("x" to 999)).first().key)
    @Test fun assistantNotDoubled() {
        val n = a("n:1", Kind.ASSISTANT, pkg = "g"); val d = a(AssistantDetector.KEY_ASSISTANT, Kind.ASSISTANT, pkg = "g")
        assertEquals(listOf(AssistantDetector.KEY_ASSISTANT), dedupeAssistant(listOf(n, d)).map { it.key })
    }
    @Test fun repostKeepsStartTime() {
        ActivityBus.clearAll()
        ActivityBus.upsert(a("x", Kind.TIMER, 100)); ActivityBus.upsert(a("x", Kind.TIMER, 900))
        assertEquals(100L, ActivityBus.activities.value["x"]!!.startedAtElapsedMs)
        ActivityBus.clearAll()
    }
    @Test fun formatting() {
        assertEquals("4:59", formatMmSs(298_200)); assertEquals("1:00:00", formatMmSs(3_600_000)); assertEquals("0:00", formatMmSs(-5))
    }
}

class SnoozeTest {
    @Test fun snoozedHiddenForTenMinutes() {
        val a = LiveActivity("x", Kind.TIMER, "", "x")
        val s = org.gachichio.capsule.data.CapsuleSettings()
        val sn = mapOf("x" to 600_000L)
        assertTrue(Engine.visible(mapOf("x" to a), s, sn, nowElapsed = 599_999L).isEmpty())
        assertEquals(1, Engine.visible(mapOf("x" to a), s, sn, nowElapsed = 600_000L).size)
    }
}
