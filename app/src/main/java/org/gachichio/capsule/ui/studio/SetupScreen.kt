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
import android.app.StatusBarManager
import android.graphics.drawable.Icon
import android.os.Build
import org.gachichio.capsule.R
import org.gachichio.capsule.service.CapsuleTile
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import org.gachichio.capsule.overlay.CapsuleAccessibilityService
import org.gachichio.capsule.service.ActivityListener

data class Status(val a11yEnabled: Boolean, val listener: Boolean, val notif: Boolean, val mic: Boolean, val location: Boolean) {
    val ready get() = a11yEnabled && listener
}

fun readStatus(ctx: Context): Status {
    val me = ComponentName(ctx, CapsuleAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { it.equals(me, ignoreCase = true) }
    val listener = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    return Status(enabled, listener, Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS), has(Manifest.permission.RECORD_AUDIO), has(Manifest.permission.ACCESS_FINE_LOCATION))
}

@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf(readStatus(ctx)) }
    val running by CapsuleAccessibilityService.running.collectAsState()
    LifecycleResumeEffect(Unit) { st = readStatus(ctx); onPauseOrDispose {} }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { st = readStatus(ctx) }
    // Enabled in Settings but never bound: Android is refusing it (Advanced Protection, or restricted settings).
    var blocked by remember { mutableStateOf(false) }
    LaunchedEffect(st.a11yEnabled, running) { blocked = false; if (st.a11yEnabled && !running) { delay(5000); blocked = true } }
    var tile by remember { mutableStateOf<Boolean?>(null) } // null: Android can't say whether it is added

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        // Turn on first: Android shows "Allow restricted settings" only after it has blocked a switch (critic F9).
        Section("Two steps, once") {
            StepRow(1, "Turn on the capsule", "Accessibility, Pixel Capsule. It draws around the camera and cannot read your screen.",
                done = st.a11yEnabled && running, action = "Open") { openSettings(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            if (!st.a11yEnabled) StepRow(null, "If Android says \"Restricted setting\"",
                "App info, ⋮, Allow restricted settings, then try step 1 again.", done = null, action = "App info") {
                openSettings(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }
            StepRow(2, "Show live activities", "Notification access, for music, calls, timers, maps and rides. Nothing is saved or sent.",
                done = st.listener, action = "Open") {
                openSettings(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(ctx, ActivityListener::class.java).flattenToString()))
            }
        }
        if (blocked) Section("Android hasn't started the capsule") {
            Note("Check step 1. If Advanced Protection is on, Android 17 keeps the capsule off; live activities still show in Android's own chips.")
            TextButton(onClick = { openSettings(ctx, Intent(Settings.ACTION_SECURITY_SETTINGS)) }, modifier = Modifier.padding(start = 8.dp)) { Text("Security settings") }
        }
        // Proof it works: with nothing running the capsule is invisible, which looks broken (critic F8).
        if (st.ready && running) Section("Try it") {
            Note("A 15-second timer appears around the camera. Hold it to expand, swipe up to hide.")
            FilledTonalButton(onClick = { showTestCapsule(scope) }, modifier = Modifier.padding(16.dp)) { Text("Show a test capsule") }
        }
        Section("Optional") {
            if (Build.VERSION.SDK_INT >= 33) StepRow(null, "Notifications", "For the Stop button while a memo or trip runs.", st.notif, "Allow") {
                ask.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
            StepRow(null, "Microphone", "Voice memos and voice commands. Off until you use them.", st.mic, "Allow") {
                ask.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            }
            StepRow(null, "Location", "The trip speed pill. Used only while a trip runs.", st.location, "Allow") {
                ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            if (Build.VERSION.SDK_INT >= 33) StepRow(null, "Quick Settings tile", "Opens the launcher: pinned apps, voice, memo, stopwatch.", tile, "Add") {
                // One tap: Android shows its own Add tile sheet (critic F7: this button did nothing).
                ctx.getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(ctx, CapsuleTile::class.java), ctx.getString(R.string.tile_label),
                    Icon.createWithResource(ctx, R.drawable.ic_stat_capsule), ctx.mainExecutor,
                ) { r -> tile = r == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED || r == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED }
            } else StepRow(null, "Quick Settings tile", "Swipe down twice, tap the pencil, drag Capsule in.", null, null) {}
        }
        Note("Pixel Capsule has no internet permission. What it shows stays on this phone.")
    }
}
