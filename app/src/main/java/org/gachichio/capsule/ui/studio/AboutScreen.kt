package org.gachichio.capsule.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
            Note("A live-activity capsule around the Pixel's camera, in the spirit of iPhone's Dynamic Island and ColorOS's Fluid Cloud. Free and open source. No ads, no account, no internet access.")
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
    val text = buildAnnotatedString {
        append("Made with ❤️ by ")
        pushStringAnnotation("url", Support.SIGN_OFF_URL)
        withStyle(SpanStyle(color = link, fontWeight = FontWeight.Medium)) { append(Support.SIGN_OFF_NAME) }
        pop()
    }
    @Suppress("DEPRECATION")
    ClickableText(text, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)) { off ->
        text.getStringAnnotations("url", off, off).firstOrNull()?.let { openUrl(ctx, it.item) }
    }
}
