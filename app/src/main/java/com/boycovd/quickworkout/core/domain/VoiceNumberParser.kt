package com.boycovd.quickworkout.core.domain

import java.util.Locale

/** Converts a spoken Russian number ("двадцать пять", "25 раз") into an Int. */
object VoiceNumberParser {
    private val UNITS = mapOf(
        "ноль" to 0,
        "один" to 1, "одна" to 1, "одно" to 1,
        "два" to 2, "две" to 2,
        "три" to 3, "четыре" to 4,
        "пять" to 5, "шесть" to 6, "семь" to 7, "восемь" to 8, "девять" to 9,
    )

    private val TEENS = mapOf(
        "десять" to 10,
        "одиннадцать" to 11, "двенадцать" to 12, "тринадцать" to 13,
        "четырнадцать" to 14, "пятнадцать" to 15, "шестнадцать" to 16,
        "семнадцать" to 17, "восемнадцать" to 18, "девятнадцать" to 19,
    )

    private val TENS = mapOf(
        "двадцать" to 20, "тридцать" to 30, "сорок" to 40,
        "пятьдесят" to 50, "шестьдесят" to 60, "семьдесят" to 70,
        "восемьдесят" to 80, "девяносто" to 90,
    )

    private val HUNDREDS = mapOf(
        "сто" to 100, "двести" to 200, "триста" to 300, "четыреста" to 400,
        "пятьсот" to 500, "шестьсот" to 600, "семьсот" to 700,
        "восемьсот" to 800, "девятьсот" to 900,
    )

    fun parse(input: String): Int? {
        val text = input.lowercase(Locale("ru"))
            .replace(Regex("[^0-9a-zа-яё\\s-]"), " ")
            .replace('-', ' ')
            .trim()
        if (text.isBlank()) return null

        Regex("\\d+").find(text)?.value?.toIntOrNull()?.let { return it }

        var total = 0
        var matched = false
        text.split(Regex("\\s+")).forEach { token ->
            val value = UNITS[token] ?: TEENS[token] ?: TENS[token] ?: HUNDREDS[token]
            if (value != null) {
                total += value
                matched = true
            }
        }
        return if (matched && total > 0) total else null
    }
}
