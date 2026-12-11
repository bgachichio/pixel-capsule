package org.gachichio.capsule.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.gachichio.capsule.model.Bloom
import org.gachichio.capsule.model.LiveActivity

/** Single source of truth for what is happening now. Producers upsert and remove; the overlay observes. */
object ActivityBus {
    private val _activities = MutableStateFlow<Map<String, LiveActivity>>(emptyMap())
    val activities: StateFlow<Map<String, LiveActivity>> = _activities

    private val _bloom = MutableStateFlow<Bloom?>(null)
    val bloom: StateFlow<Bloom?> = _bloom

    /** Package of the app in front, from window-state events. In memory only. */
    private val _foreground = MutableStateFlow("")
    val foreground: StateFlow<String> = _foreground

    fun upsert(a: LiveActivity) = _activities.update { m ->
        val prev = m[a.key]
        m + (a.key to if (prev != null) a.copy(startedAtElapsedMs = prev.startedAtElapsedMs) else a)
    }
    fun remove(key: String) = _activities.update { it - key }
    fun removeWhere(pred: (LiveActivity) -> Boolean) = _activities.update { m -> m.filterValues { !pred(it) } }
    fun bloom(b: Bloom) { _bloom.value = b }
    fun clearBloom(b: Bloom) { _bloom.compareAndSet(b, null) }
    fun setForeground(pkg: String) { _foreground.value = pkg }

    /** True while the keyguard is up. The capsule then shows no notification text (red team U1). */
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked
    fun setLocked(v: Boolean) { _locked.value = v }
    fun clearAll() { _activities.value = emptyMap(); _bloom.value = null }
}
