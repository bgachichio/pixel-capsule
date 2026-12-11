package org.gachichio.capsule.engine

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.provider.AlarmClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.gachichio.capsule.data.CapsuleSettings
import org.gachichio.capsule.data.SettingsRepo
import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Bloom
import org.gachichio.capsule.model.BloomKind
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity
import org.gachichio.capsule.service.ActivityListener
import org.gachichio.capsule.service.MemoService
import org.gachichio.capsule.service.TripService
import java.util.concurrent.ConcurrentHashMap

/** Wires watchers, settings and actions. Lives in the app process; started by the services Android binds. */
@android.annotation.SuppressLint("StaticFieldLeak") // holds only the application context (set from ctx.applicationContext)
object Engine {
    // Lazy so JVM unit tests can use Engine.visible without an Android main thread.
    val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    val settings = MutableStateFlow(CapsuleSettings())
    lateinit var repo: SettingsRepo; private set
    lateinit var app: Context; private set

    @Volatile var listener: ActivityListener? = null
    @Volatile var media: MediaWatcher? = null
    var audio: AudioWatcher? = null; private set
    var events: DeviceEvents? = null; private set
    private var assistantJob: Job? = null

    /** Bumped by the Quick Settings tile; the capsule opens its launcher panel on each change. */
    val panel = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    fun openPanel() { panel.tryEmit(Unit) }

    data class Intents(val open: PendingIntent?, val hangUp: PendingIntent?, val stop: PendingIntent?)
    /** In-memory only. Cleared when the listener disconnects. */
    val pending = ConcurrentHashMap<String, Intents>()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        repo = SettingsRepo(app)
        scope.launch { repo.flow.collect { settings.value = it } }
    }

    /** Called when the overlay exists (accessibility connected). */
    fun startSensors() {
        if (audio != null) return
        val a = AudioWatcher(app).also { it.start() }
        audio = a
        events = DeviceEvents(app).also { it.start() }
        assistantJob = scope.launch {
            combine(a.state, ActivityBus.foreground, settings) { _, _, _ -> }.collect { refreshAssistant() }
        }
    }

    fun stopSensors() {
        assistantJob?.cancel(); assistantJob = null
        audio?.stop(); audio = null; events?.stop(); events = null
        ActivityBus.removeWhere { it.key == AssistantDetector.KEY_ASSISTANT || it.key == AssistantDetector.KEY_MIC || it.key == "torch" }
    }

    fun refreshAssistant() {
        val a = audio ?: return
        val s = settings.value
        val st = a.state.value
        val acts = ActivityBus.activities.value.values
        val notifPkg = acts.firstOrNull { it.kind == Kind.ASSISTANT && it.key.startsWith("n:") }?.sourcePackage
        val otherMedia = acts.any { it.kind == Kind.MEDIA && it.trailing == "playing" && it.sourcePackage !in s.assistantPackages }
        val result = AssistantDetector.evaluate(
            AudioSignals(st.otherMic, st.assistantPlaying, st.voiceCommPlaying, ActivityBus.foreground.value, notifPkg,
                weAreRecording = a.ownRecordingSessions > 0, mediaPlaying = st.mediaPlaying, otherAppMediaSession = otherMedia),
            s.assistantPackages, SystemElapsed.elapsedMs(), s.showMicInUse,
        )
        ActivityBus.remove(AssistantDetector.KEY_ASSISTANT); ActivityBus.remove(AssistantDetector.KEY_MIC)
        if (result != null) ActivityBus.upsert(result)
    }

    /** Swipe up hides one activity for 10 minutes (iOS swipe-to-hide, ColorOS dismiss). In memory only. */
    val snoozed = MutableStateFlow<Map<String, Long>>(emptyMap())
    fun snooze(key: String, nowElapsed: Long = SystemElapsed.elapsedMs()) {
        snoozed.value = snoozed.value + (key to nowElapsed + 10 * 60_000L)
        flash(Bloom(BloomKind.HIDDEN, "Hidden", nowElapsed, undoKey = key), 3000) // tap to undo (critic F18)
    }
    fun unsnooze(key: String) { snoozed.value = snoozed.value - key }

    /** Shows a bloom for [ms], then clears it unless a newer one replaced it. */
    fun flash(b: Bloom, ms: Long = 2000) {
        ActivityBus.bloom(b)
        scope.launch { kotlinx.coroutines.delay(ms); ActivityBus.clearBloom(b) }
    }

    /** Only offered when the source app gave us a real hang-up; otherwise the card would close on a live call (critic F12). */
    fun canHangUp(a: LiveActivity) = pending[a.key]?.hangUp != null
    /** Our own activities (torch, memo, trip, media) always stop; a notification only if its app gave a Stop action. */
    fun canStop(a: LiveActivity) = !a.key.startsWith("n:") || pending[a.key]?.stop != null

    /** The visible, ranked list the overlay draws. */
    fun visible(all: Map<String, LiveActivity>, s: CapsuleSettings, snooze: Map<String, Long> = snoozed.value,
                nowElapsed: Long = SystemElapsed.elapsedMs()): List<LiveActivity> =
        Ranker.rank(dedupeAssistant(all.values.filter { it.sourcePackage !in s.disabledPackages && (snooze[it.key] ?: 0L) <= nowElapsed }))

    // ---------- actions ----------

    fun perform(ctx: Context, a: LiveActivity, action: Action) {
        guarded("perform.$action") {
            when (action) {
                Action.OPEN -> open(ctx, a)
                Action.PLAY -> media?.controllerFor(a.sourcePackage)?.transportControls?.play()
                Action.PAUSE -> media?.controllerFor(a.sourcePackage)?.transportControls?.pause()
                Action.NEXT -> media?.controllerFor(a.sourcePackage)?.transportControls?.skipToNext()
                Action.PREVIOUS -> media?.controllerFor(a.sourcePackage)?.transportControls?.skipToPrevious()
                Action.HANG_UP -> pending[a.key]?.hangUp?.let { send(ctx, it) } ?: open(ctx, a)
                Action.STOP -> when (a.key) {
                    "stopwatch", "test" -> ActivityBus.remove(a.key)
                    "torch" -> torch(ctx, false)
                    "memo" -> MemoService.stop(ctx)
                    "trip" -> TripService.stop(ctx)
                    else -> pending[a.key]?.stop?.let { send(ctx, it) } ?: open(ctx, a)
                }
                Action.CANCEL -> Unit
            }
        }
    }

    private fun open(ctx: Context, a: LiveActivity) {
        val pi = pending[a.key]?.open ?: media?.controllerFor(a.sourcePackage)?.sessionActivity
        if (pi != null) { send(ctx, pi); return }
        if (a.sourcePackage.isNotEmpty()) launchPackage(ctx, a.sourcePackage)
    }

    @Suppress("DEPRECATION")
    private fun send(ctx: Context, pi: PendingIntent) {
        val opts = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= 34) opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        pi.send(ctx, 0, null, null, null, null, opts.toBundle())
    }

    fun launchPackage(ctx: Context, pkg: String) {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: run { Diag.warn("launch", "no launcher for $pkg"); return }
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun setTimer(ctx: Context, seconds: Int) {
        val i = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceIn(1, 86_400))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Pixel Capsule")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (i.resolveActivity(ctx.packageManager) == null) { Diag.warn("timer", "no Clock app handles timers"); return }
        ctx.startActivity(i)
    }

    fun stopwatch(start: Boolean) {
        if (start) ActivityBus.upsert(LiveActivity("stopwatch", Kind.TIMER, "", "Stopwatch",
            countUpFromElapsedMs = SystemElapsed.elapsedMs(), actions = listOf(Action.STOP), startedAtElapsedMs = SystemElapsed.elapsedMs()))
        else ActivityBus.remove("stopwatch")
    }

    fun torch(ctx: Context, on: Boolean) {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: run { Diag.warn("torch", "no flash"); return }
        cm.setTorchMode(id, on)
    }

    /** Finds an installed app by its label for "open <name>". Pure part is [pickApp]; this adds the package list. */
    fun findApp(ctx: Context, name: String): Pair<String, String>? {
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }
        return pickApp(apps, name, settings.value.pinnedApps)
    }

    /**
     * Pinned apps win; then one exact label match; then one prefix match. Two or more candidates is no match:
     * the user is asked to say the full name, never handed whichever came first (red team F2).
     */
    fun pickApp(apps: List<Pair<String, String>>, spoken: String, pinned: List<String>): Pair<String, String>? {
        val n = VoiceGrammar.normalise(spoken)
        if (n.isEmpty()) return null
        val norm = apps.map { Triple(it.first, it.second, VoiceGrammar.normalise(it.second)) }
        norm.filter { it.first in pinned && it.third == n }.singleOrNull()?.let { return it.first to it.second }
        norm.filter { it.third == n }.let { if (it.size == 1) return it[0].first to it[0].second; if (it.size > 1) return null }
        return norm.filter { it.third.startsWith(n) }.singleOrNull()?.let { it.first to it.second }
    }

    fun execute(ctx: Context, c: Command) {
        guarded("voice.$c") {
            val top = visible(ActivityBus.activities.value, settings.value).firstOrNull { it.kind == Kind.MEDIA }
            when (c) {
                is Command.Timer -> setTimer(ctx, c.seconds)
                Command.StopwatchStart -> stopwatch(true)
                Command.StopwatchStop -> stopwatch(false)
                is Command.Torch -> torch(ctx, c.on)
                Command.Play -> top?.let { perform(ctx, it, Action.PLAY) }
                Command.Pause -> top?.let { perform(ctx, it, Action.PAUSE) }
                Command.Next -> top?.let { perform(ctx, it, Action.NEXT) }
                Command.Previous -> top?.let { perform(ctx, it, Action.PREVIOUS) }
                Command.MemoStart -> MemoService.start(ctx)
                Command.MemoStop -> MemoService.stop(ctx)
                Command.TripStart -> TripService.start(ctx)
                Command.TripStop -> TripService.stop(ctx)
                is Command.Open -> findApp(ctx, c.appName)?.let { launchPackage(ctx, it.first) } ?: Diag.warn("open", "no single app matched")
                Command.NoMatch -> Unit
            }
        }
    }
}
