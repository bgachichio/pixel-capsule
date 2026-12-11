package org.gachichio.capsule.ui.capsule

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.gachichio.capsule.engine.*
import org.gachichio.capsule.model.*
import org.gachichio.capsule.overlay.VoiceController
import kotlin.math.abs

private enum class Mode { COMPACT, EXPANDED, PANEL }

/**
 * Everything the capsule draws. [screen] comes from the phone; [window] is where the service has put the window;
 * [place] asks the service to move or hide it. Black always, because the capsule must read as part of the camera
 * hole in light and dark; colour lives only in the activity's own accent.
 */
@Composable
fun CapsuleRoot(ctx: Context, screen: StateFlow<Screen?>, window: StateFlow<Box>, place: (Box?) -> Unit) {
    val s = screen.collectAsState().value ?: return
    val win by window.collectAsState()
    val settings by Engine.settings.collectAsState()
    val all by ActivityBus.activities.collectAsState()
    val bloom by ActivityBus.bloom.collectAsState()
    val fg by ActivityBus.foreground.collectAsState()
    val locked by ActivityBus.locked.collectAsState()
    val art by MediaWatcher.art.collectAsState()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val haptics = LocalHapticFeedback.current
    val voice = remember { VoiceController(ctx) }
    val voiceState by voice.state.collectAsState()
    val tuning = Tuning(settings.offsetX, settings.offsetY, settings.scale)

    val snoozed by Engine.snoozed.collectAsState()
    val minuteTick = rememberNow(snoozed.isNotEmpty()) / 60_000 // re-check snoozes once a minute
    // Locked: secret activities vanish and every other one loses its text; only live counters (timer, call
    // time) still tick (fresh red team S1). The kind mark and colour stay, as on iPhone's lock screen.
    val list = remember(all, settings, snoozed, minuteTick, locked) {
        Engine.visible(all, settings, snoozed).filter { !locked || it.lockVisibility >= 0 }
            .map { if (locked) it.copy(title = "", detail = "", trailing = "") else it }
    }
    var mode by remember { mutableStateOf(Mode.COMPACT) }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { Engine.panel.collect { if (!ActivityBus.locked.value) mode = Mode.PANEL } }
    DisposableEffect(voice) { onDispose { voice.cancel() } } // critic L6
    // Shade or Quick Settings opened: fold back to compact so the card never sits over them. The capsule itself
    // stays, as iPhone's does over Notification Centre (critic L2: hiding on SystemUI got stuck hidden).
    LaunchedEffect(fg) { if (fg == "com.android.systemui" && mode == Mode.EXPANDED) mode = Mode.COMPACT }
    LaunchedEffect(locked) { if (locked) { mode = Mode.COMPACT; voice.cancel() } }
    LaunchedEffect(list.size) { if (index >= list.size) index = 0; if (list.isEmpty() && mode == Mode.EXPANDED) mode = Mode.COMPACT }

    val hidden = (settings.hideInLandscape && landscape) || fg in settings.hideWhileOpen
    val primary = list.getOrNull(index)
    val second = list.firstOrNull { it != primary }
    val showBloom = bloom != null && settings.blooms && mode == Mode.COMPACT
    val rightOnly = primary?.systemChipLikely == true

    val twoUp = mode == Mode.COMPACT && !showBloom && second != null && !rightOnly && !hidden
    val split = if (twoUp) Geometry.split(s, tuning) else null
    val target: Box? = when {
        hidden -> null
        mode == Mode.PANEL -> Geometry.expanded(s, tuning, 184f)
        mode == Mode.EXPANDED && primary != null -> Geometry.expanded(s, tuning, expandedHeight(primary))
        split != null -> split.first
        showBloom || primary != null -> Geometry.compact(s, tuning, rightOnly)
        else -> null
    }
    val sat = split?.second
    val windowBox = when { target == null -> null; sat != null -> Box(target.x, target.y, sat.x + sat.w - target.x, target.h); else -> target }
    LaunchedEffect(windowBox) { place(windowBox) }
    if (target == null) return

    // Animate size around the cutout centre, so growth looks like it comes out of the camera.
    val spec = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
    val aw by animateFloatAsState(target.w, spec, label = "w")
    val ah by animateFloatAsState(target.h, spec, label = "h")
    val ax by animateFloatAsState(target.x, spec, label = "x")
    val ay by animateFloatAsState(target.y, spec, label = "y")
    val radius = if (mode == Mode.COMPACT) ah / 2 else 34f * settings.scale
    val px = LocalDensityPx()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset(((ax - win.x) * px).toInt(), ((ay - win.y) * px).toInt()) }
                .size(aw.dp, ah.dp)
                .clip(RoundedCornerShape(radius.dp))
                .background(Color.Black)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = describe(primary, bloom, mode, list.size, primary?.let { AppIcons.label(ctx, it.sourcePackage) })
                    if (list.size > 1) stateDescription = "${index + 1} of ${list.size}"
                }
                .pointerInput(primary?.key, mode) {
                    detectTapGestures(
                        onTap = {
                            when (mode) {
                                // No tap action behind the keyguard (fresh red team S2): unlock first, like a notification.
                                Mode.COMPACT -> if (!locked) primary?.let { Engine.perform(ctx, it, Action.OPEN) }
                                Mode.EXPANDED, Mode.PANEL -> Unit // buttons inside handle taps
                            }
                        },
                        onLongPress = {
                            if (mode == Mode.COMPACT && primary != null && !locked) {
                                if (settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                mode = Mode.EXPANDED
                            } else { mode = Mode.COMPACT; voice.cancel() }
                        },
                    )
                }
                .pointerInput(list.size, primary?.key, mode) {
                    var dx = 0f; var dy = 0f
                    detectDragGestures(onDragStart = { dx = 0f; dy = 0f }, onDragEnd = {
                        val n = list.size
                        when {
                            abs(dx) > abs(dy) && abs(dx) > 40f && n > 1 -> {
                                index = (index + (if (dx < 0) 1 else -1) + n) % n
                                if (settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            dy < -30f && mode == Mode.COMPACT && primary != null -> Engine.snooze(primary.key)
                            dy < -30f -> { mode = Mode.COMPACT; voice.cancel() }
                        }
                    }) { _, d -> dx += d.x; dy += d.y }
                },
        ) {
            when {
                mode == Mode.PANEL -> Panel(ctx, settings.pinnedApps, voice, voiceState) { mode = Mode.COMPACT; voice.cancel() }
                mode == Mode.EXPANDED && primary != null -> Expanded(ctx, primary, art[primary.sourcePackage] ?: AppIcons.get(ctx, primary.sourcePackage)) { mode = Mode.COMPACT }
                showBloom -> Compact(s, settings.fontScale, null, bloom, null, rightOnly, target)
                primary != null -> Compact(s, settings.fontScale, primary, null, art[primary.sourcePackage] ?: AppIcons.get(ctx, primary.sourcePackage), rightOnly, target)
            }
        }
        if (sat != null && second != null) {
            Box(
                Modifier.offset { IntOffset(((sat.x - win.x) * px).toInt(), ((sat.y - win.y) * px).toInt()) }
                    .size(sat.w.dp).clip(CircleShape).background(Color.Black)
                    .semantics { contentDescription = "Also running: ${label(second.kind)} ${second.title}"; role = Role.Button }
                    .clickable { index = list.indexOf(second).coerceAtLeast(0) },
                contentAlignment = Alignment.Center,
            ) { KindMark(second, art[second.sourcePackage] ?: AppIcons.get(ctx, second.sourcePackage), (sat.w * 0.62f)) }
        }
    }
}

@Composable private fun LocalDensityPx(): Float = androidx.compose.ui.platform.LocalDensity.current.density

private fun expandedHeight(a: LiveActivity) = when (a.kind) {
    Kind.MEDIA -> 172f; Kind.CALL, Kind.ASSISTANT -> 128f; else -> 120f
}

fun label(k: Kind) = when (k) {
    Kind.RECORDING -> "Recording"; Kind.ASSISTANT -> "Assistant"; Kind.CALL -> "Call"; Kind.VOICE_COMMAND -> "Voice"
    Kind.MIC_IN_USE -> "Microphone in use"; Kind.NAVIGATION -> "Navigation"; Kind.RIDE -> "Ride"; Kind.TIMER -> "Timer"
    Kind.MEDIA -> "Now playing"; Kind.TRIP -> "Trip"; Kind.PROGRESS -> "Progress"; Kind.TORCH -> "Torch"; Kind.GENERIC_ONGOING -> "Running"
}

private fun describe(a: LiveActivity?, b: Bloom?, m: Mode, n: Int, from: String? = null): String = when {
    m == Mode.PANEL -> "Capsule launcher"
    b != null && a == null -> b.label
    a == null -> "Capsule"
    else -> "${label(a.kind)}${from?.let { " from $it" } ?: ""}: ${a.title} ${a.trailing}".trim() +
        (if (m == Mode.COMPACT) ". Tap to open, hold to expand, swipe up to hide for 10 minutes" + (if (n > 1) ", swipe sideways for the next" else "") else "")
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
private fun Compact(s: Screen, fontScale: Float, a: LiveActivity?, b: Bloom?, art: Bitmap?, rightOnly: Boolean, box: Box) {
    val accent = Color(a?.kind?.argb ?: bloomColour(b))
    val now = rememberNow(a?.countdownToElapsedMs != null || a?.countUpFromElapsedMs != null)
    val cutW = s.cutoutRightDp - s.cutoutLeftDp
    Box(Modifier.fillMaxSize()) {
        a?.progress?.let { p -> ProgressRing(p, accent) }
        // Zones are measured from the cutout, not split evenly, so the gap always sits over the camera
        // even when the pill is off-centre (two activities, or right-only beside a Live Update chip).
        val leftW = (s.cutoutLeftDp - 2f - box.x - 7f).coerceAtLeast(0f)
        // Right-only starts at the cutout edge minus PAD, so 3 dp of padding puts the gap exactly on the hole.
        Row(Modifier.fillMaxSize().padding(start = if (rightOnly) 3.dp else 7.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!rightOnly && leftW > 0f) {
                Box(Modifier.width(leftW.dp), contentAlignment = Alignment.CenterStart) {
                    if (a != null) KindMark(a, art, 20f) else Glyph(G.DOT, accent, 18.dp)
                }
            }
            Spacer(Modifier.width((cutW + 4).dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                val text = if (a != null) liveText(a, now) else b?.label.orEmpty()
                if (a?.kind == Kind.MEDIA && a.trailing == "playing" || a?.kind == Kind.ASSISTANT || a?.kind == Kind.RECORDING) Wave(accent)
                else Text(text, color = accent, fontSize = (12f * fontScale).sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

private fun bloomColour(b: Bloom?): Long = when (b?.kind) {
    BloomKind.CHARGING -> 0xFF7EE04A; BloomKind.UNPLUGGED -> 0xFFAEAEB2; BloomKind.RINGER_SILENT -> 0xFFFF453A
    BloomKind.RINGER_VIBRATE -> 0xFFFF9F0A; BloomKind.AUDIO_DEVICE -> 0xFF64D2FF; BloomKind.ERROR -> 0xFFFF453A
    else -> 0xFFFFFFFF
}

/** The left mark: album art for media, otherwise a coloured shape per kind. */
@Composable
fun KindMark(a: LiveActivity, art: Bitmap?, sizeDp: Float) {
    val c = Color(a.kind.argb)
    // Assistant keeps its orb: it comes only from apps on the user's own assistant list, not from free text.
    if (art != null && a.kind != Kind.ASSISTANT) {
        Image(art.asImageBitmap(), null, Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp * .28f).dp)), contentScale = ContentScale.Crop)
        return
    }
    when (a.kind) {
        Kind.RECORDING, Kind.MIC_IN_USE -> Pulse(c, sizeDp)
        Kind.ASSISTANT, Kind.VOICE_COMMAND -> Orb(c, sizeDp)
        Kind.CALL -> Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) { Glyph(G.END, Color.Black, (sizeDp * .7f).dp) }
        else -> Box(Modifier.size((sizeDp * .62f).dp).clip(CircleShape).background(c))
    }
}

@Composable private fun Pulse(c: Color, sizeDp: Float) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(1f, .35f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Box(Modifier.size((sizeDp * .55f).dp).clip(CircleShape).background(c.copy(alpha = a)))
}

@Composable private fun Orb(c: Color, sizeDp: Float) {
    val t = rememberInfiniteTransition(label = "orb")
    val r by t.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "r")
    Canvas(Modifier.size(sizeDp.dp)) {
        drawCircle(Brush.sweepGradient(listOf(c, Color(0xFF0A84FF), Color(0xFFFF375F), c)), radius = size.minDimension / 2.2f)
        drawCircle(Color.Black, radius = size.minDimension / 3.6f)
        rotate(r) { drawCircle(Color.White.copy(alpha = .8f), radius = size.minDimension / 12f, center = Offset(size.width * .78f, size.height / 2)) }
    }
}

/** iOS-style audio bars. Decorative; the description carries the meaning. */
@Composable private fun Wave(c: Color) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "p")
    Canvas(Modifier.size(22.dp, 14.dp).clearAndSetSemantics {}) {
        val n = 5; val bw = size.width / (n * 2 - 1)
        for (i in 0 until n) {
            val h = size.height * (0.35f + 0.65f * abs(kotlin.math.sin(phase + i * 0.9f)))
            drawRoundRect(c, Offset(i * 2 * bw, (size.height - h) / 2), Size(bw, h), CornerRadius(bw / 2))
        }
    }
}

/** Progress drawn around the pill's own outline, as ColorOS does. */
@Composable private fun ProgressRing(p: Float, c: Color) {
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        val sw = 2.2.dp.toPx(); val r = size.height / 2 - sw / 2
        val path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(sw / 2, sw / 2, size.width - sw / 2, size.height - sw / 2, CornerRadius(r))) }
        val pm = PathMeasure().apply { setPath(path, false) }
        val seg = Path(); pm.getSegment(0f, pm.length * p.coerceIn(0f, 1f), seg, true)
        drawPath(path, c.copy(alpha = .18f), style = Stroke(sw))
        drawPath(seg, c, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun Expanded(ctx: Context, a: LiveActivity, art: Bitmap?, collapse: () -> Unit) {
    val accent = Color(a.kind.argb)
    val now = rememberNow(a.countdownToElapsedMs != null || a.countUpFromElapsedMs != null)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KindMark(a, art, 46f)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title.ifEmpty { label(a.kind) }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.detail.isNotEmpty()) Text(a.detail, color = Color.White.copy(alpha = .62f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                AppIcons.label(ctx, a.sourcePackage)?.let { Text("from $it", color = Color.White.copy(alpha = .45f), fontSize = 11.sp, maxLines = 1) }
            }
            Text(liveText(a, now), color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        a.progress?.let { p ->
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(accent))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            for (act in a.actions.filter { it != Action.OPEN }) {
                val (g, desc, bg) = when (act) {
                    Action.PLAY -> Triple(G.PLAY, "Play", Color.White.copy(alpha = .12f))
                    Action.PAUSE -> Triple(G.PAUSE, "Pause", Color.White.copy(alpha = .12f))
                    Action.NEXT -> Triple(G.NEXT, "Next", Color.Transparent)
                    Action.PREVIOUS -> Triple(G.PREV, "Previous", Color.Transparent)
                    Action.STOP -> Triple(G.STOP, "Stop", Color.White.copy(alpha = .12f))
                    Action.HANG_UP -> Triple(G.END, if (a.kind == Kind.ASSISTANT) "End" else "Hang up", Color(0xFFFF453A))
                    else -> continue
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(bg)
                    .semantics { contentDescription = desc; role = Role.Button }
                    .clickable { Engine.perform(ctx, a, act); if (act == Action.HANG_UP || act == Action.STOP) collapse() },
                    contentAlignment = Alignment.Center) { Glyph(g, Color.White, 24.dp) }
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(accent.copy(alpha = .22f))
                .semantics { contentDescription = "Open ${label(a.kind)}"; role = Role.Button }
                .clickable { Engine.perform(ctx, a, Action.OPEN); collapse() }, contentAlignment = Alignment.Center) {
                Text("Open", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The launcher, opened from the Quick Settings tile: pinned apps, voice, memo, stopwatch. */
@Composable
private fun Panel(ctx: Context, pinned: List<String>, voice: VoiceController, vs: VoiceController.State, close: () -> Unit) {
    val pm = ctx.packageManager
    val icons = remember(pinned) {
        pinned.mapNotNull { pkg -> guarded("panel.icon") { pkg to pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() } }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (icons.isEmpty()) Text("Pin up to 6 apps in Pixel Capsule, Activities", color = Color.White.copy(alpha = .62f), fontSize = 13.sp)
            for ((pkg, img) in icons) {
                Image(img, contentDescription = "Open ${guarded("panel.label") { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } ?: pkg}",
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable { Engine.launchPackage(ctx, pkg); close() })
            }
        }
        Spacer(Modifier.weight(1f))
        val status = when (vs) {
            VoiceController.State.Idle -> "Say \"timer 5 minutes\", \"torch on\", \"next song\", \"open Maps\""
            VoiceController.State.Listening -> "Listening…"
            is VoiceController.State.Pending -> "${vs.target}, in 3 s"
            is VoiceController.State.Failed -> vs.message
        }
        Text(status, color = Color.White.copy(alpha = .8f), fontSize = 13.sp, maxLines = 2,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PanelButton(if (vs is VoiceController.State.Idle || vs is VoiceController.State.Failed) "Voice" else "Cancel", Color(0xFFBF5AF2)) {
                if (vs is VoiceController.State.Idle || vs is VoiceController.State.Failed) voice.listen() else voice.cancel()
            }
            PanelButton("Memo", Color(0xFFFF453A)) { Engine.execute(ctx, Command.MemoStart); close() }
            PanelButton("Stopwatch", Color(0xFFFF9F0A)) { Engine.stopwatch(true); close() }
            PanelButton("Close", Color.White) { close() }
        }
    }
}

@Composable private fun PanelButton(text: String, c: Color, onClick: () -> Unit) {
    Box(Modifier.height(40.dp).clip(CircleShape).background(c.copy(alpha = .16f)).clickable(onClick = onClick)
        .padding(horizontal = 14.dp).semantics { role = Role.Button }, contentAlignment = Alignment.Center) {
        Text(text, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
