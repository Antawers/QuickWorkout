package com.boycovd.quickworkout.core.domain

import java.util.Locale

/** Detects the spoken "save" command inside recognized / typed text. */
object VoiceCommand {
    private val DEFAULT_ALIASES = setOf("записать", "запиши", "сохранить")

    fun variants(command: String): Set<String> {
        val value = command.trim().lowercase(Locale("ru"))
        if (value.isBlank()) return emptySet()
        return if (value == "записать") DEFAULT_ALIASES else setOf(value)
    }

    fun matches(text: String, command: String): Boolean {
        val normalized = text.lowercase(Locale("ru"))
        return variants(command).any { normalized.contains(it) }
    }

    fun strip(text: String, command: String): String {
        var result = text.lowercase(Locale("ru"))
        variants(command).forEach { result = result.replace(it, " ") }
        return result.trim()
    }
}
