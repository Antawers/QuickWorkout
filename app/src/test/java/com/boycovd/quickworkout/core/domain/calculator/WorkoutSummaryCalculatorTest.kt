package com.boycovd.quickworkout.core.domain.calculator

import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.core.model.WorkoutSession
import com.boycovd.quickworkout.core.model.WorkoutSetResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSummaryCalculatorTest {
    private val kettlebell = TrackerItem(
        id = 1L,
        name = "Махи гирей",
        measurement = MeasurementType.COUNT,
        equipment = Equipment.KETTLEBELL,
        defaultWeightKg = 16.0,
    )
    private val plank = TrackerItem(id = 2L, name = "Планка", measurement = MeasurementType.SECONDS)

    @Test
    fun computesVolumeOnlyForWeightedRepsAndKeepsTimedSeparate() {
        val plan = listOf(
            WorkoutPlanEntry(WorkoutPlanItem(itemId = 1L, sets = 3, target = 15), kettlebell),
            WorkoutPlanEntry(WorkoutPlanItem(itemId = 2L, sets = 2, target = 45), plank),
        )
        val session = WorkoutSession(
            phase = WorkoutPhase.FINISHED,
            plan = plan,
            startedAtMillis = 100_000,
            finishedAtMillis = 400_000,
            completed = listOf(
                WorkoutSetResult(0, 1L, "Махи гирей", 1, 15, MeasurementType.COUNT, "раз", Equipment.KETTLEBELL, 16.0),
                WorkoutSetResult(0, 1L, "Махи гирей", 2, 12, MeasurementType.COUNT, "раз", Equipment.KETTLEBELL, 24.0),
                WorkoutSetResult(1, 2L, "Планка", 1, 45, MeasurementType.SECONDS, "сек"),
            ),
        )

        val summary = WorkoutSummaryCalculator.calculate(session)
        assertEquals(300_000L, summary.durationMillis)
        assertEquals(3, summary.setsCompleted)
        assertEquals(2, summary.exercises.size)
        assertEquals(27, summary.totalReps)
        assertEquals(45, summary.totalSeconds)
        assertEquals(15 * 16.0 + 12 * 24.0, summary.totalVolumeKg, 0.001)
        assertTrue(summary.hasVolume)

        val timed = summary.exercises.first { it.itemId == 2L }
        assertNull(timed.volumeKg)
        assertEquals(2, timed.plannedSets)
        assertEquals(1, timed.setsCompleted)
        assertEquals("02:00", formatDuration(120_000))
        assertEquals("1:01:01", formatDuration(3_661_000))
    }

    @Test
    fun bodyweightExerciseHasNoVolume() {
        val item = TrackerItem(id = 3L, name = "Отжимания")
        val session = WorkoutSession(
            phase = WorkoutPhase.FINISHED,
            plan = listOf(WorkoutPlanEntry(WorkoutPlanItem(itemId = 3L, sets = 2, target = 10), item)),
            startedAtMillis = 0,
            finishedAtMillis = 10_000,
            completed = listOf(
                WorkoutSetResult(0, 3L, "Отжимания", 1, 10, MeasurementType.COUNT, "раз"),
            ),
        )
        val summary = WorkoutSummaryCalculator.calculate(session)
        assertFalse(summary.hasVolume)
        assertNull(summary.exercises.single().volumeKg)
        assertEquals(10, summary.totalReps)
    }
}
