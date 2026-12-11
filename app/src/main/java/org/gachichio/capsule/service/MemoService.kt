package org.gachichio.capsule.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.IBinder
import org.gachichio.capsule.engine.*
import org.gachichio.capsule.model.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Voice memos to app-private storage (no other app can read them; not backed up). Stop from the capsule or the notification. */
class MemoService : Service() {
    private var rec: MediaRecorder? = null
    private var file: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { finish(save = true); return START_NOT_STICKY }
        if (rec != null) return START_NOT_STICKY
        startForeground(ID, Notifications.ongoing(this, "Recording a memo", ACTION_STOP), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        val dir = File(filesDir, "memos").apply { mkdirs() }
        val f = File(dir, "memo-" + SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.UK).format(Date()) + ".m4a").also { file = it }
        val ok = guarded("memo.start") {
            rec = MediaRecorder(this).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000); setAudioSamplingRate(44_100)
                setMaxDuration(MAX_MS)
                setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) finish(save = true) }
                setOutputFile(f.absolutePath); prepare(); start()
            }
            true
        } ?: false
        if (!ok) { finish(save = false); return START_NOT_STICKY }
        Engine.audio?.let { it.ownRecordingSessions++ }
        val t = SystemElapsed.elapsedMs()
        ActivityBus.upsert(LiveActivity(KEY, Kind.RECORDING, "", "Voice memo", countUpFromElapsedMs = t,
            actions = listOf(Action.STOP), startedAtElapsedMs = t))
        return START_NOT_STICKY
    }

    private fun finish(save: Boolean) {
        val had = rec != null
        guarded("memo.stop") { rec?.stop() }
        rec?.release(); rec = null
        if (had) Engine.audio?.let { if (it.ownRecordingSessions > 0) it.ownRecordingSessions-- }
        if (!save) file?.delete()
        ActivityBus.remove(KEY)
        if (had && save) ActivityBus.bloom(Bloom(BloomKind.MEMO_SAVED, "Memo saved", SystemElapsed.elapsedMs()))
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    override fun onDestroy() { if (rec != null) finish(save = true); super.onDestroy() }

    companion object {
        const val KEY = "memo"; private const val ID = 41; private const val ACTION_STOP = "stop"
        private const val MAX_MS = 60 * 60 * 1000 // one hour cap keeps a forgotten memo from filling the phone
        fun start(ctx: Context) = Trampoline.go(ctx, Trampoline.MEMO)
        fun stop(ctx: Context) { ctx.startService(Notifications.stopIntent(ctx, MemoService::class.java, ACTION_STOP)) }
        fun dir(ctx: Context) = File(ctx.filesDir, "memos")
    }
}
