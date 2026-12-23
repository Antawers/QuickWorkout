package com.boycovd.quickworkout.core.model

import java.util.Locale

/** Wide meaning: exercises, habits and anything else the user wants to track. */
enum class TrackerKind { EXERCISE, HABIT }

/** How a single value is interpreted and displayed. */
enum class MeasurementType(val defaultUnit: String) {
    COUNT("раз"),
    DURATION("мин"),
    SECONDS("сек"),
    CHECK("раз"),
}

/** Optional equipment for an exercise. NONE is never shown in the UI. */
enum class Equipment(val title: String) {
    NONE(""),
    KETTLEBELL("Гиря"),
    DUMBBELLS("Гантели"),
    BARBELL("Штанга"),
    OTHER("Другое"),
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
    /** Equipment used by default; NONE means a regular bodyweight exercise. */
    val equipment: Equipment = Equipment.NONE,
    /** Starting weight in kg. Only meaningful together with a non-NONE equipment. */
    val defaultWeightKg: Double? = null,
)

data class TrackerEntry(
    val id: Long = 0L,
    val itemId: Long,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
    /** Snapshot of equipment/weight at the moment the set was performed. */
    val equipment: Equipment = Equipment.NONE,
    val weightKg: Double? = null,
)

data class ExportRow(
    val itemName: String,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
    val equipment: Equipment = Equipment.NONE,
    val weightKg: Double? = null,
)

/** One exercise inside "Моя тренировка". */
data class WorkoutPlanItem(
    val id: Long = 0L,
    val itemId: Long,
    val sets: Int = 3,
    val target: Int = 10,
    val sortOrder: Int = 0,
)

fun MeasurementType.defaultQuickAdd(): Int? = when (this) {
    MeasurementType.COUNT -> 10
    MeasurementType.DURATION -> 5
    MeasurementType.SECONDS -> 30
    MeasurementType.CHECK -> 1
}

fun MeasurementType.displayName(): String = when (this) {
    MeasurementType.COUNT -> "Разы"
    MeasurementType.DURATION -> "Минуты"
    MeasurementType.SECONDS -> "Секунды"
    MeasurementType.CHECK -> "Чек"
}

fun formatWeightKg(value: Double): String {
    val rounded = String.format(Locale.US, "%.2f", value)
        .trimEnd('0')
        .trimEnd('.')
        .replace('.', ',')
    return rounded.ifEmpty { "0" }
}

/** "Гиря · 16 кг" for weighted exercises, null for regular ones. */
fun Equipment.describe(weightKg: Double?): String? {
    if (this == Equipment.NONE) return null
    val weight = weightKg?.takeIf { it > 0.0 }
        ?.let { " · ${formatWeightKg(it)} кг" }
        .orEmpty()
    return "$title$weight"
}
