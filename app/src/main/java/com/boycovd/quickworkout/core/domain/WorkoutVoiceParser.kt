package com.boycovd.quickworkout.core.domain

/** Result of parsing the workout voice command "готово [число]" and its variants. */
data class WorkoutVoiceResult(
    val isCommand: Boolean,
    val amount: Int? = null,
)

object WorkoutVoiceParser {
    val READY_WORDS: Set<String> = setOf("готово", "готова", "готов", "готовы")

    fun parse(spoken: String): WorkoutVoiceResult {
        val normalized = VoiceWords.normalize(spoken)
        if (normalized.isBlank()) return WorkoutVoiceResult(false)
        val tokens = normalized.split(' ')
        if (tokens.none { it in READY_WORDS }) return WorkoutVoiceResult(false)
        val rest = tokens.filterNot { it in READY_WORDS }.joinToString(" ")
        val amount = if (rest.isBlank()) null else VoiceNumberParser.parse(rest)
        return WorkoutVoiceResult(isCommand = true, amount = amount)
    }
}
