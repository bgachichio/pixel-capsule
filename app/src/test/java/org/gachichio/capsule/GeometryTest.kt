package org.gachichio.capsule

import org.gachichio.capsule.engine.Geometry
import org.gachichio.capsule.engine.Screen
import org.gachichio.capsule.engine.Tuning
import org.junit.Assert.*
import org.junit.Test

/**
 * Screens are examples, not Pixel facts: the app reads the real cutout at run time. The 427 dp width is the
 * Pixel 9 Pro's (1280 px at density 3.0); the cutout and status bar here are assumptions to be replaced by
 * the adb reading in DEPLOY.md.
 */
class GeometryTest {
    private val pixel9ProGuess = Screen(426.7f, 52f, 200.3f, 12f, 226.3f, 38f)
    private val narrow = Screen(360f, 24f, 168f, 4f, 192f, 26f)

    @Test fun compactNeverCoversClockOrSystemIcons() {
        for (s in listOf(pixel9ProGuess, narrow)) for (k in listOf(0.8f, 1f, 1.3f)) {
            val b = Geometry.compact(s, Tuning(scale = k))
            assertTrue("scale $k on ${s.widthDp}", Geometry.clearOfEdges(s, b))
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
