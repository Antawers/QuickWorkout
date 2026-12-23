package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.model.WeightEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Imports weight history from a simple CSV exported by another app.
 * Supports `date;weight`, `date,weight`, tab-separated, dot or comma decimals,
 * and the most common Russian/European date formats. Rows with the same day
 * are merged (the last row wins).
 */
object WeightCsvParser {
    private val DATE_FORMATS = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("yyyyMMdd"),
    )
    private val NUMBER = Regex("[0-9]+(?:[.,][0-9]+)?")

    fun parse(text: String): List<WeightEntry> {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val separator = when {
            lines.first().contains(';') -> ';'
            lines.first().contains(',') -> ','
            lines.first().contains('\t') -> '\t'
            else -> ';'
        }

        val result = LinkedHashMap<Int, WeightEntry>()
        lines.forEachIndexed { index, line ->
            val parts = line.split(separator).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) return@forEachIndexed
            if (index == 0 && looksLikeHeader(parts)) return@forEachIndexed

            val parsed = parsePair(parts[0], parts[1]) ?: parsePair(parts[1], parts[0])
                ?: return@forEachIndexed
            result[parsed.epochDay] = parsed
        }
        return result.values.sortedBy { it.epochDay }
    }

    private fun looksLikeHeader(parts: List<String>): Boolean {
        val joined = parts.joinToString(" ").lowercase()
        return parseDate(parts[0]) == null &&
            (joined.contains("date") || joined.contains("дата") ||
                joined.contains("weight") || joined.contains("вес") ||
                joined.contains("kg") || joined.contains("кг"))
    }

    private fun parsePair(datePart: String, weightPart: String): WeightEntry? {
        val date = parseDate(datePart) ?: return null
        val kg = NUMBER.find(weightPart)?.value?.replace(',', '.')?.toDoubleOrNull()
            ?: return null
        if (kg <= 0.0) return null
        return WeightEntry(
            id = 0L,
            epochDay = date.toEpochDay().toInt(),
            weightKg = kg,
            recordedAt = 0L,
        )
    }

    fun parseDate(value: String): LocalDate? {
        val text = value.trim().trim('"')
        DATE_FORMATS.forEach { formatter ->
            try {
                return LocalDate.parse(text, formatter)
            } catch (_: DateTimeParseException) {
                // try next format
            }
        }
        return null
    }
}
