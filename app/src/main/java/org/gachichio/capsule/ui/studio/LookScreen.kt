package org.gachichio.capsule.ui.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.gachichio.capsule.engine.ActivityBus
import org.gachichio.capsule.engine.Engine
import kotlin.math.roundToInt

/** No theme or text-size settings: the app follows Android's, and the capsule is always black (critic D1, D2). */
@Composable
fun LookScreen() {
    val s by Engine.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var x by remember(s.offsetX) { mutableFloatStateOf(s.offsetX) }
    var y by remember(s.offsetY) { mutableFloatStateOf(s.offsetY) }
    var k by remember(s.scale) { mutableFloatStateOf(s.scale) }
    // While a slider moves, the capsule moves with it (in memory); the value is saved when you let go.
    fun preview() {
        Engine.settings.value = Engine.settings.value.copy(offsetX = x, offsetY = y, scale = k)
        if (!ActivityBus.activities.value.containsKey("test")) showTestCapsule(scope)
    }
    fun save() = scope.launch { Engine.repo.setTuning(x, y, k) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("Gestures") {
            Gesture("Tap", "Open the app")
            Gesture("Hold", "Expand, with controls")
            Gesture("Swipe sideways", "Next activity, when two run")
            Gesture("Swipe up", "Hide for 10 minutes. Tap Hidden to undo")
            Gesture("Swipe down", "Open notifications")
        }
        Section("Feel") {
            SwitchRow("Haptics", "A tick on hold and swipe", s.haptics) { v -> scope.launch { Engine.repo.setBool("haptics", v) } }
            SwitchRow("Blooms", "Charging, ringer and earbuds flash in the capsule", s.blooms) { v -> scope.launch { Engine.repo.setBool("blooms", v) } }
            SwitchRow("Hide in landscape", "For video and games. Calls always show", s.hideInLandscape) { v -> scope.launch { Engine.repo.setBool("hide_land", v) } }
        }
        Section("Fit to your camera") {
            Note("The capsule reads your phone's camera and status bar. Nudge it only if it looks off.")
            Fit("Left–right", "%+d".format(x.roundToInt())) {
                Slider(x, { x = it.roundToInt().toFloat(); preview() }, valueRange = -24f..24f, onValueChangeFinished = { save() })
            }
            Fit("Up–down", "%+d".format(y.roundToInt())) {
                Slider(y, { y = it.roundToInt().toFloat(); preview() }, valueRange = -12f..12f, onValueChangeFinished = { save() })
            }
            Fit("Size", "${(k * 100).roundToInt()}%") {
                Slider(k, { k = (it * 100).roundToInt() / 100f; preview() }, valueRange = 0.8f..1.3f, onValueChangeFinished = { save() })
            }
            TextButton(onClick = { x = 0f; y = 0f; k = 1f; preview(); save() }, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)) { Text("Reset") }
        }
    }
}

@Composable private fun Gesture(what: String, does: String) = ListItem(
    headlineContent = { Text(what) }, trailingContent = { Text(does, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent))

@Composable private fun Fit(label: String, value: String, slider: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row { Text(label, Modifier.weight(1f)); Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        slider()
    }
}
