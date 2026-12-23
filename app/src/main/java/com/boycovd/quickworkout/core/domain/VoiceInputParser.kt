package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.model.TrackerItem

data class VoiceParseResult(
    val item: TrackerItem? = null,
    val amount: Int? = null,
    val error: String? = null,
) {
    val ok: Boolean get() = item != null && amount != null
}

/**
 * Parses a full-voice phrase: "[Запиши] <Упражнение> <Число>".
 *
 * The leading trigger word is optional (the big button already starts listening).
 * The entry is fixed automatically after the recognizer's end-of-speech pause —
 * no confirmation word is needed.
 */
object VoiceInputParser {
    fun hasTrigger(spoken: String, trigger: String): Boolean =
        VoiceWords.contains(spoken, VoiceWords.triggerVariants(trigger))

    fun stripTrigger(spoken: String, trigger: String): String =
        VoiceWords.strip(spoken, VoiceWords.triggerVariants(trigger))

    fun parse(
        spoken: String,
        items: List<TrackerItem>,
        trigger: String = "запиши",
    ): VoiceParseResult {
        val text = VoiceWords.normalize(spoken)
        if (text.isBlank()) return VoiceParseResult(error = "Ничего не распознано")
        if (items.isEmpty()) return VoiceParseResult(error = "Добавьте упражнение или привычку в настройках")

        val rest = VoiceWords.strip(text, VoiceWords.triggerVariants(trigger))
        val matched = findItem(rest, items)
            ?: return VoiceParseResult(error = "Не нашёл упражнение в фразе")
        val withoutItem = rest.replace(VoiceWords.normalize(matched.name), " ")

        val amount = VoiceNumberParser.parse(withoutItem)
        if (amount == null || amount <= 0) return VoiceParseResult(error = "Не распознал число")
        return VoiceParseResult(item = matched, amount = amount)
    }

    private fun findItem(text: String, items: List<TrackerItem>): TrackerItem? {
        val longestFirst = items.sortedByDescending { VoiceWords.normalize(it.name).length }
        longestFirst.firstOrNull { text.contains(VoiceWords.normalize(it.name)) }?.let { return it }

        val tokens = text.split(' ').filter { it.length >= 5 }
        return longestFirst.firstOrNull { item ->
            VoiceWords.normalize(item.name).split(' ').any { word ->
                word.length >= 5 && tokens.any { token ->
                    token.startsWith(word.take(6)) || word.startsWith(token.take(6))
                }
            }
        }
    }
}
