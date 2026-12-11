package org.gachichio.capsule.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.gachichio.capsule.engine.NotificationMapper

private val Context.store by preferencesDataStore("settings")

/** Every user setting. Nothing here is personal content; notification text is never written anywhere. */
data class CapsuleSettings(
    val theme: String = "system",        // system | light | dark
    val fontScale: Float = 1f,           // 0.9375, 1, 1.125, 1.25 on top of the system font size
    val haptics: Boolean = true,
    val blooms: Boolean = true,
    val hideInLandscape: Boolean = true,
    val showMicInUse: Boolean = true,
    val showOtherOngoing: Boolean = false,
    val offsetX: Float = 0f, val offsetY: Float = 0f, val scale: Float = 1f,
    val disabledPackages: Set<String> = emptySet(),
    val assistantPackages: Set<String> = NotificationMapper.DEFAULT_ASSISTANTS,
    val hideWhileOpen: Set<String> = setOf("com.google.android.youtube", "com.netflix.mediaclient"),
    val pinnedApps: List<String> = emptyList(),
)

class SettingsRepo(private val ctx: Context) {
    private object K {
        val theme = stringPreferencesKey("theme"); val font = floatPreferencesKey("font")
        val haptics = booleanPreferencesKey("haptics"); val blooms = booleanPreferencesKey("blooms")
        val land = booleanPreferencesKey("hide_land"); val mic = booleanPreferencesKey("mic")
        val other = booleanPreferencesKey("other"); val ox = floatPreferencesKey("ox"); val oy = floatPreferencesKey("oy")
        val scale = floatPreferencesKey("scale"); val disabled = stringSetPreferencesKey("disabled")
        val assistants = stringSetPreferencesKey("assistants"); val hide = stringSetPreferencesKey("hide_open")
        val pinned = stringPreferencesKey("pinned")
    }

    val flow: Flow<CapsuleSettings> = ctx.store.data.map { p ->
        val d = CapsuleSettings()
        CapsuleSettings(
            theme = p[K.theme]?.takeIf { it in setOf("system", "light", "dark") } ?: d.theme,
            fontScale = p[K.font]?.takeIf { it in setOf(0.9375f, 1f, 1.125f, 1.25f) } ?: d.fontScale,
            haptics = p[K.haptics] ?: d.haptics, blooms = p[K.blooms] ?: d.blooms,
            hideInLandscape = p[K.land] ?: d.hideInLandscape, showMicInUse = p[K.mic] ?: d.showMicInUse,
            showOtherOngoing = p[K.other] ?: d.showOtherOngoing,
            offsetX = (p[K.ox] ?: 0f).coerceIn(-24f, 24f), offsetY = (p[K.oy] ?: 0f).coerceIn(-12f, 12f),
            scale = (p[K.scale] ?: 1f).coerceIn(0.8f, 1.3f),
            disabledPackages = p[K.disabled] ?: d.disabledPackages,
            assistantPackages = p[K.assistants] ?: d.assistantPackages,
            hideWhileOpen = p[K.hide] ?: d.hideWhileOpen,
            pinnedApps = p[K.pinned]?.split(',')?.filter { it.isNotBlank() }?.take(6) ?: d.pinnedApps,
        )
    }

    suspend fun update(f: (MutablePreferences) -> Unit) { ctx.store.edit { f(it) } }
    suspend fun setTheme(v: String) = update { it[K.theme] = v }
    suspend fun setFont(v: Float) = update { it[K.font] = v }
    suspend fun setBool(name: String, v: Boolean) = update {
        when (name) { "haptics" -> it[K.haptics] = v; "blooms" -> it[K.blooms] = v; "hide_land" -> it[K.land] = v
            "mic" -> it[K.mic] = v; "other" -> it[K.other] = v }
    }
    suspend fun setTuning(x: Float, y: Float, s: Float) = update { it[K.ox] = x; it[K.oy] = y; it[K.scale] = s }
    suspend fun togglePackage(pkg: String, enabled: Boolean) = update {
        val cur = it[K.disabled] ?: emptySet(); it[K.disabled] = if (enabled) cur - pkg else cur + pkg
    }
    suspend fun setAssistant(pkg: String, on: Boolean) = update {
        val cur = it[K.assistants] ?: NotificationMapper.DEFAULT_ASSISTANTS; it[K.assistants] = if (on) cur + pkg else cur - pkg
    }
    suspend fun setHideWhileOpen(pkg: String, on: Boolean) = update {
        val cur = it[K.hide] ?: CapsuleSettings().hideWhileOpen; it[K.hide] = if (on) cur + pkg else cur - pkg
    }
    suspend fun setPinned(pkgs: List<String>) = update { it[K.pinned] = pkgs.take(6).joinToString(",") }
}
