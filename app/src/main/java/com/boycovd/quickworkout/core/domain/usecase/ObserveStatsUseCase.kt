package com.boycovd.quickworkout.core.domain.usecase

import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.calculator.StatsAggregator
import com.boycovd.quickworkout.core.domain.calculator.StreakCalculator
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.domain.epochDayInt
import com.boycovd.quickworkout.core.model.StatsData
import com.boycovd.quickworkout.core.model.StatsRange
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

class ObserveStatsUseCase(
    private val repository: TrackerRepository,
    private val clock: AppClock,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(itemId: Long, range: StatsRange): Flow<StatsData?> {
        return clock.observeToday().flatMapLatest { today ->
            combine(
                repository.observeItems(includeArchived = true),
                repository.observeEntries(itemId),
            ) { items, entries ->
                val item = items.firstOrNull { it.id == itemId } ?: return@combine null
                val byDay = entries.groupingBy { it.epochDay }.fold(0) { acc, entry -> acc + entry.amount }
                val pages = StatsAggregator.chartPages(entries, today, range)
                val points = pages.last().points
                val total = points.sumOf { it.value }
                val previous = StatsAggregator.previousTotal(entries, today, range)
                StatsData(
                    item = item,
                    range = range,
                    points = points,
                    calendar = StatsAggregator.calendar(entries, today),
                    total = total,
                    average = if (points.isEmpty()) 0 else total / points.size,
                    previousTotal = previous,
                    currentStreak = StreakCalculator.current(byDay, today),
                    bestStreak = StreakCalculator.best(byDay),
                    chartPages = pages,
                    historyCalendar = StatsAggregator.calendar(
                        entries = entries,
                        today = today,
                        days = 7 * StatsAggregator.WEEK_CHART_PAGES,
                    ),
                )
            }
        }
    }
}
