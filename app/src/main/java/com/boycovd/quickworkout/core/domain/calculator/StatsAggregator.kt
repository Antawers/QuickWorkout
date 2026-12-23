package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.model.CalendarDay
import com.boycovd.quickworkout.core.model.StatChartPage
import com.boycovd.quickworkout.core.model.StatsRange
import com.boycovd.quickworkout.core.model.StatPoint
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.domain.epochDayInt
import java.time.DayOfWeek
import java.time.LocalDate

object StatsAggregator {
    const val WEEK_CHART_PAGES = 12
    const val MONTH_CHART_PAGES = 12
    const val YEAR_CHART_PAGES = 5

    private val weekLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val monthLabels = listOf(
        "Янв", "Фев", "Мар", "Апр", "Май", "Июн",
        "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек",
    )
    private val monthNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
    )
    private val monthShort = listOf(
        "янв", "фев", "мар", "апр", "мая", "июн",
        "июл", "авг", "сен", "окт", "ноя", "дек",
    )

    private fun totals(entries: List<TrackerEntry>): Map<Int, Int> =
        entries.groupingBy { it.epochDay }.fold(0) { acc, entry -> acc + entry.amount }

    private fun weekPoints(byDay: Map<Int, Int>, monday: LocalDate): List<StatPoint> =
        (0..6).map { index ->
            val day = monday.plusDays(index.toLong())
            StatPoint(weekLabels[index], byDay[day.epochDayInt()] ?: 0, day.epochDayInt())
        }

    fun week(entries: List<TrackerEntry>, today: LocalDate): List<StatPoint> =
        weekPoints(totals(entries), today.with(DayOfWeek.MONDAY))

    private fun monthPoints(byDay: Map<Int, Int>, monthStart: LocalDate): List<StatPoint> {
        val length = monthStart.lengthOfMonth()
        val buckets = listOf(1..7, 8..14, 15..21, 22..length)
        return buckets.mapNotNull { bucket ->
            if (bucket.first > length) return@mapNotNull null
            val value = bucket.sumOf { day -> byDay[monthStart.withDayOfMonth(day).epochDayInt()] ?: 0 }
            StatPoint("${bucket.first}-${bucket.last}", value)
        }
    }

    fun month(entries: List<TrackerEntry>, today: LocalDate): List<StatPoint> =
        monthPoints(totals(entries), today.withDayOfMonth(1))

    private fun yearPoints(byDay: Map<Int, Int>, year: Int): List<StatPoint> =
        (1..12).map { month ->
            val start = LocalDate.of(year, month, 1)
            val value = (1..start.lengthOfMonth()).sumOf { day ->
                byDay[start.withDayOfMonth(day).epochDayInt()] ?: 0
            }
            StatPoint(monthLabels[month - 1], value)
        }

    fun year(entries: List<TrackerEntry>, today: LocalDate): List<StatPoint> =
        yearPoints(totals(entries), today.year)

    private fun dateLabel(day: LocalDate): String =
        "${day.dayOfMonth} ${monthShort[day.monthValue - 1]}"

    private fun weekTitle(monday: LocalDate): String {
        val sunday = monday.plusDays(6)
        return if (monday.month == sunday.month) {
            "${monday.dayOfMonth}–${sunday.dayOfMonth} ${monthShort[sunday.monthValue - 1]}"
        } else {
            "${dateLabel(monday)} – ${dateLabel(sunday)}"
        }
    }

    fun weekPages(
        entries: List<TrackerEntry>,
        today: LocalDate,
        pages: Int = WEEK_CHART_PAGES,
    ): List<StatChartPage> {
        val byDay = totals(entries)
        val currentMonday = today.with(DayOfWeek.MONDAY)
        return (pages - 1 downTo 0).map { weeksBack ->
            val monday = currentMonday.minusWeeks(weeksBack.toLong())
            StatChartPage(weekTitle(monday), weekPoints(byDay, monday))
        }
    }

    fun monthPages(
        entries: List<TrackerEntry>,
        today: LocalDate,
        pages: Int = MONTH_CHART_PAGES,
    ): List<StatChartPage> {
        val byDay = totals(entries)
        val currentMonth = today.withDayOfMonth(1)
        return (pages - 1 downTo 0).map { monthsBack ->
            val monthStart = currentMonth.minusMonths(monthsBack.toLong())
            StatChartPage(
                "${monthNames[monthStart.monthValue - 1]} ${monthStart.year}",
                monthPoints(byDay, monthStart),
            )
        }
    }

    fun yearPages(
        entries: List<TrackerEntry>,
        today: LocalDate,
        pages: Int = YEAR_CHART_PAGES,
    ): List<StatChartPage> {
        val byDay = totals(entries)
        return (pages - 1 downTo 0).map { yearsBack ->
            val year = today.year - yearsBack
            StatChartPage(year.toString(), yearPoints(byDay, year))
        }
    }

    fun chartPages(
        entries: List<TrackerEntry>,
        today: LocalDate,
        range: StatsRange,
    ): List<StatChartPage> = when (range) {
        StatsRange.WEEK -> weekPages(entries, today)
        StatsRange.MONTH -> monthPages(entries, today)
        StatsRange.YEAR -> yearPages(entries, today)
    }

    fun calendar(entries: List<TrackerEntry>, today: LocalDate, days: Int = 35): List<CalendarDay> {
        val byDay = entries.groupBy { it.epochDay }
        // End on Sunday so 35 days form five aligned Monday-Sunday rows.
        val end = today.with(DayOfWeek.SUNDAY)
        val start = end.minusDays((days - 1).toLong())
        return (0 until days).map { offset ->
            val day = start.plusDays(offset.toLong())
            val dayEntries = byDay[day.epochDayInt()].orEmpty()
            CalendarDay(
                epochDay = day.epochDayInt(),
                total = dayEntries.sumOf { it.amount },
                entries = dayEntries.sortedBy { it.performedAt },
            )
        }
    }

    fun previousTotal(entries: List<TrackerEntry>, today: LocalDate, range: StatsRange): Int {
        val byDay = totals(entries)
        return when (range) {
            StatsRange.WEEK -> {
                val currentMonday = today.with(DayOfWeek.MONDAY)
                (1..7).sumOf { offset -> byDay[currentMonday.minusDays(offset.toLong()).epochDayInt()] ?: 0 }
            }
            StatsRange.MONTH -> {
                val previousMonth = today.minusMonths(1).withDayOfMonth(1)
                (1..previousMonth.lengthOfMonth()).sumOf { day ->
                    byDay[previousMonth.withDayOfMonth(day).epochDayInt()] ?: 0
                }
            }
            StatsRange.YEAR -> {
                val currentYearStart = LocalDate.of(today.year, 1, 1).epochDayInt()
                val previousYearStart = LocalDate.of(today.year - 1, 1, 1).epochDayInt()
                entries.filter { it.epochDay >= previousYearStart && it.epochDay < currentYearStart }
                    .sumOf { it.amount }
            }
        }
    }
}
