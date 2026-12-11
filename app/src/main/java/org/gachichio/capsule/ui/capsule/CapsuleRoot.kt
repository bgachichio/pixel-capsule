package org.gachichio.capsule.ui.capsule

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.gachichio.capsule.engine.*
import org.gachichio.capsule.model.*
import org.gachichio.capsule.overlay.VoiceController
import kotlin.math.abs
import kotlin.math.min

private enum class Mode { COMPACT, EXPANDED, PANEL }

/** Motion, in one place. Expand overshoots a little, collapse settles fast, small changes sit between. */
private object Motion {
    val expand = spring<Float>(dampingRatio = 0.74f, stiffness = 280f)
    val collapse = spring<Float>(dampingRatio = 0.9f, stiffness = 520f)
    val nudge = spring<Float>(dampingRatio = 0.7f, stiffness = 380f)
    const val EXPANDED_IDLE_MS = 6_000L
    const val PANEL_IDLE_MS = 10_000L
}

/** Capped text: the capsule grows with Android's font size up to 130%, then stops, as iPhone's island does. */
@Composable private fun capSp(v: Float): TextUnit { val f = LocalDensity.current.fontScale; return (v * min(f, 1.3f) / f).sp }
@Composable private fun textFactor(): Float = min(LocalDensity.current.fontScale, 1.3f)
private val Tabular = TextStyle(fontFeatureSettings = "tnum")

/**
 * Everything the capsule draws. [screen] comes from the phone; [window] is where the service has put the window;
 * [place] asks the service to move or hide it. Black always, so it reads as part of the camera hole; colour lives
 * only in the activity's own accent.
 */
@Composable
fun CapsuleRoot(
    ctx: Context, screen: StateFlow<Screen?>, window: StateFlow<Box>, outside: SharedFlow<Unit>, motion: StateFlow<Float>,
    place: (Box?) -> Unit, openShade: () -> Unit,
) {
    val s = screen.collectAsState().value ?: return
    val win by window.collectAsState()
    val settings by Engine.settings.collectAsState()
    val all by ActivityBus.activities.collectAsState()
    val bloom by ActivityBus.bloom.collectAsState()
    val fg by ActivityBus.foreground.collectAsState()
    val locked by ActivityBus.locked.collectAsState()
    val art by MediaWatcher.art.collectAsState()
    val still = motion.collectAsState().value == 0f
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val view = LocalView.current
    fun haptic(c: Int) { if (settings.haptics) view.performHapticFeedback(c) }
    val voice = remember { VoiceController(ctx) }
    val voiceState by voice.state.collectAsState()
    val tuning = Tuning(settings.offsetX, settings.offsetY, settings.scale)
    val scope = rememberCoroutineScope()
    val f = textFactor()

    val snoozed by Engine.snoozed.collectAsState()
    val minuteTick = rememberNow(snoozed.isNotEmpty()) / 60_000 // re-check snoozes once a minute
    // Locked: secret activities vanish and every other one loses its text; live counters still tick (red team S1).
    val list = remember(all, settings, snoozed, minuteTick, locked) {
        Engine.visible(all, settings, snoozed).filter { !locked || it.lockVisibility >= 0 }
            .map { if (locked) it.copy(title = "", detail = "", trailing = "") else it }
    }
    var mode by remember { mutableStateOf(Mode.COMPACT) }
    // Selection is by key, never by position, so a new activity can't slide under the thumb (critic F1).
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var poke by remember { mutableIntStateOf(0) } // any touch inside the card restarts its idle timer
    val primary = list.firstOrNull { it.key == selectedKey } ?: list.firstOrNull()
    val second = list.firstOrNull { it.key != primary?.key }
    fun collapse() { mode = Mode.COMPACT; voice.cancel() }

    LaunchedEffect(primary?.key) { if (mode == Mode.EXPANDED) mode = Mode.COMPACT } // content never swaps in place
    LaunchedEffect(Unit) { Engine.panel.collect { if (!ActivityBus.locked.value) mode = Mode.PANEL } }
    LaunchedEffect(Unit) { outside.collect { if (mode != Mode.COMPACT) collapse() } }
    LaunchedEffect(mode, poke, voiceState) {
        when {
            mode == Mode.EXPANDED -> { delay(Motion.EXPANDED_IDLE_MS); collapse() }
            mode == Mode.PANEL && voiceState is VoiceController.State.Idle -> { delay(Motion.PANEL_IDLE_MS); collapse() }
        }
    }
    DisposableEffect(voice) { onDispose { voice.cancel() } }
    // Shade opened: fold back to compact; the capsule itself stays, as iPhone's does over Notification Centre.
    LaunchedEffect(fg) { if (fg == "com.android.systemui" && mode != Mode.COMPACT) collapse() }
    LaunchedEffect(locked) { if (locked) collapse() }
    LaunchedEffect(list.isEmpty()) { if (list.isEmpty() && mode == Mode.EXPANDED) mode = Mode.COMPACT }

    // Landscape hides it for video and games, except a call, which never disappears (critic F19).
    val hidden = settings.hideInLandscape && landscape && primary?.kind != Kind.CALL
    // Undo, lock and error blooms always show; the setting only governs the decorative ones.
    val bloomOn = bloom?.let { settings.blooms || it.kind in setOf(BloomKind.HIDDEN, BloomKind.LOCKED, BloomKind.ERROR) } == true
    val showBloom = bloomOn && mode == Mode.COMPACT
    val rightOnly = primary?.systemChipLikely == true

    val twoUp = mode == Mode.COMPACT && !showBloom && second != null && !rightOnly && !hidden
    val split = if (twoUp) Geometry.split(s, tuning) else null
    val target: Box? = when {
        hidden -> null
        mode == Mode.PANEL -> Geometry.expanded(s, tuning, panelHeight(f))
        mode == Mode.EXPANDED && primary != null -> Geometry.expanded(s, tuning, expandedHeight(primary, f))
        split != null -> split.first
        showBloom || primary != null -> Geometry.compact(s, tuning, rightOnly)
        else -> null
    }
    val sat = split?.second
    val windowBox = when { target == null -> null; sat != null -> Box(target.x, target.y, sat.x + sat.w - target.x, target.h); else -> target }
    LaunchedEffect(windowBox) { place(windowBox) }

    // The container grows out of, and shrinks back into, the camera hole: idle is the circle around the cutout.
    val idle = Geometry.idle(s, tuning)
    val shown = target ?: idle
    val cardRadius = 34f * settings.scale
    val ax = remember { Animatable(idle.x) }; val ay = remember { Animatable(idle.y) }
    val aw = remember { Animatable(idle.w) }; val ah = remember { Animatable(idle.h) }
    val ar = remember { Animatable(idle.h / 2) }; val fade = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shown, mode) {
        val spec: AnimationSpec<Float> = when { still -> snap(); shown.h > ah.value + 1 -> Motion.expand; shown.h < ah.value - 1 -> Motion.collapse; else -> Motion.nudge }
        val r = if (mode == Mode.COMPACT || target == null) shown.h / 2 else min(cardRadius, shown.h / 2)
        launch { ax.animateTo(shown.x, spec) }; launch { ay.animateTo(shown.y, spec) }
        launch { aw.animateTo(shown.w, spec) }; launch { ah.animateTo(shown.h, spec) }
        launch { ar.animateTo(r, spec) }
        val fadeSpec: AnimationSpec<Float> = if (still) snap() else if (target == null) tween(90, delayMillis = 200) else tween(120)
        fade.animateTo(if (target == null) 0f else 1f, fadeSpec)
    }
    fun lockedNudge() {
        haptic(HapticFeedbackConstants.REJECT)
        Engine.flash(Bloom(BloomKind.LOCKED, "Unlock", SystemElapsed.elapsedMs()), 1200)
        if (!still) scope.launch { for (x in listOf(3f, -3f, 2f, 0f)) shake.animateTo(x, tween(40)) }
    }
    fun expand() { if (primary != null && !locked) { selectedKey = primary.key; haptic(HapticFeedbackConstants.LONG_PRESS); mode = Mode.EXPANDED } }
    fun tapCompact() {
        val b = bloom
        val undo = b?.undoKey
        when {
            showBloom && b != null && undo != null -> { Engine.unsnooze(undo); ActivityBus.clearBloom(b) }
            locked -> lockedNudge()
            else -> primary?.let { Engine.perform(ctx, it, Action.OPEN) }
        }
    }
    fun cycle(step: Int) {
        if (list.size < 2) return
        val i = list.indexOfFirst { it.key == primary?.key }.coerceAtLeast(0)
        selectedKey = list[(i + step + list.size) % list.size].key
        haptic(HapticFeedbackConstants.CLOCK_TICK)
    }
    if (fade.value == 0f && target == null) return
    val px = LocalDensity.current.density
    val hint = 24.dp.value * px; val sideways = 32.dp.value * px

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset(((ax.value - win.x + shake.value) * px).toInt(), ((ay.value - win.y) * px).toInt()) }
                .size(aw.value.dp, ah.value.dp)
                .graphicsLayer { alpha = fade.value; shape = RoundedCornerShape(min(ar.value, ah.value / 2).dp); clip = true }
                .background(Color.Black)
                .semantics(mergeDescendants = mode == Mode.COMPACT) {
                    contentDescription = describe(primary, if (showBloom) bloom else null, mode, primary?.let { AppIcons.label(ctx, it.sourcePackage) })
                    if (mode == Mode.COMPACT) {
                        role = Role.Button
                        // TalkBack can't hold or swipe on the pill, so every gesture is also an action (critic F4).
                        onClick(if (locked) "Unlock to open" else "Open") { tapCompact(); true }
                        if (!locked && primary != null) onLongClick("Expand") { expand(); true }
                        customActions = buildList {
                            if (primary != null) add(CustomAccessibilityAction("Hide for 10 minutes") { Engine.snooze(primary.key); true })
                            if (list.size > 1) add(CustomAccessibilityAction("Next activity") { cycle(1); true })
                        }
                        if (list.size > 1) stateDescription = "${list.indexOfFirst { it.key == primary?.key } + 1} of ${list.size}"
                    } else customActions = listOf(CustomAccessibilityAction("Close") { collapse(); true })
                }
                .pointerInput(primary?.key, mode, locked, bloom) {
                    detectTapGestures(
                        onTap = { if (mode == Mode.COMPACT) tapCompact() else poke++ },
                        onLongPress = { if (mode == Mode.COMPACT) { if (locked) lockedNudge() else expand() } else collapse() },
                    )
                }
                .pointerInput(list.size, primary?.key, mode) {
                    var dx = 0f; var dy = 0f
                    detectDragGestures(onDragStart = { dx = 0f; dy = 0f }, onDragEnd = {
                        when {
                            abs(dx) > abs(dy) && abs(dx) > sideways && mode == Mode.COMPACT -> cycle(if (dx < 0) 1 else -1)
                            dy > hint && mode == Mode.COMPACT -> openShade() // the shade still opens from the middle (critic F3)
                            dy < -hint && mode == Mode.COMPACT && primary != null -> Engine.snooze(primary.key)
                            dy < -hint -> collapse()
                        }
                    }) { _, d -> dx += d.x; dy += d.y }
                },
        ) {
            if (target != null) {
                val key = when { mode == Mode.PANEL -> "panel"; mode == Mode.EXPANDED -> "x:${primary?.key}"; showBloom -> "b:${bloom?.kind}"; else -> "c:${primary?.key}" }
                AnimatedContent(
                    targetState = key, label = "content", contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        if (still) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(200, delayMillis = 110)) + scaleIn(tween(240, delayMillis = 110), initialScale = .94f)) togetherWith
                            fadeOut(tween(90)) using SizeTransform(clip = false)
                    },
                ) { k ->
                    // Laid out at the final size, so the growing container reveals it instead of reflowing it.
                    Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopCenter, unbounded = true).requiredSize(target.w.dp, target.h.dp)) {
                        when {
                            k == "panel" -> Panel(ctx, settings.pinnedApps, voice, voiceState, still, f, onTouch = { poke++ }) { collapse() }
                            k.startsWith("x:") && primary != null -> Expanded(ctx, primary, artFor(ctx, art, primary), still, f, onTouch = { poke++ }) { collapse() }
                            k.startsWith("b:") -> Compact(s, null, bloom, null, rightOnly, target, still)
                            primary != null -> Compact(s, primary, null, artFor(ctx, art, primary), rightOnly, target, still)
                        }
                    }
                }
            }
        }
        if (sat != null && second != null) Satellite(ctx, sat, win, px, second, artFor(ctx, art, second), still) { selectedKey = second.key }
    }
}

private fun artFor(ctx: Context, art: Map<String, Bitmap>, a: LiveActivity) = art[a.sourcePackage] ?: AppIcons.get(ctx, a.sourcePackage)

/** The second activity's circle springs out of the pill's right end. */
@Composable
private fun Satellite(ctx: Context, sat: Box, win: Box, px: Float, a: LiveActivity, art: Bitmap?, still: Boolean, onTap: () -> Unit) {
    val k = remember(a.key) { Animatable(if (still) 1f else .4f) }
    LaunchedEffect(a.key) { if (!still) k.animateTo(1f, Motion.nudge) }
    Box(
        Modifier.offset { IntOffset(((sat.x - win.x) * px).toInt(), ((sat.y - win.y) * px).toInt()) }
            .size(sat.w.dp).graphicsLayer { scaleX = k.value; scaleY = k.value; alpha = k.value; transformOrigin = TransformOrigin(0f, .5f) }
            .clip(CircleShape).background(Color.Black)
            .semantics { contentDescription = "Also running: ${label(a.kind)} ${a.title}".trim(); role = Role.Button }
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) { KindMark(a, art, sat.w * 0.62f, still) }
}

/** Measured from what the card holds, so large text never pushes the buttons out (critic F5). */
internal fun expandedHeight(a: LiveActivity, f: Float): Float {
    val mark = if (a.kind == Kind.MEDIA) 56f else 44f
    val header = maxOf(mark, 52f * f)
    val actions = visibleActions(a).isNotEmpty()
    return 28f + header + (if (a.progress != null) 16f else 0f) + (if (actions) 16f + 56f else 0f)
}

private fun panelHeight(f: Float) = 168f + 48f * f

/** Hang up only when the app gave us one; Open is the header, not a button. */
internal fun visibleActions(a: LiveActivity) = a.actions.filter { it != Action.OPEN && it != Action.CANCEL && (it != Action.HANG_UP || Engine.canHangUp(a)) && (it != Action.STOP || Engine.canStop(a)) }

fun label(k: Kind) = when (k) {
    Kind.RECORDING -> "Recording"; Kind.ASSISTANT -> "Assistant"; Kind.CALL -> "Call"; Kind.VOICE_COMMAND -> "Voice"
    Kind.MIC_IN_USE -> "Microphone in use"; Kind.NAVIGATION -> "Navigation"; Kind.RIDE -> "Ride"; Kind.TIMER -> "Timer"
    Kind.MEDIA -> "Now playing"; Kind.TRIP -> "Trip"; Kind.PROGRESS -> "Progress"; Kind.TORCH -> "Torch"; Kind.GENERIC_ONGOING -> "Running"
}

/** What TalkBack reads. Gestures are actions, so the text names the activity and nothing else. */
private fun describe(a: LiveActivity?, b: Bloom?, m: Mode, from: String?): String = when {
    m == Mode.PANEL -> "Capsule launcher"
    b != null -> if (b.undoKey != null) "Hidden for 10 minutes. Double-tap to undo" else b.label
    a == null -> "Capsule"
    else -> "${label(a.kind)}${from?.let { " from $it" } ?: ""}: ${a.title} ${a.trailing}".trim()
}

/** A one-second ticker, only while something on screen counts. */
@Composable
fun rememberNow(active: Boolean): Long {
    var now by remember { mutableLongStateOf(SystemElapsed.elapsedMs()) }
    LaunchedEffect(active) {
        while (active) { now = SystemElapsed.elapsedMs(); delay(1000 - now % 1000) }
    }
    return now
}

fun liveText(a: LiveActivity, now: Long): String = when {
    a.countdownToElapsedMs != null -> formatMmSs(a.countdownToElapsedMs - now)
    a.countUpFromElapsedMs != null -> formatMmSs(now - a.countUpFromElapsedMs)
    else -> a.trailing
}

@Composable
private fun Compact(s: Screen, a: LiveActivity?, b: Bloom?, art: Bitmap?, rightOnly: Boolean, box: Box, still: Boolean) {
    val accent = Color(a?.kind?.argb ?: bloomColour(b))
    val now = rememberNow(a?.countdownToElapsedMs != null || a?.countUpFromElapsedMs != null)
    val cutW = s.cutoutRightDp - s.cutoutLeftDp
    Box(Modifier.fillMaxSize()) {
        a?.progress?.let { p -> ProgressRing(p, accent, still) }
        // Zones are measured from the cutout, so the gap sits over the camera even when the pill is off-centre.
        val leftW = (s.cutoutLeftDp - 2f - box.x - 7f).coerceAtLeast(0f)
        Row(Modifier.fillMaxSize().padding(start = if (rightOnly) 3.dp else 7.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!rightOnly && leftW > 0f) {
                Box(Modifier.width(leftW.dp), contentAlignment = Alignment.CenterStart) {
                    if (a != null) KindMark(a, art, 20f, still) else Glyph(G.DOT, accent, 18.dp)
                }
            }
            Spacer(Modifier.width((cutW + 4).dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                // Only music gets bars; an assistant says Listening or Speaking, a memo shows its time (critic F17).
                if (a?.kind == Kind.MEDIA && a.trailing == "playing") Wave(accent, still)
                else Text(if (a != null) liveText(a, now) else b?.label.orEmpty(), color = accent, fontSize = capSp(12f),
                    fontWeight = FontWeight.SemiBold, style = Tabular, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun bloomColour(b: Bloom?): Long = when (b?.kind) {
    BloomKind.CHARGING -> 0xFF7EE04A; BloomKind.UNPLUGGED, BloomKind.HIDDEN, BloomKind.LOCKED -> 0xFFAEAEB2
    BloomKind.RINGER_SILENT, BloomKind.ERROR -> 0xFFFF453A; BloomKind.RINGER_VIBRATE -> 0xFFFF9F0A
    BloomKind.AUDIO_DEVICE -> 0xFF64D2FF
    else -> 0xFFFFFFFF
}

/** The left mark: album art or the app's icon, otherwise a coloured shape per kind. */
@Composable
fun KindMark(a: LiveActivity, art: Bitmap?, sizeDp: Float, still: Boolean) {
    val c = Color(a.kind.argb)
    // Assistant keeps its orb: it comes only from apps on the user's own assistant list, not from free text.
    if (art != null && a.kind != Kind.ASSISTANT) {
        Image(art.asImageBitmap(), null, Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp * .25f).dp)), contentScale = ContentScale.Crop)
        return
    }
    when (a.kind) {
        Kind.RECORDING, Kind.MIC_IN_USE -> Pulse(c, sizeDp, still)
        Kind.ASSISTANT, Kind.VOICE_COMMAND -> Orb(c, sizeDp, still)
        Kind.CALL -> Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) { Glyph(G.PHONE, Color.Black, (sizeDp * .66f).dp) }
        else -> Box(Modifier.size((sizeDp * .62f).dp).clip(CircleShape).background(c))
    }
}

@Composable private fun Pulse(c: Color, sizeDp: Float, still: Boolean) {
    val a = if (still) 1f else rememberInfiniteTransition(label = "pulse")
        .animateFloat(1f, .35f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a").value
    Box(Modifier.size((sizeDp * .55f).dp).graphicsLayer { alpha = a }.clip(CircleShape).background(c))
}

/** A breathing glow, not a spinner: 1.0 to 1.08 over 1.6 s, the colours turning slowly. */
@Composable private fun Orb(c: Color, sizeDp: Float, still: Boolean) {
    val t = rememberInfiniteTransition(label = "orb")
    val breath = if (still) 1f else t.animateFloat(1f, 1.08f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b").value
    val turn = if (still) 0f else t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "r").value
    Canvas(Modifier.size(sizeDp.dp).graphicsLayer { scaleX = breath; scaleY = breath }) {
        rotate(turn) { drawCircle(Brush.sweepGradient(listOf(c, Color(0xFF0A84FF), Color(0xFFFF375F), c)), radius = size.minDimension / 2.2f) }
        drawCircle(Color.Black, radius = size.minDimension / 3.4f)
    }
}

/** iOS-style audio bars. Decorative; the description carries the meaning. */
@Composable private fun Wave(c: Color, still: Boolean) {
    val phase = if (still) 1f else rememberInfiniteTransition(label = "wave")
        .animateFloat(0f, 6.283f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "p").value
    Canvas(Modifier.size(22.dp, 14.dp).clearAndSetSemantics {}) {
        val n = 5; val bw = size.width / (n * 2 - 1)
        for (i in 0 until n) {
            val h = size.height * (0.35f + 0.65f * abs(kotlin.math.sin(phase + i * 0.9f)))
            drawRoundRect(c, Offset(i * 2 * bw, (size.height - h) / 2), Size(bw, h), CornerRadius(bw / 2))
        }
    }
}

/** Progress drawn round the pill's outline from top centre, clockwise, as ColorOS does. Path built once per size. */
@Composable private fun ProgressRing(p: Float, c: Color, still: Boolean) {
    val spec: AnimationSpec<Float> = if (still) snap() else tween(300)
    val shown by animateFloatAsState(p.coerceIn(0f, 1f), spec, label = "ring")
    val cache = remember { RingCache() }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        val sw = 2.2.dp.toPx(); val r = size.height / 2 - sw / 2
        if (cache.size != size) {
            cache.size = size
            cache.path = Path().apply { addRoundRect(RoundRect(sw / 2, sw / 2, size.width - sw / 2, size.height - sw / 2, CornerRadius(r))) }
            cache.pm.setPath(cache.path, false)
        }
        val path = cache.path; val pm = cache.pm
        val len = pm.length; val start = size.width / 2 - sw / 2 - r // the outline starts after the top-left corner
        val end = start + len * shown
        val seg = Path()
        pm.getSegment(start, min(end, len), seg, true)
        if (end > len) pm.getSegment(0f, end - len, seg, true)
        drawPath(path, c.copy(alpha = .18f), style = Stroke(sw))
        drawPath(seg, c, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** Plain holder, not state: the path is rebuilt only when the pill changes size, never per frame. */
private class RingCache { var size = Size.Zero; var path = Path(); val pm = PathMeasure() }

@Composable
private fun Expanded(ctx: Context, a: LiveActivity, art: Bitmap?, still: Boolean, f: Float, onTouch: () -> Unit, collapse: () -> Unit) {
    val accent = Color(a.kind.argb)
    val now = rememberNow(a.countdownToElapsedMs != null || a.countUpFromElapsedMs != null)
    val from = AppIcons.label(ctx, a.sourcePackage)
    val canOpen = a.sourcePackage.isNotEmpty()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        // The header is the Open button, as on iPhone: tap the card's top to go to the app.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .then(if (canOpen) Modifier.clickable(onClickLabel = "Open ${from ?: label(a.kind)}") { Engine.perform(ctx, a, Action.OPEN); collapse() } else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindMark(a, art, if (a.kind == Kind.MEDIA) 56f else 44f, still)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title.ifEmpty { label(a.kind) }, color = Color.White, fontSize = capSp(15f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.detail.isNotEmpty()) Text(a.detail, color = Color.White.copy(alpha = .62f), fontSize = capSp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Attribution stays on the card: it is what makes a fake "call" from another app visible (red team F1).
                from?.let { Text("from $it", color = Color.White.copy(alpha = .55f), fontSize = capSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Text(liveText(a, now), color = accent, fontSize = capSp(15f), fontWeight = FontWeight.SemiBold, style = Tabular, maxLines = 1)
        }
        a.progress?.let { p ->
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(accent))
            }
        }
        val acts = visibleActions(a)
        if (acts.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                for (act in acts) {
                    // One primary per card: Play or Pause white and large, Hang up red; the rest quiet.
                    val (g, desc, size, bg, fg) = when (act) {
                        Action.PLAY -> Btn(G.PLAY, "Play", 56, Color.White, Color.Black)
                        Action.PAUSE -> Btn(G.PAUSE, "Pause", 56, Color.White, Color.Black)
                        Action.NEXT -> Btn(G.NEXT, "Next", 48, Color.Transparent, Color.White)
                        Action.PREVIOUS -> Btn(G.PREV, "Previous", 48, Color.Transparent, Color.White)
                        Action.STOP -> Btn(G.STOP, if (a.kind == Kind.TORCH) "Turn off" else "Stop", 52, Color.White.copy(alpha = .14f), Color.White)
                        Action.HANG_UP -> Btn(G.END, if (a.kind == Kind.ASSISTANT) "End" else "Hang up", 56, Color(0xFFFF453A), Color.White)
                        else -> continue
                    }
                    Box(Modifier.size(size.dp).clip(CircleShape).background(bg)
                        .clickable(onClickLabel = desc) { onTouch(); Engine.perform(ctx, a, act); if (act == Action.HANG_UP || act == Action.STOP) collapse() }
                        .semantics { contentDescription = desc; role = Role.Button },
                        contentAlignment = Alignment.Center) { Glyph(g, fg, (size * .44f).dp) }
                }
            }
        }
    }
}

private data class Btn(val g: G, val desc: String, val size: Int, val bg: Color, val fg: Color)

/** The launcher, opened from the Quick Settings tile. Voice is the hero; it closes on an outside tap or after 10 s. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Panel(ctx: Context, pinned: List<String>, voice: VoiceController, vs: VoiceController.State, still: Boolean, f: Float,
                  onTouch: () -> Unit, close: () -> Unit) {
    val pm = ctx.packageManager
    val icons = remember(pinned) {
        pinned.mapNotNull { pkg -> guarded("panel.icon") { pkg to pm.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap() } }
    }
    val busy = vs is VoiceController.State.Listening || vs is VoiceController.State.Pending
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            if (icons.isEmpty()) Text("Pin apps in Studio, Activities", color = Color.White.copy(alpha = .62f), fontSize = capSp(13f),
                modifier = Modifier.align(Alignment.CenterVertically))
            for ((pkg, img) in icons) {
                Image(img, contentDescription = "Open ${AppIcons.label(ctx, pkg) ?: "app"}",
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable { Engine.launchPackage(ctx, pkg); close() })
            }
        }
        Spacer(Modifier.height(14.dp))
        val status = when (vs) {
            VoiceController.State.Idle -> "Try \"timer 5 minutes\", \"torch on\" or \"open Maps\""
            VoiceController.State.Listening -> "Listening…"
            is VoiceController.State.Pending -> "${vs.target} in 3 s. Tap the orb to cancel"
            is VoiceController.State.Failed -> vs.message
        }
        Text(status, color = Color.White.copy(alpha = .8f), fontSize = capSp(13f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = (34 * f).dp).semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            PanelAction("Memo", 48, Color(0xFFFF453A), f, { Glyph(G.MIC, Color(0xFFFF453A), 22.dp) }) { Engine.execute(ctx, Command.MemoStart); close() }
            PanelAction(if (busy) "Cancel" else "Voice", 56, Color(0xFFBF5AF2), f, {
                if (busy) Glyph(G.STOP, Color.White, 22.dp) else Orb(Color(0xFFBF5AF2), 34f, still)
            }) { onTouch(); if (busy) voice.cancel() else voice.listen() }
            PanelAction("Stopwatch", 48, Color(0xFFFF9F0A), f, { Glyph(G.TIMER, Color(0xFFFF9F0A), 22.dp) }) { Engine.stopwatch(true); close() }
        }
    }
}

@Composable
private fun PanelAction(text: String, size: Int, c: Color, f: Float, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClickLabel = text, onClick = onClick)
        .semantics(mergeDescendants = true) { role = Role.Button }) {
        Box(Modifier.size(size.dp).clip(CircleShape).background(c.copy(alpha = .18f)), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(text, color = Color.White.copy(alpha = .8f), fontSize = capSp(11f), maxLines = 1, modifier = Modifier.heightIn(min = (14 * f).dp))
    }
}
