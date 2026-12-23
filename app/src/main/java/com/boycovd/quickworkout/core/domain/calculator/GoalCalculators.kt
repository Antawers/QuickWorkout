package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.domain.epochDayInt
import java.time.LocalDate
import kotlin.math.ceil

object DailyPlanCalculator {
    /** Remaining goal split evenly across all days left in the current year, inclusive. */
    fun calculate(target: Int, done: Int, today: LocalDate): Int {
        val daysLeft = java.time.temporal.ChronoUnit.DAYS
            .between(today, LocalDate.of(today.year, 12, 31)).toInt() + 1
        val remaining = (target - done).coerceAtLeast(0)
        return ceil(remaining / daysLeft.toFloat()).toInt()
    }
}

object ProgressCalculator {
    fun fraction(target: Int, current: Int): Float {
        if (target <= 0) return 0f
        return (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }
}

object StreakCalculator {
    /** Consecutive days with a positive total. An empty today does not break the streak yet. */
    fun current(totalsByDay: Map<Int, Int>, today: LocalDate): Int {
        var cursor = today
        if ((totalsByDay[cursor.epochDayInt()] ?: 0) <= 0) {
            cursor = cursor.minusDays(1)
        }
        var streak = 0
        while ((totalsByDay[cursor.epochDayInt()] ?: 0) > 0) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun best(totalsByDay: Map<Int, Int>): Int {
        var best = 0
        var current = 0
        var previousDay: Int? = null
        totalsByDay.keys.sorted().forEach { day ->
            if ((totalsByDay[day] ?: 0) > 0) {
                current = if (previousDay != null && day == previousDay!! + 1) current + 1 else 1
                best = maxOf(best, current)
            } else {
                current = 0
            }
            previousDay = day
        }
        return best
    }
}
