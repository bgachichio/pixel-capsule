package org.gachichio.capsule.ui.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.gachichio.capsule.engine.ActivityBus
import org.gachichio.capsule.engine.Engine
import org.gachichio.capsule.engine.SystemElapsed
import org.gachichio.capsule.model.Action
import org.gachichio.capsule.model.Kind
import org.gachichio.capsule.model.LiveActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookScreen() {
    val s by Engine.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var x by remember(s.offsetX) { mutableFloatStateOf(s.offsetX) }
    var y by remember(s.offsetY) { mutableFloatStateOf(s.offsetY) }
    var k by remember(s.scale) { mutableFloatStateOf(s.scale) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Section("Lighting") {
            SingleChoiceSegmentedButtonRow(Modifier.padding(16.dp).fillMaxWidth()) {
                listOf("system" to "Auto", "light" to "Light", "dark" to "Dark").forEachIndexed { i, (v, l) ->
                    SegmentedButton(selected = s.theme == v, onClick = { scope.launch { Engine.repo.setTheme(v) } },
                        shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(l) }
                }
            }
        }
        Section("Text size") {
            SingleChoiceSegmentedButtonRow(Modifier.padding(16.dp).fillMaxWidth()) {
                listOf(0.9375f to "S", 1f to "M", 1.125f to "L", 1.25f to "XL").forEachIndexed { i, (v, l) ->
                    SegmentedButton(selected = s.fontScale == v, onClick = { scope.launch { Engine.repo.setFont(v) } },
                        shape = SegmentedButtonDefaults.itemShape(i, 4)) { Text(l) }
                }
            }
            Note("Applies on top of Android's own font size, in this app and in the capsule.")
        }
        Section("Feel") {
            SwitchRow("Haptics", "A tick on hold and swipe", s.haptics) { v -> scope.launch { Engine.repo.setBool("haptics", v) } }
            SwitchRow("Blooms", "Charging, ringer and earbuds flash in the capsule for 2 seconds", s.blooms) { v -> scope.launch { Engine.repo.setBool("blooms", v) } }
            SwitchRow("Hide in landscape", "Out of the way for video and games", s.hideInLandscape) { v -> scope.launch { Engine.repo.setBool("hide_land", v) } }
        }
        Section("Fit to your camera") {
            Note("The capsule reads your phone's camera cutout and status bar. Nudge it here only if it looks off.")
            Text("Left and right: ${"%+.0f".format(x)} dp", Modifier.padding(horizontal = 16.dp))
            Slider(x, { x = it }, valueRange = -24f..24f, steps = 47, onValueChangeFinished = { scope.launch { Engine.repo.setTuning(x, y, k) } }, modifier = Modifier.padding(horizontal = 16.dp))
            Text("Up and down: ${"%+.0f".format(y)} dp", Modifier.padding(horizontal = 16.dp))
            Slider(y, { y = it }, valueRange = -12f..12f, steps = 23, onValueChangeFinished = { scope.launch { Engine.repo.setTuning(x, y, k) } }, modifier = Modifier.padding(horizontal = 16.dp))
            Text("Size: ${(k * 100).toInt()}%", Modifier.padding(horizontal = 16.dp))
            Slider(k, { k = it }, valueRange = 0.8f..1.3f, onValueChangeFinished = { scope.launch { Engine.repo.setTuning(x, y, k) } }, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    val now = SystemElapsed.elapsedMs()
                    ActivityBus.upsert(LiveActivity("test", Kind.TIMER, "", "Test capsule", countdownToElapsedMs = now + 15_000,
                        actions = listOf(Action.STOP), startedAtElapsedMs = now))
                    scope.launch { kotlinx.coroutines.delay(15_000); ActivityBus.remove("test") }
                }) { Text("Show a test capsule") }
                TextButton(onClick = { x = 0f; y = 0f; k = 1f; scope.launch { Engine.repo.setTuning(0f, 0f, 1f) } }) { Text("Reset") }
            }
        }
    }
}
