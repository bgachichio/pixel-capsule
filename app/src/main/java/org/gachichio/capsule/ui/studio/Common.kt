package org.gachichio.capsule.ui.studio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.gachichio.capsule.engine.Diag

/** Opens a link the user tapped. Only https, lightning: and bitcoin: are ever passed in, all from constants. */
fun openUrl(ctx: Context, url: String) {
    val ok = url.startsWith("https://") || url.startsWith("lightning:") || url.startsWith("bitcoin:")
    if (!ok) { Diag.warn("openUrl", "refused a non-allowlisted scheme"); return }
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: ActivityNotFoundException) { Diag.warn("openUrl", "no app for this link", e) }
}

fun openSettings(ctx: Context, i: Intent) {
    try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: ActivityNotFoundException) { Diag.warn("settings", "screen not found: ${i.action}", e) }
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) { Column(Modifier.padding(vertical = 4.dp), content = content) }
    }
}

@Composable
fun SwitchRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

/** One setup step. [done] null means Android cannot tell us (restricted settings). */
@Composable
fun StepRow(n: Int, title: String, why: String, done: Boolean?, action: String, onAction: () -> Unit) {
    ListItem(
        leadingContent = { Text(if (done == true) "✓" else "$n", style = MaterialTheme.typography.titleMedium,
            color = if (done == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
        headlineContent = { Text(title) },
        supportingContent = { Text(why) },
        trailingContent = { if (done != true) FilledTonalButton(onClick = onAction) { Text(action) } else Text("On", color = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

@Composable
fun Note(text: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
