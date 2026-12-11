package org.gachichio.capsule

import org.gachichio.capsule.engine.Geometry
import org.gachichio.capsule.engine.Screen
import org.gachichio.capsule.engine.Tuning
import org.gachichio.capsule.engine.Box
import org.junit.Assert.*
import org.junit.Test

/**
 * Screens are examples, not Pixel facts: the app reads the real cutout at run time. The 427 dp width is the
 * Pixel 9 Pro's (1280 px at density 3.0); the cutout and status bar here are assumptions to be replaced by
 * the adb reading in DEPLOY.md.
 */
class GeometryTest {
    private val pixel9ProGuess = Screen(426.7f, 200.3f, 12f, 226.3f, 38f)
    private val narrow = Screen(360f, 168f, 4f, 192f, 26f)

    // Independent bounds (critic L7): the clock ends by 64 dp, the right icons start 112 dp from the edge.
    @Test fun compactNeverCoversClockOrSystemIcons() {
        for (s in listOf(pixel9ProGuess, narrow)) for (k in listOf(0.8f, 1f, 1.3f)) for (dx in listOf(-24f, 0f, 24f)) {
            val b = Geometry.compact(s, Tuning(offsetXDp = dx, scale = k))
            assertTrue("x ${b.x} scale $k dx $dx", b.x >= 64f - 0.01f)
            assertTrue("right ${b.x + b.w} scale $k dx $dx", b.x + b.w <= s.widthDp - 112f + 0.01f)
            assertTrue("still wraps the cutout", b.x <= s.cutoutLeftDp && b.x + b.w >= s.cutoutRightDp)
        }
    }
    @Test fun compactIsCentredOnCutout() {
        val b = Geometry.compact(pixel9ProGuess, Tuning())
        assertEquals(Geometry.cutoutCenterX(pixel9ProGuess), b.x + b.w / 2, 0.01f)
        assertEquals(Geometry.cutoutCenterY(pixel9ProGuess), b.y + b.h / 2, 0.01f)
    }
    @Test fun heightWrapsCutoutWithPadding() =
        assertEquals(26f + 2 * Geometry.PAD_DP, Geometry.capsuleHeight(pixel9ProGuess, Tuning()), 0.01f)
    @Test fun rightOnlyLeavesLeftForSystemChip() {
        val b = Geometry.compact(pixel9ProGuess, Tuning(), rightOnly = true)
        assertTrue(b.x >= pixel9ProGuess.cutoutLeftDp - Geometry.PAD_DP - 0.01f)
    }
    @Test fun expandedFitsScreen() {
        val b = Geometry.expanded(narrow, Tuning(), 172f)
        assertTrue(b.x >= 0f && b.x + b.w <= narrow.widthDp)
    }
}

class SplitGeometryTest {
    private val s = Screen(426.7f, 200.3f, 12f, 226.3f, 38f)
    @Test fun splitEndsWhereOnePillEnds() {
        for (k in listOf(0.8f, 1f, 1.3f)) {
            val t = Tuning(scale = k)
            val one = Geometry.compact(s, t); val (pill, sat) = Geometry.split(s, t)
            assertEquals(one.x + one.w, sat.x + sat.w, 0.01f)
            assertTrue(Geometry.clearOfEdges(s, Box(pill.x, pill.y, sat.x + sat.w - pill.x, pill.h)))
            assertTrue("pill still wraps the cutout", pill.x + pill.w >= s.cutoutRightDp)
        }
    }

    /** Measured on the Pixel 9 Pro over adb, 2026-12-11: 98 px hole centred at (640, 102) px at density 3. */
    @Test fun realPixel9ProHoleGivesAPillNotABar() {
        val real = Screen(1280f / 3, 591f / 3, 53f / 3, 689f / 3, 151f / 3)
        val t = org.gachichio.capsule.engine.Tuning()
        val h = Geometry.capsuleHeight(real, t)
        assertTrue("height $h", h in 40f..46f)
        val c = Geometry.compact(real, t)
        assertTrue(Geometry.clearOfEdges(real, c))
        assertEquals(Geometry.cutoutCenterX(real), c.x + c.w / 2, 0.5f)
    }
}
