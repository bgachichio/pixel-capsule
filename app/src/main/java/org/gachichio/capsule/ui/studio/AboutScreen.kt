package org.gachichio.capsule.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.gachichio.capsule.BuildConfig
import org.gachichio.capsule.data.Support
import org.gachichio.capsule.engine.Diag

@Composable
fun AboutScreen(onSupport: () -> Unit) {
    val ctx = LocalContext.current
    val problems by Diag.problems.collectAsState()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Section("Pixel Capsule ${BuildConfig.VERSION_NAME}") {
            Note("A live-activity capsule around the Pixel's camera, in the spirit of iPhone's Dynamic Island and ColorOS's Fluid Cloud. Free and open source, no ads, no account.")
            ListItem(headlineContent = { Text("Diagnostics") }, supportingContent = { Text(if (problems == 0) "No problems logged" else "$problems problems logged on this phone") },
                trailingContent = { TextButton(onClick = {
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Pixel Capsule log", Diag.snapshotRedacted().joinToString("\n")))
                }) { Text("Copy") } })
            ListItem(headlineContent = { Text("Source code") }, supportingContent = { Text("github.com/bgachichio/pixel-capsule") },
                trailingContent = { TextButton(onClick = { openUrl(ctx, Support.SOURCE_URL) }) { Text("Open") } })
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(onClick = onSupport) { Text("☕ Support") }
            Spacer(Modifier.height(16.dp))
            SignOff()
        }
    }
}

/** builder §6.1: exact text, only the name is a link. */
@Composable
fun SignOff() {
    val ctx = LocalContext.current
    val link = MaterialTheme.colorScheme.primary
    // A real link node, so TalkBack announces it as one; opened through openUrl's allowlist.
    val text = buildAnnotatedString {
        append("Made with ❤️ by ")
        withLink(LinkAnnotation.Clickable("x", TextLinkStyles(SpanStyle(color = link, fontWeight = FontWeight.Medium))) { openUrl(ctx, Support.SIGN_OFF_URL) }) {
            append(Support.SIGN_OFF_NAME)
        }
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight())
}
