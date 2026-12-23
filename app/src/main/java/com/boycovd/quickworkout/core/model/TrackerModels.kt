package com.boycovd.quickworkout.core.model

/** Wide meaning: exercises, habits and anything else the user wants to track. */
enum class TrackerKind { EXERCISE, HABIT }

/** How a single value is interpreted and displayed. */
enum class MeasurementType(val defaultUnit: String) {
    COUNT("раз"),
    DURATION("мин"),
    CHECK("раз"),
}

enum class GoalPeriod { NONE, DAILY, YEARLY }

data class Goal(
    val period: GoalPeriod = GoalPeriod.NONE,
    val target: Int? = null,
) {
    val hasGoal: Boolean
        get() = period != GoalPeriod.NONE && target != null && target > 0
}

data class TrackerItem(
    val id: Long = 0L,
    val name: String,
    val kind: TrackerKind = TrackerKind.EXERCISE,
    val measurement: MeasurementType = MeasurementType.COUNT,
    val unitLabel: String = measurement.defaultUnit,
    /** Value added by one tap. Null means "always ask for a value". */
    val quickAddAmount: Int? = null,
    val goal: Goal = Goal(),
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val accentColor: Long? = null,
    val createdAt: Long = 0L,
)

data class TrackerEntry(
    val id: Long = 0L,
    val itemId: Long,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
)

data class ExportRow(
    val itemName: String,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
)

fun MeasurementType.defaultQuickAdd(): Int? = when (this) {
    MeasurementType.COUNT -> 10
    MeasurementType.DURATION -> 5
    MeasurementType.CHECK -> 1
}
