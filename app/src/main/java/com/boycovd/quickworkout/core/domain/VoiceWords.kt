package com.boycovd.quickworkout.core.domain

import java.util.Locale

/** Whole-word detection and removal of spoken service words (trigger, fixation). */
object VoiceWords {
    fun normalize(text: String): String = text
        .lowercase(Locale("ru"))
        .replace('ё', 'е')
        .replace(Regex("[^0-9a-zа-я\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun triggerVariants(trigger: String): Set<String> {
        val base = normalize(trigger)
        if (base.isBlank()) return emptySet()
        return if (base == "запиши") setOf("запиши", "записать") else setOf(base)
    }

    fun contains(text: String, words: Set<String>): Boolean {
        if (words.isEmpty()) return false
        return pattern(words).containsMatchIn(normalize(text))
    }

    fun strip(text: String, words: Set<String>): String {
        if (words.isEmpty()) return normalize(text)
        return pattern(words).replace(normalize(text), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun pattern(words: Set<String>): Regex {
        val alternatives = words
            .map { word -> word.split(' ').joinToString("\\s+") { Regex.escape(it) } }
            .sortedByDescending { it.length }
            .joinToString("|")
        return Regex("(?<![\\p{L}\\p{N}])($alternatives)(?![\\p{L}\\p{N}])")
    }
}
