package org.gachichio.capsule.ui.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.gachichio.capsule.engine.Engine

class StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Studio() }
    }
}

enum class Tab(val title: String) { SETUP("Set up"), ACTIVITIES("Activities"), LOOK("Look and feel"), ABOUT("About") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Studio() {
    val ctx = LocalContext.current
    val settings by Engine.settings.collectAsState()
    val dark = when (settings.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    // Material You from the wallpaper (Pixel-native); the user's text size is applied on top of the system's.
    val scheme = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    val base = LocalDensity.current
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * settings.fontScale)) {
            var tab by rememberSaveable { mutableStateOf(Tab.SETUP) }
            var support by remember { mutableStateOf(false) }
            val drawer = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            ModalNavigationDrawer(drawerState = drawer, drawerContent = {
                ModalDrawerSheet {
                    Text("Pixel Capsule", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(24.dp))
                    Tab.entries.forEach { t ->
                        NavigationDrawerItem(label = { Text(t.title) }, selected = t == tab,
                            onClick = { tab = t; scope.launch { drawer.close() } }, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    NavigationDrawerItem(label = { Text("☕ Support") }, selected = false,
                        onClick = { support = true; scope.launch { drawer.close() } }, modifier = Modifier.padding(horizontal = 12.dp))
                    NavigationDrawerItem(label = { Text("Source code") }, selected = false,
                        onClick = { openUrl(ctx, org.gachichio.capsule.data.Support.SOURCE_URL) }, modifier = Modifier.padding(horizontal = 12.dp))
                }
            }) {
                Scaffold(
                    topBar = {
                        TopAppBar(title = { Text(tab.title) }, navigationIcon = {
                            TextButton(onClick = { scope.launch { drawer.open() } },
                                modifier = Modifier.semantics { contentDescription = "Menu" }) { Text("☰", style = MaterialTheme.typography.titleLarge) }
                        })
                    },
                    bottomBar = {
                        NavigationBar {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(selected = t == tab, onClick = { tab = t }, icon = { Text(t.title.first().toString()) }, label = { Text(t.title) })
                            }
                        }
                    },
                ) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize()) {
                        when (tab) {
                            Tab.SETUP -> SetupScreen()
                            Tab.ACTIVITIES -> ActivitiesScreen()
                            Tab.LOOK -> LookScreen()
                            Tab.ABOUT -> AboutScreen(onSupport = { support = true })
                        }
                    }
                }
            }
            if (support) SupportSheet(onDismiss = { support = false })
        }
    }
}
