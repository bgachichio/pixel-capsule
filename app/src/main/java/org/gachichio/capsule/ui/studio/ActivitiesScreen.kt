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

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("What the capsule shows") {
            SwitchRow("Microphone in use", "When another app uses the mic, as Android's green dot does", s.showMicInUse) { v -> scope.launch { Engine.repo.setBool("mic", v) } }
            SwitchRow("Other ongoing activities", "Anything else that posts an ongoing notification", s.showOtherOngoing) { v -> scope.launch { Engine.repo.setBool("other", v) } }
            ListItem(headlineContent = { Text("Trip speed") }, supportingContent = { Text("GPS speed and distance in the capsule") },
                trailingContent = { Row { TextButton(onClick = { TripService.start(ctx) }) { Text("Start") }; TextButton(onClick = { TripService.stop(ctx) }) { Text("Stop") } } })
        }
        MemosSection()
        Section("AI assistants") {
            Note("When one of these is listening or speaking, the capsule says so. It is named only when it is the app in front or posts a live notification; otherwise the capsule says Microphone in use.")
            apps.filter { it.first in NotificationMapper.DEFAULT_ASSISTANTS || it.first in s.assistantPackages }.forEach { (pkg, label) ->
                SwitchRow(label, null, pkg in s.assistantPackages) { v -> scope.launch { Engine.repo.setAssistant(pkg, v) } }
            }
        }
        Section("Apps") {
            Note("Turn an app off to keep it out of the capsule. Pin up to six for the launcher.")
            apps.filter { showAll || it.first in known || it.first in s.disabledPackages || it.first in s.pinnedApps }.forEach { (pkg, label) ->
                ListItem(headlineContent = { Text(label) },
                    trailingContent = { Row {
                        FilterChip(selected = pkg in s.pinnedApps, onClick = {
                            val next = if (pkg in s.pinnedApps) s.pinnedApps - pkg else (s.pinnedApps + pkg).take(6)
                            scope.launch { Engine.repo.setPinned(next) } }, label = { Text("Pin") })
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = pkg !in s.disabledPackages, onCheckedChange = { v -> scope.launch { Engine.repo.togglePackage(pkg, v) } })
                    } })
            }
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.padding(start = 8.dp)) { Text(if (showAll) "Show fewer" else "Show all apps") }
        }
    }
}


/** Saved memos: play, share or delete (fresh red team C5: they were saved but unreachable). */
@Composable
fun MemosSection() {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf(org.gachichio.capsule.service.MemoService.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()) }
    fun refresh() { files = org.gachichio.capsule.service.MemoService.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }.orEmpty() }
    fun uri(f: java.io.File) = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".memos", f)
    Section("Voice memos") {
        if (files.isEmpty()) Note("No memos yet. Start one from the Capsule tile or say \"record a memo\".")
        files.take(30).forEach { f ->
            ListItem(headlineContent = { Text(f.nameWithoutExtension.removePrefix("memo-")) },
                supportingContent = { Text("${f.length() / 1024} KB") },
                trailingContent = { Row {
                    TextButton(onClick = { openSettings(ctx, Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), "audio/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }) { Text("Play") }
                    TextButton(onClick = { openSettings(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/mp4")
                        .putExtra(Intent.EXTRA_STREAM, uri(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share memo")) }) { Text("Share") }
                    TextButton(onClick = { f.delete(); refresh() }) { Text("Delete") }
                } })
        }
    }
}
