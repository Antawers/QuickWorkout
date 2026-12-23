package com.boycovd.quickworkout.core.model

/** A workout plan row resolved with its exercise. */
data class WorkoutPlanEntry(
    val plan: WorkoutPlanItem,
    val item: TrackerItem,
) {
    val isTimed: Boolean get() = item.measurement == MeasurementType.SECONDS

    /** "4 × 12" / "3 × 45 сек". */
    val prescription: String
        get() = "${plan.sets} × ${plan.target} ${if (isTimed) "сек" else "раз"}"

    val equipmentLabel: String?
        get() = item.equipment.describe(item.defaultWeightKg)
}
