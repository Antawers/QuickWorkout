package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.WorkoutSession
import com.boycovd.quickworkout.core.model.WorkoutSetResult

data class WorkoutExerciseSummary(
    val itemId: Long,
    val name: String,
    val measurement: MeasurementType,
    val unitLabel: String,
    val plannedSets: Int,
    val sets: List<WorkoutSetResult>,
    val totalAmount: Int,
    /** weight × reps for weighted rep exercises; null when volume is not applicable. */
    val volumeKg: Double?,
) {
    val setsCompleted: Int get() = sets.size
    val totalReps: Int get() = if (measurement == MeasurementType.COUNT) totalAmount else 0
    val totalSeconds: Int get() = if (measurement == MeasurementType.SECONDS) totalAmount else 0
}

data class WorkoutSummary(
    val durationMillis: Long,
    val setsCompleted: Int,
    val exercises: List<WorkoutExerciseSummary>,
    val totalReps: Int,
    val totalSeconds: Int,
    val totalVolumeKg: Double,
) {
    val hasVolume: Boolean get() = exercises.any { it.volumeKg != null }
}

object WorkoutSummaryCalculator {
    fun calculate(session: WorkoutSession): WorkoutSummary {
        val duration = if (session.startedAtMillis <= 0L || session.finishedAtMillis < session.startedAtMillis) {
            0L
        } else {
            session.finishedAtMillis - session.startedAtMillis
        }
        val exercises = session.completed
            .groupBy { it.planIndex }
            .toSortedMap()
            .map { (planIndex, sets) ->
                val first = sets.first()
                val plannedSets = session.plan.getOrNull(planIndex)?.plan?.sets ?: sets.size
                val hasWeightedReps = first.measurement == MeasurementType.COUNT &&
                    sets.any { it.equipment != Equipment.NONE && (it.weightKg ?: 0.0) > 0.0 }
                val volume = if (hasWeightedReps) {
                    sets.sumOf { (it.weightKg ?: 0.0) * it.amount }
                } else {
                    null
                }
                WorkoutExerciseSummary(
                    itemId = first.itemId,
                    name = first.itemName,
                    measurement = first.measurement,
                    unitLabel = first.unitLabel,
                    plannedSets = plannedSets,
                    sets = sets,
                    totalAmount = sets.sumOf { it.amount },
                    volumeKg = volume,
                )
            }
        return WorkoutSummary(
            durationMillis = duration,
            setsCompleted = session.completed.size,
            exercises = exercises,
            totalReps = exercises.sumOf { it.totalReps },
            totalSeconds = exercises.sumOf { it.totalSeconds },
            totalVolumeKg = exercises.sumOf { it.volumeKg ?: 0.0 },
        )
    }
}

/** Formats milliseconds as "мм:сс" or "ч:мм:сс" for timers and workout duration. */
fun formatDuration(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}
