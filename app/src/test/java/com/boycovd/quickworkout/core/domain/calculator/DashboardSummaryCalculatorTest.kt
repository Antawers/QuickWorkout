package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.TrackerItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DashboardSummaryCalculatorTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun item(
        name: String,
        todayTotal: Int = 0,
        yearTotal: Int = 0,
        target: Int? = null,
        unit: String = "раз",
        streak: Int = 0,
    ) = DashboardItem(
        item = TrackerItem(
            id = name.hashCode().toLong(),
            name = name,
            unitLabel = unit,
            goal = if (target == null) Goal() else Goal(GoalPeriod.YEARLY, target),
        ),
        todayTotal = todayTotal,
        yearTotal = yearTotal,
        streak = streak,
        plan = 0,
        progress = 0f,
        completedToday = false,
    )

    @Test
    fun `summary adds today values and yearly goal progress`() {
        val summary = DashboardSummaryCalculator.calculate(
            listOf(
                item("Отжимания", todayTotal = 30, yearTotal = 300, target = 365, streak = 4),
                item("Подтягивания", todayTotal = 10, yearTotal = 50, target = 100, streak = 7),
            ),
            today,
        )
        assertEquals(40, summary.todayTotal)
        assertEquals(350, summary.yearTotal)
        assertEquals(350, summary.goalYearTotal)
        assertEquals(465, summary.yearGoal)
        assertEquals(115, summary.remaining)
        assertEquals(4, summary.dailyPlan)
        assertEquals(7, summary.bestStreak)
        assertEquals(2, summary.completedToday)
    }

    @Test
    fun `summary marks mixed units as generic`() {
        val summary = DashboardSummaryCalculator.calculate(
            listOf(
                item("Отжимания", todayTotal = 10),
                item("Планка", todayTotal = 2, unit = "мин"),
            ),
            today,
        )
        assertEquals("ед.", summary.unitLabel)
        assertEquals(12, summary.todayTotal)
        assertNull(summary.yearGoal)
        assertEquals(0, summary.dailyPlan)
    }

    @Test
    fun `summary is empty when there are no items`() {
        val summary = DashboardSummaryCalculator.calculate(emptyList(), today)
        assertEquals(0, summary.todayTotal)
        assertEquals(0, summary.activeItems)
        assertNull(summary.yearGoal)
    }
}
