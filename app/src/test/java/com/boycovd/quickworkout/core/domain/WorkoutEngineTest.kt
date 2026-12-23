package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.core.model.elapsedWorkSeconds
import com.boycovd.quickworkout.core.model.remainingSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {
    private val pushups = TrackerItem(id = 1L, name = "Отжимания", measurement = MeasurementType.COUNT)
    private val squats = TrackerItem(
        id = 2L,
        name = "Приседания с гирей",
        measurement = MeasurementType.COUNT,
        equipment = Equipment.KETTLEBELL,
        defaultWeightKg = 16.0,
    )
    private val plank = TrackerItem(id = 3L, name = "Планка", measurement = MeasurementType.SECONDS)

    private fun entry(item: TrackerItem, sets: Int = 2, target: Int = 10) =
        WorkoutPlanEntry(WorkoutPlanItem(itemId = item.id, sets = sets, target = target), item)

    @Test
    fun repsWorkoutGoesThroughRestToFinish() {
        val plan = listOf(entry(pushups, sets = 2, target = 10), entry(squats, sets = 1, target = 8))
        val start = WorkoutEngine.start(plan, restSeconds = 60, nowMono = 1_000, nowWall = 100_000)
        assertNotNull(start)
        var session = start!!
        assertEquals(WorkoutPhase.WORK, session.phase)
        assertEquals(1, session.currentSetNumber)
        assertNull(session.remainingSeconds(1_000))

        session = WorkoutEngine.completeSet(session, 10, entryId = 11, nowMono = 2_000, nowWall = 101_000)
        assertEquals(WorkoutPhase.REST, session.phase)
        assertEquals(0, session.exerciseIndex)
        assertEquals(1, session.setIndex)
        assertEquals(60, session.remainingSeconds(2_000))
        assertEquals(11, session.completed.single().entryId)

        session = WorkoutEngine.finishRest(session, nowMono = 62_000)
        assertEquals(WorkoutPhase.WORK, session.phase)
        assertEquals(2, session.currentSetNumber)
        assertNull(session.currentWeightKg)

        session = WorkoutEngine.completeSet(session, 12, entryId = 12, nowMono = 63_000, nowWall = 162_000)
        assertEquals(WorkoutPhase.REST, session.phase)
        assertEquals(1, session.exerciseIndex)
        assertEquals(0, session.setIndex)

        session = WorkoutEngine.finishRest(session, nowMono = 123_000)
        assertEquals(WorkoutPhase.WORK, session.phase)
        assertEquals("Приседания с гирей", session.currentItem?.name)
        assertEquals(16.0, session.currentWeightKg)

        session = WorkoutEngine.completeSet(session, 8, entryId = 13, nowMono = 124_000, nowWall = 223_000)
        assertEquals(WorkoutPhase.FINISHED, session.phase)
        assertEquals(223_000, session.finishedAtMillis)
        assertEquals(3, session.completed.size)
        assertEquals(16.0, session.completed.last().weightKg)
        assertEquals(Equipment.KETTLEBELL, session.completed.last().equipment)
    }

    @Test
    fun timedExercisePreparesForThreeSecondsAndExtendsWork() {
        val plan = listOf(entry(plank, sets = 2, target = 45))
        var session = WorkoutEngine.start(plan, restSeconds = 30, nowMono = 0, nowWall = 1_000)!!
        assertEquals(WorkoutPhase.PREPARE, session.phase)
        assertEquals(3, session.remainingSeconds(0))

        session = WorkoutEngine.startWork(session, nowMono = 3_000)
        assertEquals(WorkoutPhase.WORK, session.phase)
        assertEquals(45, session.remainingSeconds(3_000))

        session = WorkoutEngine.adjustTime(session, WorkoutEngine.WORK_STEP_SECONDS, nowMono = 10_000)
        assertEquals(15, session.workExtraSeconds)
        assertEquals(53, session.remainingSeconds(10_000))

        session = WorkoutEngine.adjustTime(session, -WorkoutEngine.WORK_STEP_SECONDS, nowMono = 11_000)
        assertEquals(0, session.workExtraSeconds)
        assertEquals(37, session.remainingSeconds(11_000))
        assertEquals(8, session.elapsedWorkSeconds(11_000))
    }

    @Test
    fun undoLastRestoresSetAndRemovesResult() {
        val plan = listOf(entry(plank, sets = 2, target = 45))
        var session = WorkoutEngine.start(plan, restSeconds = 30, nowMono = 0, nowWall = 1_000)!!
        session = WorkoutEngine.startWork(session, 3_000)
        session = WorkoutEngine.completeSet(session, 45, entryId = 7, nowMono = 48_000, nowWall = 49_000)
        assertEquals(WorkoutPhase.REST, session.phase)
        assertTrue(session.canUndo)

        session = WorkoutEngine.undoLast(session, nowMono = 50_000)
        assertEquals(WorkoutPhase.WORK, session.phase)
        assertEquals(0, session.setIndex)
        assertTrue(session.completed.isEmpty())
        assertEquals(45, session.remainingSeconds(50_000))
        assertNull(session.phaseDeadlineMono.takeIf { it <= 0L })
    }

    @Test
    fun skipSetAndSkipExerciseMoveForwardWithoutResults() {
        val plan = listOf(entry(pushups, sets = 2, target = 10), entry(plank, sets = 1, target = 30))
        var session = WorkoutEngine.start(plan, restSeconds = 20, nowMono = 0, nowWall = 100)!!
        session = WorkoutEngine.skipSet(session, nowMono = 1_000, nowWall = 1_100)
        assertEquals(WorkoutPhase.REST, session.phase)
        assertEquals(2, session.currentSetNumber)
        assertTrue(session.completed.isEmpty())

        session = WorkoutEngine.skipExercise(session, nowMono = 2_000, nowWall = 2_100)
        assertEquals(WorkoutPhase.PREPARE, session.phase)
        assertEquals(1, session.exerciseIndex)
        assertEquals(0, session.setIndex)
    }

    @Test
    fun adjustRestRespectsFloorAndFinishEarlyKeepsResults() {
        val plan = listOf(entry(pushups, sets = 2, target = 10))
        var session = WorkoutEngine.start(plan, restSeconds = 10, nowMono = 0, nowWall = 100)!!
        session = WorkoutEngine.completeSet(session, 10, entryId = 1, nowMono = 5_000, nowWall = 5_100)
        assertEquals(10, session.remainingSeconds(5_000))
        session = WorkoutEngine.adjustTime(session, 15, nowMono = 5_000)
        assertEquals(25, session.remainingSeconds(5_000))
        session = WorkoutEngine.adjustTime(session, -15, nowMono = 5_000)
        assertEquals(10, session.remainingSeconds(5_000))
        session = WorkoutEngine.adjustTime(session, -60, nowMono = 5_000)
        assertEquals(0, session.remainingSeconds(5_000))

        session = WorkoutEngine.finishRest(session, nowMono = 5_000)
        assertEquals(WorkoutPhase.WORK, session.phase)
        session = WorkoutEngine.finishEarly(session, nowWall = 9_000)
        assertEquals(WorkoutPhase.FINISHED, session.phase)
        assertEquals(1, session.completed.size)
    }
}
