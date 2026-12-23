package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.domain.epochDayInt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalculatorTest {
    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun `daily plan spreads remaining yearly goal across days left`() {
        assertEquals(12, DailyPlanCalculator.calculate(365, 0, today))
        assertEquals(2, DailyPlanCalculator.calculate(100, 50, today))
    }

    @Test
    fun `daily plan is zero when goal is reached`() {
        assertEquals(0, DailyPlanCalculator.calculate(100, 100, today))
        assertEquals(0, DailyPlanCalculator.calculate(100, 120, today))
    }

    @Test
    fun `daily plan on last day is the whole remainder`() {
        val lastDay = LocalDate.of(2026, 12, 31)
        assertEquals(7, DailyPlanCalculator.calculate(10, 3, lastDay))
    }

    @Test
    fun `progress is clamped between zero and one`() {
        assertEquals(0.5f, ProgressCalculator.fraction(100, 50))
        assertEquals(1f, ProgressCalculator.fraction(100, 500))
        assertEquals(0f, ProgressCalculator.fraction(0, 10))
    }

    @Test
    fun `current streak counts back from yesterday when today is empty`() {
        val totals = mapOf(
            today.minusDays(1).epochDayInt() to 10,
            today.minusDays(2).epochDayInt() to 5,
            today.minusDays(3).epochDayInt() to 1,
        )
        assertEquals(3, StreakCalculator.current(totals, today))
    }

    @Test
    fun `current streak includes today and stops at a gap`() {
        val totals = mapOf(
            today.epochDayInt() to 10,
            today.minusDays(1).epochDayInt() to 5,
            today.minusDays(3).epochDayInt() to 1,
        )
        assertEquals(2, StreakCalculator.current(totals, today))
    }

    @Test
    fun `best streak finds the longest consecutive run`() {
        val start = LocalDate.of(2026, 11, 1)
        val totals = mapOf(
            start.epochDayInt() to 1,
            start.plusDays(1).epochDayInt() to 1,
            start.plusDays(2).epochDayInt() to 1,
            start.plusDays(4).epochDayInt() to 1,
        )
        assertEquals(3, StreakCalculator.best(totals))
    }
}
