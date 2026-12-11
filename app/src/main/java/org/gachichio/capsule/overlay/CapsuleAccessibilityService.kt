package org.gachichio.capsule.overlay

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.gachichio.capsule.engine.*
import org.gachichio.capsule.ui.capsule.CapsuleRoot

/**
 * Draws the capsule in a TYPE_ACCESSIBILITY_OVERLAY window, the one window type an app can place above the
 * status bar and around the camera (critic F1). The window is always exactly the size of what is drawn, so every
 * touch outside the capsule reaches the status bar or the app below.
 */
class CapsuleAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var view: View? = null
    private var owner: OverlayOwner? = null
    private var keyboards: Set<String> = emptySet()
    private var shrinkToken: Runnable? = null

    private val _screen = MutableStateFlow<Screen?>(null)
    private val _window = MutableStateFlow(Box(0f, 0f, 1f, 1f))
    /** A touch anywhere outside the window: the expanded card or panel folds away, as on iPhone (critic F2). */
    private val _outside = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Android's animator duration scale; 0 means the user turned animations off. */
    private val _motion = MutableStateFlow(1f)
    private var animMs = ANIM_MS
    /** Re-reads the animation scale the moment the user changes it in Developer options, not only on connect. */
    private val scaleWatch = object : android.database.ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = measure()
    }

    private val lp = WindowManager.LayoutParams(
        1, 1,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
        title = "Pixel Capsule"
    }

    override fun onServiceConnected() {
        alive.value = true
        wm = getSystemService(WindowManager::class.java)
        keyboards = guarded("a11y.ime") {
            getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }.toSet()
        } ?: emptySet()
        measure()
        guarded("a11y.scaleWatch") {
            contentResolver.registerContentObserver(
                android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE), false, scaleWatch)
        }
        val o = OverlayOwner().also { owner = it }
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                CapsuleRoot(this@CapsuleAccessibilityService, _screen, _window, _outside, _motion, ::place,
                    openShade = { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) })
            }
        }
        // A plain frame around Compose, only to catch ACTION_OUTSIDE, which Compose's pointer input never sees.
        val v = object : FrameLayout(this) {
            override fun dispatchTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) { _outside.tryEmit(Unit); return false }
                return super.dispatchTouchEvent(e)
            }
        }.apply { addView(compose); visibility = View.GONE }
        o.start(v)
        guarded("a11y.addView") { wm?.addView(v, lp); view = v }
        Engine.startSensors()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg in keyboards) return
        ActivityBus.setForeground(pkg)
    }

    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        measure()
    }

    override fun onDestroy() { teardown(); super.onDestroy() }
    override fun onUnbind(intent: android.content.Intent?): Boolean { teardown(); return super.onUnbind(intent) }

    private fun teardown() {
        if (!alive.value) return
        alive.value = false
        Engine.stopSensors()
        guarded("a11y.scaleWatch") { contentResolver.unregisterContentObserver(scaleWatch) }
        shrinkToken?.let { main.removeCallbacks(it) }
        view?.let { v -> guarded("a11y.removeView") { wm?.removeView(v) } }
        owner?.stop(); owner = null; view = null
    }

    /** Reads the real cutout and status bar from the phone. Nothing here is a guessed Pixel figure. */
    private fun measure() {
        val k = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        _motion.value = k; animMs = (ANIM_MS * k).toLong() // the window waits exactly as long as the spring runs (critic F15)
        val m = wm?.currentWindowMetrics ?: return
        val d = resources.displayMetrics.density
        val ins = m.windowInsets
        val sb = ins.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top / d
        // The bounding box can span the whole status bar (Pixel 9 Pro: 0 to 204 px), so read the hole's real shape
        // from the cutout path and keep the box only as a fallback (measured on the phone 2026-12-11).
        val cut = ins.displayCutout
        val r = cut?.cutoutPath?.let { p ->
            val f = android.graphics.RectF(); p.computeBounds(f, true)
            f.takeUnless { it.isEmpty || it.top > sb * d }?.let { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
        } ?: cut?.boundingRectTop?.takeUnless { it.isEmpty }
        val w = m.bounds.width() / d
        _screen.value = if (r != null) Screen(w, r.left / d, r.top / d, r.right / d, r.bottom / d)
        else { // no top cutout (landscape, or a phone without one): a virtual one in the middle of the status bar
            val h = (sb * 0.5f).coerceAtLeast(16f)
            Screen(w, w / 2f, (sb - h) / 2f, w / 2f, (sb + h) / 2f)
        }
        Diag.info("geometry", "measured: width ${w.toInt()} dp, status bar ${"%.1f".format(sb)} dp, cutout " +
            (r?.let { "${it.width()}x${it.height()} px at ${it.left},${it.top}" } ?: "none"))
    }

    /** Called by the composable. Null hides the window and lets every touch through. */
    private fun place(target: Box?) {
        val v = view ?: return
        val d = resources.displayMetrics.density
        shrinkToken?.let { main.removeCallbacks(it) }; shrinkToken = null
        if (target == null) {
            val hide = Runnable {
                v.visibility = View.GONE
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                lp.width = 1; lp.height = 1
                guarded("a11y.hide") { wm?.updateViewLayout(v, lp) }
            }
            shrinkToken = hide; main.postDelayed(hide, animMs); return
        }
        val cur = _window.value
        val grow = if (v.visibility == View.VISIBLE) union(cur, target) else target
        apply(v, grow, d)
        if (grow != target) { val s = Runnable { apply(v, target, d) }; shrinkToken = s; main.postDelayed(s, animMs) }
    }

    private fun apply(v: View, b: Box, d: Float) {
        _window.value = b
        lp.x = (b.x * d).toInt(); lp.y = (b.y * d).toInt()
        lp.width = (b.w * d).toInt().coerceAtLeast(1); lp.height = (b.h * d).toInt().coerceAtLeast(1)
        lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        v.visibility = View.VISIBLE
        guarded("a11y.place") { wm?.updateViewLayout(v, lp) }
    }

    private fun union(a: Box, b: Box): Box {
        val x = minOf(a.x, b.x); val y = minOf(a.y, b.y)
        return Box(x, y, maxOf(a.x + a.w, b.x + b.w) - x, maxOf(a.y + a.h, b.y + b.h) - y)
    }

    companion object {
        /** Longest spring (expand) settles within this at animator scale 1. */
        const val ANIM_MS = 460L
        private val alive = MutableStateFlow(false)
        /** True while Android has the service bound. Setup uses it to spot Advanced Protection blocking it. */
        val running: StateFlow<Boolean> = alive
    }
}
