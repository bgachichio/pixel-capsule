package org.gachichio.capsule.engine

/** All values in dp. Inputs come from the phone at run time (WindowMetrics, DisplayCutout); none are guessed. */
data class Screen(
    val widthDp: Float,
    val statusBarDp: Float,
    val cutoutLeftDp: Float, val cutoutTopDp: Float, val cutoutRightDp: Float, val cutoutBottomDp: Float,
)

data class Box(val x: Float, val y: Float, val w: Float, val h: Float)

data class Tuning(val offsetXDp: Float = 0f, val offsetYDp: Float = 0f, val scale: Float = 1f)

/**
 * Compact width is the cutout plus one content zone each side. Each zone is capped at [sideMaxDp] and at
 * [maxShareOfHalf] of the half-screen, so the clock (far left) and the battery, signal and Wi-Fi icons
 * (far right) are never covered. Android lays its icons out to avoid the cutout itself; the zones next to it
 * hold notification icons (left) and extra status icons such as DND or Bluetooth (right), which the capsule may
 * cover while an activity runs, exactly as iPhone's island hides icons. [rightOnly] keeps the left zone clear for
 * Android 16's own Live Update chip (at most 96 dp, beside the clock).
 */
object Geometry {
    const val SIDE_MAX_DP = 64f
    const val MAX_SHARE_OF_HALF = 0.36f
    const val PAD_DP = 5f

    fun cutoutCenterX(s: Screen) = (s.cutoutLeftDp + s.cutoutRightDp) / 2f
    fun cutoutCenterY(s: Screen) = (s.cutoutTopDp + s.cutoutBottomDp) / 2f
    fun capsuleHeight(s: Screen, t: Tuning) = ((s.cutoutBottomDp - s.cutoutTopDp) + 2 * PAD_DP) * t.scale

    fun idle(s: Screen, t: Tuning): Box {
        val h = capsuleHeight(s, t)
        return centred(s, t, h, h)
    }

    fun compact(s: Screen, t: Tuning, rightOnly: Boolean = false): Box {
        val h = capsuleHeight(s, t)
        val half = s.widthDp / 2f
        val side = minOf(SIDE_MAX_DP * t.scale, half * MAX_SHARE_OF_HALF)
        val cutW = s.cutoutRightDp - s.cutoutLeftDp
        return if (!rightOnly) centred(s, t, cutW + 2 * PAD_DP + 2 * side, h)
        else {
            val left = s.cutoutLeftDp - PAD_DP + t.offsetXDp
            Box(left, cutoutCenterY(s) - h / 2 + t.offsetYDp, cutW + 2 * PAD_DP + side, h)
        }
    }

    /** The small circle for a second activity, beside the compact pill on the right. */
    fun satellite(s: Screen, t: Tuning, pill: Box): Box {
        val h = capsuleHeight(s, t)
        return Box(pill.x + pill.w + 6f, pill.y, h, h)
    }

    fun expanded(s: Screen, t: Tuning, contentHeightDp: Float): Box {
        val w = (s.widthDp - 2 * 10f).coerceAtMost(420f)
        return Box((s.widthDp - w) / 2f + t.offsetXDp, (s.cutoutTopDp - PAD_DP).coerceAtLeast(4f) + t.offsetYDp, w, contentHeightDp)
    }

    private fun centred(s: Screen, t: Tuning, w: Float, h: Float) =
        Box(cutoutCenterX(s) - w / 2 + t.offsetXDp, cutoutCenterY(s) - h / 2 + t.offsetYDp, w, h)

    /** True if the box stays clear of the outer 22% of each half, where the clock and system icons sit. */
    fun clearOfEdges(s: Screen, b: Box): Boolean {
        val half = s.widthDp / 2f
        val margin = half * (1 - MAX_SHARE_OF_HALF) - (s.cutoutRightDp - s.cutoutLeftDp) / 2f - PAD_DP
        return b.x >= margin - 0.5f && b.x + b.w <= s.widthDp - margin + 0.5f
    }
}
