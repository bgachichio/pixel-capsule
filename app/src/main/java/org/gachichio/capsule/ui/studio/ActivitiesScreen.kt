package org.gachichio.capsule.ui.studio

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.gachichio.capsule.engine.ActivityBus
import org.gachichio.capsule.engine.Engine
import org.gachichio.capsule.engine.NotificationMapper
import org.gachichio.capsule.service.TripService

@Composable
fun ActivitiesScreen() {
    val ctx = LocalContext.current
    val s by Engine.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val pm = ctx.packageManager
    val apps = remember {
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }
    val known = NotificationMapper.RIDE_PACKAGES + NotificationMapper.MAPS_PACKAGES + NotificationMapper.CLOCK_PACKAGES +
        NotificationMapper.DIALER_PACKAGES + setOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.audiomack")
    var showAll by remember { mutableStateOf(false) }
    val tripOn = ActivityBus.activities.collectAsState().value.containsKey("trip")

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("What the capsule shows") {
            SwitchRow("Microphone in use", "When another app uses the mic, beside Android's own privacy dot", s.showMicInUse) { v -> scope.launch { Engine.repo.setBool("mic", v) } }
            SwitchRow("Other ongoing activities", "Anything else that posts an ongoing notification", s.showOtherOngoing) { v -> scope.launch { Engine.repo.setBool("other", v) } }
            // One switch bound to the running trip, not a Start and a Stop side by side.
            SwitchRow("Trip speed", "GPS speed and distance in the capsule", tripOn) { v -> if (v) TripService.start(ctx) else TripService.stop(ctx) }
        }
        MemosSection()
        Section("AI assistants") {
            Note("When one of these is listening or speaking, the capsule says so. It is named only when it is the app in front or posts a live notification; otherwise the capsule says Microphone in use.")
            apps.filter { it.first in NotificationMapper.DEFAULT_ASSISTANTS || it.first in s.assistantPackages }.forEach { (pkg, label) ->
                SwitchRow(label, null, pkg in s.assistantPackages) { v -> scope.launch { Engine.repo.setAssistant(pkg, v) } }
            }
        }
        Section("Apps") {
            Note("Turn an app off to keep it out of the capsule. Pin up to six for the launcher: ${s.pinnedApps.size} of 6 pinned.")
            apps.filter { showAll || it.first in known || it.first in s.disabledPackages || it.first in s.pinnedApps }.forEach { (pkg, label) ->
                ListItem(headlineContent = { Text(label) },
                    trailingContent = { Row {
                        val pinned = pkg in s.pinnedApps
                        FilterChip(selected = pinned, enabled = pinned || s.pinnedApps.size < 6, onClick = {
                            scope.launch { Engine.repo.setPinned(if (pinned) s.pinnedApps - pkg else s.pinnedApps + pkg) } }, label = { Text("Pin") })
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = pkg !in s.disabledPackages, onCheckedChange = { v -> scope.launch { Engine.repo.togglePackage(pkg, v) } })
                    } })
            }
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.padding(start = 8.dp)) { Text(if (showAll) "Show fewer" else "Show all apps") }
        }
    }
}


/** Saved memos: play, share or delete (fresh red team C5). Rows show when and how long, not file names. */
@Composable
fun MemosSection() {
    val ctx = LocalContext.current
    fun list() = org.gachichio.capsule.service.MemoService.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
    var files by remember { mutableStateOf(list()) }
    var deleting by remember { mutableStateOf<java.io.File?>(null) }
    fun uri(f: java.io.File) = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".memos", f)
    val when_ = remember { java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.UK) }
    Section("Voice memos") {
        if (files.isEmpty()) Note("No memos yet. Start one from the Capsule tile or say \"record a memo\".")
        files.take(30).forEach { f ->
            val len = remember(f) { memoLength(f) }
            ListItem(headlineContent = { Text(when_.format(java.util.Date(f.lastModified()))) },
                supportingContent = { Text(len ?: "${f.length() / 1024} KB") },
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                trailingContent = { Row {
                    TextButton(onClick = { openSettings(ctx, Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), "audio/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }) { Text("Play") }
                    TextButton(onClick = { openSettings(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/mp4")
                        .putExtra(Intent.EXTRA_STREAM, uri(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share memo")) }) { Text("Share") }
                    TextButton(onClick = { deleting = f }) { Text("Delete") }
                } })
        }
    }
    deleting?.let { f ->
        AlertDialog(onDismissRequest = { deleting = null },
            title = { Text("Delete this memo?") }, text = { Text("It is only on this phone, so it can't be recovered.") },
            confirmButton = { TextButton(onClick = {
                if (!f.delete()) org.gachichio.capsule.engine.Diag.warn("memo", "delete failed")
                files = list(); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } })
    }
}

/** "1:24", or null if Android can't read the file (then the row shows its size). */
private fun memoLength(f: java.io.File): String? = org.gachichio.capsule.engine.guarded("memo.length") {
    val r = android.media.MediaMetadataRetriever()
    try { r.setDataSource(f.absolutePath); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { org.gachichio.capsule.engine.formatMmSs(it) } }
    finally { r.release() }
}
