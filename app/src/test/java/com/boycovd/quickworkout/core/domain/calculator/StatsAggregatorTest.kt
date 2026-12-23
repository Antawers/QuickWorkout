package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.domain.epochDayInt
import com.boycovd.quickworkout.core.domain.epochDayToDate
import com.boycovd.quickworkout.core.model.StatsRange
import com.boycovd.quickworkout.core.model.TrackerEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsAggregatorTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun entry(day: LocalDate, amount: Int): TrackerEntry = TrackerEntry(
        itemId = 1,
        amount = amount,
        performedAt = day.toEpochDay() * 86_400_000L,
        epochDay = day.epochDayInt(),
    )

    @Test
    fun `week has seven points monday through sunday`() {
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val points = StatsAggregator.week(
            listOf(entry(monday, 10), entry(monday.plusDays(2), 5)),
            today,
        )
        assertEquals(7, points.size)
        assertEquals("Пн", points.first().label)
        assertEquals("Вс", points.last().label)
        assertEquals(10, points.first().value)
        assertEquals(5, points[2].value)
    }

    @Test
    fun `month is split into four buckets`() {
        val points = StatsAggregator.month(
            listOf(
                entry(today.withDayOfMonth(1), 1),
                entry(today.withDayOfMonth(8), 2),
                entry(today.withDayOfMonth(15), 3),
                entry(today.withDayOfMonth(22), 4),
            ),
            today,
        )
        assertEquals(4, points.size)
        assertEquals(1, points[0].value)
        assertEquals(2, points[1].value)
        assertEquals(3, points[2].value)
        assertEquals(4, points[3].value)
    }

    @Test
    fun `year has twelve month points`() {
        val points = StatsAggregator.year(
            listOf(entry(LocalDate.of(2026, 1, 10), 7), entry(LocalDate.of(2026, 12, 1), 3)),
            today,
        )
        assertEquals(12, points.size)
        assertEquals(7, points.first().value)
        assertEquals(3, points.last().value)
    }

    @Test
    fun `calendar returns requested number of days with totals`() {
        val calendar = StatsAggregator.calendar(
            listOf(entry(today, 4), entry(today, 6)),
            today,
            days = 7,
        )
        assertEquals(7, calendar.size)
        val todayRow = calendar.first { it.epochDay == today.epochDayInt() }
        assertEquals(10, todayRow.total)
        assertEquals(2, todayRow.entries.size)
        assertEquals(java.time.DayOfWeek.MONDAY, epochDayToDate(calendar.first().epochDay).dayOfWeek)
    }

    @Test
    fun `previous week total compares with the preceding week`() {
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val entries = listOf(entry(monday.minusDays(7), 8), entry(monday.minusDays(1), 2))
        assertEquals(10, StatsAggregator.previousTotal(entries, today, StatsRange.WEEK))
    }

    @Test
    fun `previous year total ignores older years`() {
        val entries = listOf(
            entry(LocalDate.of(2024, 6, 1), 99),
            entry(LocalDate.of(2025, 2, 1), 7),
            entry(LocalDate.of(2026, 1, 1), 3),
        )
        assertEquals(7, StatsAggregator.previousTotal(entries, today, StatsRange.YEAR))
    }

    @Test
    fun `week chart pages end with current week and include previous weeks`() {
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val previousMonday = monday.minusWeeks(1)
        val entries = listOf(
            entry(monday, 4),
            entry(previousMonday.plusDays(2), 9),
        )
        val pages = StatsAggregator.weekPages(entries, today)
        assertEquals(StatsAggregator.WEEK_CHART_PAGES, pages.size)
        assertEquals(StatsAggregator.week(entries, today), pages.last().points)
        val previousWeek = pages[pages.lastIndex - 1]
        assertEquals(9, previousWeek.points[2].value)
        assertEquals(previousMonday.plusDays(2).toEpochDay().toInt(), previousWeek.points[2].epochDay)
        assertEquals(
            monday.minusWeeks((StatsAggregator.WEEK_CHART_PAGES - 1).toLong()).toEpochDay().toInt(),
            pages.first().points.first().epochDay,
        )
    }

    @Test
    fun `month chart pages end with current month and include previous months`() {
        val entries = listOf(
            entry(LocalDate.of(2026, 11, 25), 5),
            entry(LocalDate.of(2026, 12, 1), 3),
        )
        val pages = StatsAggregator.monthPages(entries, today)
        assertEquals(StatsAggregator.MONTH_CHART_PAGES, pages.size)
        assertEquals(StatsAggregator.month(entries, today), pages.last().points)
        assertEquals("Декабрь 2026", pages.last().title)
        val november = pages[pages.lastIndex - 1]
        assertEquals("Ноябрь 2026", november.title)
        assertEquals("22-30", november.points.last().label)
        assertEquals(5, november.points.last().value)
    }

    @Test
    fun `year chart pages end with current year and include previous years`() {
        val entries = listOf(
            entry(LocalDate.of(2025, 5, 10), 6),
            entry(LocalDate.of(2026, 1, 10), 7),
        )
        val pages = StatsAggregator.yearPages(entries, today)
        assertEquals(StatsAggregator.YEAR_CHART_PAGES, pages.size)
        assertEquals(StatsAggregator.year(entries, today), pages.last().points)
        assertEquals("2026", pages.last().title)
        val previousYear = pages[pages.lastIndex - 1]
        assertEquals("2025", previousYear.title)
        assertEquals(6, previousYear.points[4].value)
    }
}
