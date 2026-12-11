package org.gachichio.capsule.ui.studio

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import org.gachichio.capsule.overlay.CapsuleAccessibilityService
import org.gachichio.capsule.service.ActivityListener

data class Status(val a11yEnabled: Boolean, val listener: Boolean, val notif: Boolean, val mic: Boolean, val location: Boolean)

fun readStatus(ctx: Context): Status {
    val me = ComponentName(ctx, CapsuleAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { it.equals(me, ignoreCase = true) }
    val listener = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    return Status(enabled, listener, has(Manifest.permission.POST_NOTIFICATIONS), has(Manifest.permission.RECORD_AUDIO), has(Manifest.permission.ACCESS_FINE_LOCATION))
}

@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    var st by remember { mutableStateOf(readStatus(ctx)) }
    val running by CapsuleAccessibilityService.running.collectAsState()
    LifecycleResumeEffect(Unit) { st = readStatus(ctx); onPauseOrDispose {} }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { st = readStatus(ctx) }
    // Enabled in Settings but never bound: Android is refusing it (Android 17 Advanced Protection, or restricted settings).
    var blocked by remember { mutableStateOf(false) }
    LaunchedEffect(st.a11yEnabled, running) { blocked = false; if (st.a11yEnabled && !running) { delay(5000); blocked = true } }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("Three steps, once") {
            StepRow(1, "Allow restricted settings",
                "Android blocks the next two switches for apps installed outside Play. App info, ⋮ menu, Allow restricted settings. On Android 15 and later Android may ask you to confirm.",
                done = if (st.a11yEnabled || st.listener) true else null, action = "App info") {
                openSettings(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }
            StepRow(2, "Turn on the capsule",
                "Accessibility, Pixel Capsule. It lets the app draw around the camera. It cannot read your screen.",
                done = st.a11yEnabled && running, action = "Open") { openSettings(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            StepRow(3, "Show live activities",
                "Notification access, so music, calls, timers, maps and rides appear. Nothing is saved or sent.",
                done = st.listener, action = "Open") {
                openSettings(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(ctx, ActivityListener::class.java).flattenToString()))
            }
        }
        if (blocked) Section("Android is blocking the capsule") {
            Note("The capsule is switched on but Android has not started it. Two causes: restricted settings (step 1), or Advanced Protection, which on Android 17 blocks accessibility for apps that are not accessibility tools. Pixel Capsule does not claim to be one. With Advanced Protection on, live activities still work in this app and in Android's own status-bar chips, but the capsule cannot be drawn around the camera.")
            TextButton(onClick = { openSettings(ctx, Intent(Settings.ACTION_SECURITY_SETTINGS)) }, modifier = Modifier.padding(start = 8.dp)) { Text("Security settings") }
        }
        Section("Optional") {
            StepRow(4, "Notifications", "For the Stop button while a memo or trip runs.", st.notif, "Allow") {
                ask.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
            StepRow(5, "Microphone", "Voice memos and voice commands. Off until you use them.", st.mic, "Allow") {
                ask.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            }
            StepRow(6, "Location", "The trip speed pill. Used only while a trip runs.", st.location, "Allow") {
                ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            StepRow(7, "Quick Settings tile", "Swipe down twice, pencil, drag Capsule in. It opens the launcher.", null, "How") {}
        }
        Note("Pixel Capsule has no internet permission. What it shows stays on this phone.")
    }
}
