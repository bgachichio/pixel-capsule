package org.gachichio.capsule.engine

import org.gachichio.capsule.model.LiveActivity

/** Orders activities for display: priority first, then the most recent. Up to [max] are kept (ColorOS stacks 4). */
object Ranker {
    const val MAX_STACK = 4

    fun rank(all: Collection<LiveActivity>, userPriority: Map<String, Int> = emptyMap(), max: Int = MAX_STACK): List<LiveActivity> =
        all.sortedWith(
            compareByDescending<LiveActivity> { userPriority[it.sourcePackage] ?: it.priority }
                .thenByDescending { it.startedAtElapsedMs }
                .thenBy { it.key },
        ).take(max)
}

/** Gemini Live posts a notification and also drives the mic: show one assistant capsule, not two. */
fun dedupeAssistant(all: Collection<LiveActivity>): List<LiveActivity> {
    val detected = all.filter { it.key == AssistantDetector.KEY_ASSISTANT }.map { it.sourcePackage }.toSet()
    return all.filterNot { it.kind == org.gachichio.capsule.model.Kind.ASSISTANT && it.key.startsWith("n:") && it.sourcePackage in detected }
}
