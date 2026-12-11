package org.gachichio.capsule.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.gachichio.capsule.data.Support

/** builder §6.1 Support sheet: three options in order, no amounts, taps only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    fun copy(label: String, v: String) = ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, v))
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Support Pixel Capsule", style = MaterialTheme.typography.titleLarge)
            Text("Pixel Capsule is free and has no ads. If it saved you time, you can help keep it that way. Payments leave Pixel Capsule only when you tap.", // builder §6.1 wording, kept
                style = MaterialTheme.typography.bodyMedium)
            Option("Card or M-Pesa", "Opens Paystack in your browser") {
                Button(onClick = { openUrl(ctx, Support.PAYSTACK_URL) }) { Text("Open Paystack") }
            }
            Option("Bitcoin, Lightning", "Instant, near-zero fees") {
                Text(Support.LIGHTNING, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copy("Lightning address", Support.LIGHTNING) }) { Text("Copy") }
                    OutlinedButton(onClick = { openUrl(ctx, "lightning:${Support.LIGHTNING}") }) { Text("Open wallet") }
                }
            }
            Option("Bitcoin, on-chain (Taproot)", "Any Bitcoin wallet") {
                Text(Support.BTC_TAPROOT, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copy("Bitcoin address", Support.BTC_TAPROOT) }) { Text("Copy") }
                    OutlinedButton(onClick = { openUrl(ctx, "bitcoin:${Support.BTC_TAPROOT}") }) { Text("Open wallet") }
                }
            }
        }
    }
}

@Composable
private fun Option(title: String, sub: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
