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

enum class WorkoutPhase { IDLE, PREPARE, WORK, REST, FINISHED }

/** Short sound/vibration cues during a workout. */
enum class WorkoutCue {
    /** A timed exercise is about to finish (last 3 seconds). */
    TIMED_TICK,
    /** The rest countdown has reached zero. */
    REST_DONE,
}

/** One completed set saved during the current workout. */
data class WorkoutSetResult(
    val planIndex: Int,
    val itemId: Long,
    val itemName: String,
    /** 1-based set number inside the exercise. */
    val setNumber: Int,
    val amount: Int,
    val measurement: MeasurementType,
    val unitLabel: String,
    val equipment: Equipment = Equipment.NONE,
    val weightKg: Double? = null,
    val entryId: Long = 0L,
    val performedAt: Long = 0L,
)

/**
 * State machine data for the active workout.
 * All deadlines are monotonic milliseconds; wall timestamps are only for stored entries.
 */
data class WorkoutSession(
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val plan: List<WorkoutPlanEntry> = emptyList(),
    val exerciseIndex: Int = 0,
    val setIndex: Int = 0,
    /** Monotonic deadline for PREPARE, timed WORK or REST; 0 means open-ended. */
    val phaseDeadlineMono: Long = 0L,
    val workStartedAtMono: Long = 0L,
    /** Additional seconds added to the current timed set with "+15 сек". */
    val workExtraSeconds: Int = 0,
    val startedAtMillis: Long = 0L,
    val finishedAtMillis: Long = 0L,
    val restSeconds: Int = 60,
    val currentWeights: Map<Long, Double?> = emptyMap(),
    val completed: List<WorkoutSetResult> = emptyList(),
) {
    val isRunning: Boolean
        get() = phase == WorkoutPhase.PREPARE || phase == WorkoutPhase.WORK || phase == WorkoutPhase.REST

    val isFinished: Boolean get() = phase == WorkoutPhase.FINISHED

    val currentEntry: WorkoutPlanEntry?
        get() = if (phase == WorkoutPhase.IDLE || phase == WorkoutPhase.FINISHED) null
        else plan.getOrNull(exerciseIndex)

    /** During REST [currentEntry] already points at the upcoming set. */
    val upcomingEntry: WorkoutPlanEntry?
        get() = plan.getOrNull(exerciseIndex)

    val currentItem: TrackerItem? get() = currentEntry?.item
    val currentSetNumber: Int get() = setIndex + 1
    val currentSetsTotal: Int get() = currentEntry?.plan?.sets ?: 0
    val totalSets: Int get() = plan.sumOf { it.plan.sets }
    val canUndo: Boolean
        get() = completed.isNotEmpty() &&
            (phase == WorkoutPhase.PREPARE || phase == WorkoutPhase.WORK ||
                phase == WorkoutPhase.REST || phase == WorkoutPhase.FINISHED)

    val currentWeightKg: Double?
        get() {
            val item = currentItem ?: return null
            if (item.equipment == Equipment.NONE) return null
            return if (currentWeights.containsKey(item.id)) {
                currentWeights[item.id]
            } else {
                item.defaultWeightKg
            }
        }

    val plannedWorkSeconds: Int
        get() = (currentEntry?.plan?.target ?: 0) + workExtraSeconds
}

fun WorkoutSession.remainingSeconds(nowMono: Long): Int? {
    if (phaseDeadlineMono <= 0L) return null
    val remaining = (phaseDeadlineMono - nowMono).coerceAtLeast(0L)
    return ((remaining + 999L) / 1000L).toInt()
}

fun WorkoutSession.elapsedWorkSeconds(nowMono: Long): Int {
    if (workStartedAtMono <= 0L) return 1
    return ((nowMono - workStartedAtMono).coerceAtLeast(0L) / 1000L).toInt().coerceAtLeast(1)
}

