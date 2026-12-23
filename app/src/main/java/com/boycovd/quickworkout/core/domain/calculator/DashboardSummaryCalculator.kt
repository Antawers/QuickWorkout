package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.DashboardSummary
import com.boycovd.quickworkout.core.model.GoalPeriod
import java.time.LocalDate

/**
 * Overall numbers are only meaningful when the user tracks comparable units.
 * If units are mixed, the label becomes "ед." instead of pretending minutes are reps.
 */
object DashboardSummaryCalculator {
    fun calculate(items: List<DashboardItem>, today: LocalDate): DashboardSummary {
        if (items.isEmpty()) return DashboardSummary()

        val units = items.map { it.item.unitLabel.trim() }.filter { it.isNotEmpty() }.distinct()
        val unit = units.singleOrNull() ?: "ед."

        val yearly = items.filter {
            it.item.goal.period == GoalPeriod.YEARLY &&
                (it.item.goal.target ?: 0) > 0
        }
        val target = yearly.sumOf { it.item.goal.target ?: 0 }
        val goalYearTotal = yearly.sumOf { it.yearTotal }
        val hasGoal = target > 0
        val remaining = (target - goalYearTotal).coerceAtLeast(0)

        return DashboardSummary(
            todayTotal = items.sumOf { it.todayTotal },
            yearTotal = items.sumOf { it.yearTotal },
            goalYearTotal = goalYearTotal,
            yearGoal = target.takeIf { hasGoal },
            remaining = remaining,
            dailyPlan = if (hasGoal) {
                DailyPlanCalculator.calculate(target, goalYearTotal, today)
            } else {
                0
            },
            unitLabel = unit,
            activeItems = items.size,
            completedToday = items.count { it.todayTotal > 0 },
            bestStreak = items.maxOfOrNull { it.streak } ?: 0,
            progress = if (hasGoal) ProgressCalculator.fraction(target, goalYearTotal) else 0f,
        )
    }
}
