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
    const val PAD_DP = 5f
    /**
     * Space kept clear for the clock (left) and for Wi-Fi, signal and battery with its percentage (right).
     * Android does not report where its icons are, so these are estimates from the Pixel layout; the user's
     * Size slider shrinks the capsule if a phone needs more. Replaces a half-screen share (critic L7).
     */
    const val LEFT_RESERVE_DP = 64f
    const val RIGHT_RESERVE_DP = 112f

    fun cutoutCenterX(s: Screen) = (s.cutoutLeftDp + s.cutoutRightDp) / 2f
    fun cutoutCenterY(s: Screen) = (s.cutoutTopDp + s.cutoutBottomDp) / 2f
    fun capsuleHeight(s: Screen, t: Tuning) = ((s.cutoutBottomDp - s.cutoutTopDp) + 2 * PAD_DP) * t.scale

    fun idle(s: Screen, t: Tuning): Box {
        val h = capsuleHeight(s, t)
        return centred(s, t, h, h)
    }

    fun compact(s: Screen, t: Tuning, rightOnly: Boolean = false): Box {
        val h = capsuleHeight(s, t)
        val side = minOf(SIDE_MAX_DP * t.scale,
            s.cutoutLeftDp - LEFT_RESERVE_DP - PAD_DP,
            s.widthDp - RIGHT_RESERVE_DP - s.cutoutRightDp - PAD_DP).coerceAtLeast(h / 2)
        val cutW = s.cutoutRightDp - s.cutoutLeftDp
        val b = if (!rightOnly) centred(s, t, cutW + 2 * PAD_DP + 2 * side, h)
        else Box(s.cutoutLeftDp - PAD_DP + t.offsetXDp, cutoutCenterY(s) - h / 2 + t.offsetYDp, cutW + 2 * PAD_DP + side, h)
        return clampX(s, b)
    }

    const val SAT_GAP_DP = 6f

    /**
     * Two activities: the pill gives up part of its right zone so pill + gap + circle end exactly where a single
     * pill would. The mock-up showed the old layout (circle added outside) covering the battery icons by 18 dp.
     */
    fun split(s: Screen, t: Tuning): Pair<Box, Box> {
        val one = compact(s, t)
        val h = capsuleHeight(s, t)
        val pill = Box(one.x, one.y, (one.w - h - SAT_GAP_DP).coerceAtLeast(h * 2), one.h)
        return pill to Box(pill.x + pill.w + SAT_GAP_DP, one.y, h, h)
    }

    fun expanded(s: Screen, t: Tuning, contentHeightDp: Float): Box {
        val w = (s.widthDp - 2 * 10f).coerceAtMost(420f)
        return Box((s.widthDp - w) / 2f + t.offsetXDp, (s.cutoutTopDp - PAD_DP).coerceAtLeast(4f) + t.offsetYDp, w, contentHeightDp)
    }

    private fun centred(s: Screen, t: Tuning, w: Float, h: Float) =
        Box(cutoutCenterX(s) - w / 2 + t.offsetXDp, cutoutCenterY(s) - h / 2 + t.offsetYDp, w, h)

    /** The user's left-right nudge never pushes the capsule into the reserves. */
    private fun clampX(s: Screen, b: Box): Box {
        val maxX = s.widthDp - RIGHT_RESERVE_DP - b.w
        return if (maxX < LEFT_RESERVE_DP) b else b.copy(x = b.x.coerceIn(LEFT_RESERVE_DP, maxX))
    }

    /** True if the box stays out of the clock and system-icon reserves. */
    fun clearOfEdges(s: Screen, b: Box): Boolean =
        b.x >= LEFT_RESERVE_DP - 0.01f && b.x + b.w <= s.widthDp - RIGHT_RESERVE_DP + 0.01f
}
