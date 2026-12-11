package org.gachichio.capsule.ui.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext

class StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Studio() }
    }
}

enum class Tab(val label: String, val title: String, val icon: ImageVector) {
    SETUP("Set up", "Set up", Icons.Outlined.CheckCircle),
    ACTIVITIES("Activities", "Activities", Icons.AutoMirrored.Outlined.List),
    LOOK("Look", "Look and feel", Icons.Outlined.Edit),
    ABOUT("About", "About", Icons.Outlined.Info),
}

/** One navigation bar, no drawer (critic D3). Material You from the wallpaper; light or dark follows Android. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Studio() {
    val ctx = LocalContext.current
    val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    MaterialTheme(colorScheme = scheme) {
        // Once set up, the app opens on what you use it for, not on the checklist.
        var tab by rememberSaveable { mutableStateOf(if (readStatus(ctx).ready) Tab.ACTIVITIES else Tab.SETUP) }
        var support by remember { mutableStateOf(false) }
        Scaffold(
            topBar = { TopAppBar(title = { Text(tab.title) }) },
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(selected = t == tab, onClick = { tab = t }, icon = { Icon(t.icon, contentDescription = null) }, label = { Text(t.label) })
                    }
                }
            },
        ) { pad ->
            // Material fade-through between tabs: out 90 ms, in 210 ms from 92%.
            AnimatedContent(tab, Modifier.padding(pad).fillMaxSize(), label = "tab", transitionSpec = {
                (fadeIn(tween(210, delayMillis = 90)) + scaleIn(tween(210, delayMillis = 90), initialScale = .92f)) togetherWith fadeOut(tween(90))
            }) { t ->
                when (t) {
                    Tab.SETUP -> SetupScreen()
                    Tab.ACTIVITIES -> ActivitiesScreen()
                    Tab.LOOK -> LookScreen()
                    Tab.ABOUT -> AboutScreen(onSupport = { support = true })
                }
            }
        }
        if (support) SupportSheet(onDismiss = { support = false })
    }
}
