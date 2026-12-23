package com.boycovd.quickworkout.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightCsvParserTest {
    @Test
    fun parsesSemicolonCsv() {
        val rows = WeightCsvParser.parse("2026-12-18;78.4\n2026-12-19;78,5\n")
        assertEquals(2, rows.size)
        assertEquals(78.4, rows[0].weightKg, 0.001)
        assertEquals(78.5, rows[1].weightKg, 0.001)
    }

    @Test
    fun parsesEuropeanDatesAndHeader() {
        val rows = WeightCsvParser.parse("Дата;Вес, кг\n19.12.2026;78,5\n20/12/2026;78,2\n")
        assertEquals(2, rows.size)
        assertEquals(78.5, rows[0].weightKg, 0.001)
        assertEquals(78.2, rows[1].weightKg, 0.001)
    }

    @Test
    fun deduplicatesByDay() {
        val rows = WeightCsvParser.parse("2026-12-19;78.1\n2026-12-19;78.7\n")
        assertEquals(1, rows.size)
        assertEquals(78.7, rows[0].weightKg, 0.001)
    }

    @Test
    fun handlesReversedColumns() {
        val rows = WeightCsvParser.parse("78,5;2026-12-19\n")
        assertEquals(1, rows.size)
        assertEquals(78.5, rows[0].weightKg, 0.001)
    }
}
