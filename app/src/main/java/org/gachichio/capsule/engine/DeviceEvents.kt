package org.gachichio.capsule.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Bloom
import org.gachichio.capsule.model.BloomKind
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity

/** One-off "blooms" (charging, ringer mode, earbuds) and the torch pill. All system broadcasts, no permission. */
class DeviceEvents(private val ctx: Context, private val clock: Clock = SystemElapsed) {
    private val main = Handler(Looper.getMainLooper())
    private val am = ctx.getSystemService(AudioManager::class.java)
    private val cam = ctx.getSystemService(CameraManager::class.java)
    private var started = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val bm = c.getSystemService(BatteryManager::class.java)
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    bloom(BloomKind.CHARGING, if (pct in 0..100) "$pct%" else "Charging")
                }
                Intent.ACTION_POWER_DISCONNECTED -> bloom(BloomKind.UNPLUGGED, "Unplugged")
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> refreshLock()
                AudioManager.RINGER_MODE_CHANGED_ACTION -> when (am.ringerMode) {
                    AudioManager.RINGER_MODE_SILENT -> bloom(BloomKind.RINGER_SILENT, "Silent")
                    AudioManager.RINGER_MODE_VIBRATE -> bloom(BloomKind.RINGER_VIBRATE, "Vibrate")
                    else -> bloom(BloomKind.RINGER_NORMAL, "Ring")
                }
            }
        }
    }

    private val devices = object : AudioDeviceCallback() {
        private var primed = false
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            if (!primed) { primed = true; return } // the first call lists devices already connected
            added.firstOrNull { it.isSink && it.type in WIRELESS }?.let {
                bloom(BloomKind.AUDIO_DEVICE, NotificationMapper.clean(it.productName?.toString(), 12).ifEmpty { "Headphones" }) // short: the pill holds ~10 characters
            }
        }
    }

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (enabled) ActivityBus.upsert(LiveActivity("torch", Kind.TORCH, "", "Torch", trailing = "On", actions = listOf(Action.STOP), startedAtElapsedMs = clock.elapsedMs()))
            else ActivityBus.remove("torch")
        }
        override fun onTorchModeUnavailable(cameraId: String) { ActivityBus.remove("torch") } // a camera app took it (critic L3)
    }

    fun start() {
        if (started) return; started = true
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        }
        refreshLock()
        if (android.os.Build.VERSION.SDK_INT >= 33) guarded("events.lockListener") {
            ctx.getSystemService(android.app.KeyguardManager::class.java)
                .addKeyguardLockedStateListener(ctx.mainExecutor, lockListener) // keyguard without screen-off (S7)
        }
        guarded("events.start") {
            ctx.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
            am.registerAudioDeviceCallback(devices, main)
            cam.registerTorchCallback(torch, main)
        }
    }

    fun stop() {
        if (!started) return; started = false
        guarded("events.stop") { ctx.unregisterReceiver(receiver); am.unregisterAudioDeviceCallback(devices); cam.unregisterTorchCallback(torch) }
        if (android.os.Build.VERSION.SDK_INT >= 33) guarded("events.lockListener.stop") {
            ctx.getSystemService(android.app.KeyguardManager::class.java).removeKeyguardLockedStateListener(lockListener)
        }
    }

    private val lockListener = android.app.KeyguardManager.KeyguardLockedStateListener { ActivityBus.setLocked(it) }

    private fun refreshLock() {
        ActivityBus.setLocked(guarded("events.lock") { ctx.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked } ?: true)
    }

    private fun bloom(k: BloomKind, label: String) {
        val b = Bloom(k, label, clock.elapsedMs())
        ActivityBus.bloom(b)
        main.postDelayed({ ActivityBus.clearBloom(b) }, 2000)
    }

    companion object {
        private val WIRELESS = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        )
    }
}
