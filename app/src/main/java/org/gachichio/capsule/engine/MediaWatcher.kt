package org.gachichio.capsule.engine

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity

/** Reads real media sessions (critic F2): title, artist, artwork, state and controls. Needs notification access. */
class MediaWatcher(private val ctx: Context, private val listener: ComponentName, private val clock: Clock = SystemElapsed) {
    private val msm = ctx.getSystemService(MediaSessionManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val controllers = mutableMapOf<String, Pair<MediaController, MediaController.Callback>>()


    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> sync(list.orEmpty()) }

    fun start() {
        guarded("media.start") {
            msm.addOnActiveSessionsChangedListener(sessionsListener, listener, main)
            sync(msm.getActiveSessions(listener))
        }
    }

    fun stop() {
        guarded("media.stop") { msm.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.values.forEach { (c, cb) -> c.unregisterCallback(cb) }
        controllers.clear(); _art.value = emptyMap()
        ActivityBus.removeWhere { it.kind == Kind.MEDIA }
    }

    fun controllerFor(pkg: String): MediaController? = controllers[pkg]?.first

    private fun sync(list: List<MediaController>) {
        val live = list.associateBy { it.packageName }
        (controllers.keys - live.keys).forEach { pkg ->
            controllers.remove(pkg)?.let { (c, cb) -> c.unregisterCallback(cb) }
            ActivityBus.remove(key(pkg)); _art.value = _art.value - pkg
        }
        live.forEach { (pkg, c) ->
            if (pkg !in controllers) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = publish(c)
                    override fun onMetadataChanged(metadata: MediaMetadata?) = publish(c)
                    override fun onSessionDestroyed() { ActivityBus.remove(key(pkg)) }
                }
                c.registerCallback(cb, main); controllers[pkg] = c to cb
            }
            publish(c)
        }
    }

    private fun publish(c: MediaController) {
        val pkg = c.packageName
        val st = c.playbackState
        val playing = st?.state == PlaybackState.STATE_PLAYING || st?.state == PlaybackState.STATE_BUFFERING
        val paused = st?.state == PlaybackState.STATE_PAUSED
        if (!playing && !paused) { ActivityBus.remove(key(pkg)); return }
        val md = c.metadata
        val title = NotificationMapper.clean(md?.getString(MediaMetadata.METADATA_KEY_TITLE))
        val artist = NotificationMapper.clean(md?.getString(MediaMetadata.METADATA_KEY_ARTIST))
        val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val pos = st?.position ?: 0L
        val bmp = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        _art.value = if (bmp != null) _art.value + (pkg to scaled(bmp)) else _art.value - pkg
        ActivityBus.upsert(LiveActivity(
            key = key(pkg), kind = Kind.MEDIA, sourcePackage = pkg, title = title, detail = artist,
            trailing = if (playing) "playing" else "paused",
            progress = if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else null,
            actions = listOf(Action.OPEN, Action.PREVIOUS, if (playing) Action.PAUSE else Action.PLAY, Action.NEXT),
            // paused media sits below anything live
            priority = if (playing) Kind.MEDIA.defaultPriority else 30,
            startedAtElapsedMs = clock.elapsedMs(),
        ))
    }

    /** Keep artwork small: a 1000 px bitmap is 4 MB; the capsule needs 168 px (56 dp at 3x). */
    private fun scaled(b: Bitmap): Bitmap {
        val max = 168
        if (b.width <= max && b.height <= max) return b
        val r = max.toFloat() / maxOf(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * r).toInt().coerceAtLeast(1), (b.height * r).toInt().coerceAtLeast(1), true)
    }

    companion object {
        fun key(pkg: String) = "m:$pkg"
        /** Artwork lives here, not in LiveActivity, so the bus stays small; dropped with the session. */
        private val _art = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
        val art: StateFlow<Map<String, Bitmap>> = _art
    }
}
