package com.boycovd.quickworkout.core.model

data class DashboardItem(
    val item: TrackerItem,
    val todayTotal: Int,
    val yearTotal: Int,
    val streak: Int,
    val plan: Int,
    val progress: Float,
    val completedToday: Boolean,
)

/** Aggregated numbers for the top card. Mixed units are shown as generic "ед." */
data class DashboardSummary(
    val todayTotal: Int = 0,
    val yearTotal: Int = 0,
    val goalYearTotal: Int = 0,
    val yearGoal: Int? = null,
    val remaining: Int = 0,
    val dailyPlan: Int = 0,
    val unitLabel: String = "раз",
    val activeItems: Int = 0,
    val completedToday: Int = 0,
    val bestStreak: Int = 0,
    val progress: Float = 0f,
)

data class DashboardData(
    val items: List<DashboardItem> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
)

data class StatPoint(
    val label: String,
    val value: Int,
    val epochDay: Int? = null,
)

data class StatChartPage(
    val title: String,
    val points: List<StatPoint>,
)

data class CalendarDay(
    val epochDay: Int,
    val total: Int,
    val entries: List<TrackerEntry>,
)

enum class StatsRange { WEEK, MONTH, YEAR }

data class StatsData(
    val item: TrackerItem,
    val range: StatsRange,
    val points: List<StatPoint>,
    val calendar: List<CalendarDay>,
    val total: Int,
    val average: Int,
    val previousTotal: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val chartPages: List<StatChartPage> = emptyList(),
    val historyCalendar: List<CalendarDay> = emptyList(),
) {
    val trendPercent: Int
        get() = if (previousTotal <= 0) 0 else ((total - previousTotal) * 100f / previousTotal).toInt()
}
