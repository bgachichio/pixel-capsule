package org.gachichio.capsule.engine

/** Anchored voice grammar (critic F12): the verb must lead, numbers and units are parsed, anything else is NoMatch. */
sealed interface Command {
    data class Timer(val seconds: Int) : Command
    data object StopwatchStart : Command
    data object StopwatchStop : Command
    data class Torch(val on: Boolean) : Command
    data object Play : Command
    data object Pause : Command
    data object Next : Command
    data object Previous : Command
    data object MemoStart : Command
    data object MemoStop : Command
    data object TripStart : Command
    data object TripStop : Command
    data class Open(val appName: String) : Command
    data object NoMatch : Command
}

object VoiceGrammar {
    private val WORD_NUMBERS = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40, "forty five" to 45, "sixty" to 60,
    )
    private val TIMER = Regex("""^(?:set (?:a )?)?timer (?:for )?(.+?) (seconds?|secs?|minutes?|mins?|hours?|hrs?)$""")
    private val TIMER_LEAD = Regex("""^(.+?) (seconds?|secs?|minutes?|mins?|hours?) timer$""")

    /** One normaliser for speech and for app names, so "M-Pesa" and "m pesa" compare equal (red team F2). */
    fun normalise(s: String): String = s.lowercase().replace(Regex("""[^a-z0-9 ]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun parse(raw: String): Command {
        val t = normalise(raw)
        if (t.isEmpty() || t.length > 80) return Command.NoMatch
        if (t == "half an hour timer" || t == "timer for half an hour" || t == "timer half an hour") return Command.Timer(1800)
        (TIMER.matchEntire(t) ?: TIMER_LEAD.matchEntire(t))?.let { m ->
            val n = number(m.groupValues[1]) ?: return Command.NoMatch
            val mult = when (m.groupValues[2].first()) { 's' -> 1; 'm' -> 60; else -> 3600 }
            val secs = n.toLong() * mult
            return if (secs in 1..(24 * 3600)) Command.Timer(secs.toInt()) else Command.NoMatch
        }
        return when (t) {
            "start stopwatch", "stopwatch start", "start the stopwatch" -> Command.StopwatchStart
            "stop stopwatch", "stopwatch stop", "stop the stopwatch" -> Command.StopwatchStop
            "torch on", "turn on torch", "turn on the torch", "flashlight on", "turn on the flashlight" -> Command.Torch(true)
            "torch off", "turn off torch", "turn off the torch", "flashlight off", "turn off the flashlight" -> Command.Torch(false)
            "play", "play music", "resume", "resume music" -> Command.Play
            "pause", "pause music" -> Command.Pause
            "next", "next track", "next song", "skip", "skip song" -> Command.Next
            "previous", "previous track", "previous song", "last song" -> Command.Previous
            "record memo", "start memo", "record a memo", "new memo" -> Command.MemoStart
            "stop memo", "stop recording", "save memo" -> Command.MemoStop
            "start trip", "trip start", "track speed", "show speed" -> Command.TripStart
            "stop trip", "trip stop", "hide speed" -> Command.TripStop
            else -> if (t.startsWith("open ") && t.length > 5) Command.Open(t.removePrefix("open ").trim()) else Command.NoMatch
        }
    }

    private fun number(s: String): Int? = s.toIntOrNull()?.takeIf { it > 0 } ?: WORD_NUMBERS[s]
}
