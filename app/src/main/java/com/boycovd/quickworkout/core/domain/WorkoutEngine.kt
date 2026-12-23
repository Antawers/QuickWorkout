package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutSession
import com.boycovd.quickworkout.core.model.WorkoutSetResult

/**
 * Stateless transitions for "Моя тренировка".
 *
 * Times are passed in explicitly:
 * - nowMono is monotonic time used for countdown deadlines;
 * - nowWall is wall-clock time stored with entries.
 */
object WorkoutEngine {
    const val PREPARE_SECONDS = 3
    const val REST_STEP_SECONDS = 15
    const val WORK_STEP_SECONDS = 15

    fun start(
        plan: List<WorkoutPlanEntry>,
        restSeconds: Int,
        nowMono: Long,
        nowWall: Long,
        initialWeights: Map<Long, Double?> = emptyMap(),
    ): WorkoutSession? {
        if (plan.isEmpty()) return null
        val weights = plan.associate { entry ->
            entry.item.id to if (initialWeights.containsKey(entry.item.id)) {
                initialWeights[entry.item.id]
            } else {
                entry.item.defaultWeightKg
            }
        }
        val base = WorkoutSession(
            phase = WorkoutPhase.WORK,
            plan = plan,
            restSeconds = restSeconds.coerceIn(0, 600),
            startedAtMillis = nowWall,
            currentWeights = weights,
        )
        return enterReady(base, 0, 0, nowMono)
    }

    private fun enterReady(
        session: WorkoutSession,
        exerciseIndex: Int,
        setIndex: Int,
        nowMono: Long,
    ): WorkoutSession {
        val entry = session.plan.getOrNull(exerciseIndex)
            ?: return session.copy(
                phase = WorkoutPhase.FINISHED,
                phaseDeadlineMono = 0L,
                workStartedAtMono = 0L,
                workExtraSeconds = 0,
            )
        return if (entry.isTimed) {
            session.copy(
                phase = WorkoutPhase.PREPARE,
                exerciseIndex = exerciseIndex,
                setIndex = setIndex,
                phaseDeadlineMono = nowMono + PREPARE_SECONDS * 1000L,
                workStartedAtMono = 0L,
                workExtraSeconds = 0,
            )
        } else {
            session.copy(
                phase = WorkoutPhase.WORK,
                exerciseIndex = exerciseIndex,
                setIndex = setIndex,
                phaseDeadlineMono = 0L,
                workStartedAtMono = 0L,
                workExtraSeconds = 0,
            )
        }
    }

    /** PREPARE (3 s) → WORK with the timed set deadline. */
    fun startWork(session: WorkoutSession, nowMono: Long): WorkoutSession {
        if (session.phase != WorkoutPhase.PREPARE) return session
        val target = session.currentEntry?.plan?.target ?: return session
        return session.copy(
            phase = WorkoutPhase.WORK,
            phaseDeadlineMono = nowMono + target * 1000L,
            workStartedAtMono = nowMono,
            workExtraSeconds = 0,
        )
    }

    /** WORK → REST before the next set/exercise, or FINISHED after the last set. */
    fun completeSet(
        session: WorkoutSession,
        amount: Int,
        entryId: Long,
        nowMono: Long,
        nowWall: Long,
    ): WorkoutSession {
        if (session.phase != WorkoutPhase.WORK) return session
        val entry = session.currentEntry ?: return session
        val item = entry.item
        val equipment = item.equipment
        val weight = if (equipment == Equipment.NONE) {
            null
        } else if (session.currentWeights.containsKey(item.id)) {
            session.currentWeights[item.id]
        } else {
            item.defaultWeightKg
        }
        val result = WorkoutSetResult(
            planIndex = session.exerciseIndex,
            itemId = item.id,
            itemName = item.name,
            setNumber = session.setIndex + 1,
            amount = amount.coerceAtLeast(1),
            measurement = item.measurement,
            unitLabel = item.unitLabel,
            equipment = equipment,
            weightKg = weight?.takeIf { it > 0.0 },
            entryId = entryId,
            performedAt = nowWall,
        )
        val withResult = session.copy(
            completed = session.completed + result,
            phaseDeadlineMono = 0L,
            workStartedAtMono = 0L,
            workExtraSeconds = 0,
        )
        return proceedAfterSet(withResult, nowMono, nowWall)
    }

    private fun proceedAfterSet(
        session: WorkoutSession,
        nowMono: Long,
        nowWall: Long,
    ): WorkoutSession {
        val entry = session.currentEntry
        if (entry != null && session.setIndex + 1 < entry.plan.sets) {
            return session.copy(
                phase = WorkoutPhase.REST,
                setIndex = session.setIndex + 1,
                phaseDeadlineMono = nowMono + session.restSeconds * 1000L,
            )
        }
        val nextExercise = session.exerciseIndex + 1
        if (nextExercise < session.plan.size) {
            return session.copy(
                phase = WorkoutPhase.REST,
                exerciseIndex = nextExercise,
                setIndex = 0,
                phaseDeadlineMono = nowMono + session.restSeconds * 1000L,
            )
        }
        return session.copy(
            phase = WorkoutPhase.FINISHED,
            phaseDeadlineMono = 0L,
            workStartedAtMono = 0L,
            workExtraSeconds = 0,
            finishedAtMillis = nowWall,
        )
    }

    /** REST → ready phase of the upcoming set (PREPARE for timed, WORK for reps). */
    fun finishRest(session: WorkoutSession, nowMono: Long): WorkoutSession {
        if (session.phase != WorkoutPhase.REST) return session
        return enterReady(session, session.exerciseIndex, session.setIndex, nowMono)
    }

    /** Changes rest (or timed work) deadline by [deltaSeconds]. */
    fun adjustTime(session: WorkoutSession, deltaSeconds: Int, nowMono: Long): WorkoutSession {
        if (deltaSeconds == 0) return session
        return when (session.phase) {
            WorkoutPhase.REST -> session.copy(
                phaseDeadlineMono = maxOf(nowMono, session.phaseDeadlineMono + deltaSeconds * 1000L),
            )

            WorkoutPhase.WORK -> {
                if (session.currentEntry?.isTimed != true) return session
                val newExtra = (session.workExtraSeconds + deltaSeconds).coerceAtLeast(0)
                val applied = newExtra - session.workExtraSeconds
                if (applied == 0) return session
                session.copy(
                    workExtraSeconds = newExtra,
                    phaseDeadlineMono = maxOf(
                        nowMono,
                        session.phaseDeadlineMono + applied * 1000L,
                    ),
                )
            }

            else -> session
        }
    }

    /** Skips the current set without saving an entry. */
    fun skipSet(session: WorkoutSession, nowMono: Long, nowWall: Long): WorkoutSession {
        if (session.phase != WorkoutPhase.WORK && session.phase != WorkoutPhase.PREPARE) {
            return session
        }
        val cleaned = session.copy(
            phaseDeadlineMono = 0L,
            workStartedAtMono = 0L,
            workExtraSeconds = 0,
        )
        return proceedAfterSet(cleaned, nowMono, nowWall)
    }

    /** Skips the rest of the current exercise without saving entries. */
    fun skipExercise(session: WorkoutSession, nowMono: Long, nowWall: Long): WorkoutSession {
        if (!session.isRunning) return session
        val nextExercise = session.exerciseIndex + 1
        if (nextExercise >= session.plan.size) {
            return session.copy(
                phase = WorkoutPhase.FINISHED,
                phaseDeadlineMono = 0L,
                workStartedAtMono = 0L,
                workExtraSeconds = 0,
                finishedAtMillis = nowWall,
            )
        }
        return enterReady(
            session.copy(phaseDeadlineMono = 0L, workStartedAtMono = 0L, workExtraSeconds = 0),
            nextExercise,
            0,
            nowMono,
        )
    }

    /** Ends the workout early; already completed sets stay in [WorkoutSession.completed]. */
    fun finishEarly(session: WorkoutSession, nowWall: Long): WorkoutSession {
        if (session.phase == WorkoutPhase.IDLE || session.phase == WorkoutPhase.FINISHED) return session
        return session.copy(
            phase = WorkoutPhase.FINISHED,
            phaseDeadlineMono = 0L,
            workStartedAtMono = 0L,
            workExtraSeconds = 0,
            finishedAtMillis = nowWall,
        )
    }

    /**
     * Reopens the set of the last completed result. The caller deletes its DB entry.
     * Timed sets restart with the full planned duration.
     */
    fun undoLast(session: WorkoutSession, nowMono: Long): WorkoutSession {
        val last = session.completed.lastOrNull() ?: return session
        val entry = session.plan.getOrNull(last.planIndex) ?: return session
        val base = session.copy(
            completed = session.completed.dropLast(1),
            exerciseIndex = last.planIndex,
            setIndex = last.setNumber - 1,
            phase = WorkoutPhase.WORK,
            finishedAtMillis = 0L,
            workExtraSeconds = 0,
            workStartedAtMono = 0L,
        )
        return if (entry.isTimed) {
            base.copy(
                phaseDeadlineMono = nowMono + entry.plan.target * 1000L,
                workStartedAtMono = nowMono,
            )
        } else {
            base.copy(phaseDeadlineMono = 0L)
        }
    }
}
