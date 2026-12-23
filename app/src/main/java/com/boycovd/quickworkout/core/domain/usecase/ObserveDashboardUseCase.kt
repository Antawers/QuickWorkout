package com.boycovd.quickworkout.core.domain.usecase

import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.calculator.DailyPlanCalculator
import com.boycovd.quickworkout.core.domain.calculator.DashboardSummaryCalculator
import com.boycovd.quickworkout.core.domain.calculator.ProgressCalculator
import com.boycovd.quickworkout.core.domain.calculator.StreakCalculator
import com.boycovd.quickworkout.core.domain.epochDayInt
import com.boycovd.quickworkout.core.domain.firstDayOfYear
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.DashboardData
import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.MeasurementType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

class ObserveDashboardUseCase(
    private val repository: TrackerRepository,
    private val clock: AppClock,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<DashboardData> {
        return clock.observeToday().flatMapLatest { currentDate ->
            combine(
                repository.observeItems(includeArchived = false),
                repository.observeEntriesSince(firstDayOfYear(currentDate.year)),
            ) { items, entries ->
                val todayKey = currentDate.epochDayInt()
                val rows = items.map { item ->
                    val own = entries.filter { it.itemId == item.id }
                    val todayTotal = own.filter { it.epochDay == todayKey }.sumOf { it.amount }
                    val yearTotal = own.sumOf { it.amount }
                    val byDay = own.groupingBy { it.epochDay }.fold(0) { acc, entry -> acc + entry.amount }
                    val goal = item.goal
                    val plan = if (goal.period == GoalPeriod.YEARLY && goal.target != null) {
                        DailyPlanCalculator.calculate(goal.target, yearTotal, currentDate)
                    } else {
                        0
                    }
                    val progress = when {
                        goal.period == GoalPeriod.YEARLY && goal.target != null ->
                            ProgressCalculator.fraction(goal.target, yearTotal)
                        goal.period == GoalPeriod.DAILY && goal.target != null ->
                            ProgressCalculator.fraction(goal.target, todayTotal)
                        else -> 0f
                    }
                    DashboardItem(
                        item = item,
                        todayTotal = todayTotal,
                        yearTotal = yearTotal,
                        streak = StreakCalculator.current(byDay, currentDate),
                        plan = plan,
                        progress = progress,
                        completedToday = item.measurement == MeasurementType.CHECK && todayTotal > 0,
                    )
                }
                DashboardData(
                    items = rows,
                    summary = DashboardSummaryCalculator.calculate(rows, currentDate),
                )
            }
        }
    }
}
