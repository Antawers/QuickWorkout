package com.boycovd.quickworkout.feature.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.MonotonicClock
import com.boycovd.quickworkout.core.domain.WorkoutEngine
import com.boycovd.quickworkout.core.domain.calculator.WorkoutSummary
import com.boycovd.quickworkout.core.domain.calculator.WorkoutSummaryCalculator
import com.boycovd.quickworkout.core.domain.epochDayInt
import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerKind
import com.boycovd.quickworkout.core.model.WorkoutCue
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutSession
import com.boycovd.quickworkout.core.model.elapsedWorkSeconds
import com.boycovd.quickworkout.core.model.remainingSeconds
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

data class WorkoutItemHints(
    val itemId: Long? = null,
    /** Recent saved sets of the current exercise (newest first). */
    val entries: List<TrackerEntry> = emptyList(),
    /** Weights used before for the current exercise. */
    val weights: List<Double> = emptyList(),
)

data class WorkoutUiState(
    val plan: List<WorkoutPlanEntry> = emptyList(),
    val session: WorkoutSession? = null,
    val nowMono: Long = 0L,
    val settings: AppSettings = AppSettings(),
    val hints: WorkoutItemHints = WorkoutItemHints(),
    val summary: WorkoutSummary? = null,
) {
    /** Seconds left in the current countdown (prepare, timed work or rest), or null. */
    val remainingSeconds: Int? get() = session?.remainingSeconds(nowMono)

    /** Elapsed seconds of the current timed set while it is running. */
    val elapsedWorkSeconds: Int get() = session?.elapsedWorkSeconds(nowMono) ?: 0

    val isActive: Boolean get() = session?.isRunning == true
}

sealed interface WorkoutEvent {
    data class Message(val text: String, val isError: Boolean = false) : WorkoutEvent
}

class WorkoutViewModel(
    private val repository: TrackerRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: AppClock,
    private val mono: MonotonicClock,
) : ViewModel() {
    constructor(container: AppContainer) : this(
        repository = container.trackerRepository,
        settingsRepository = container.settingsRepository,
        clock = container.clock,
        mono = container.monotonicClock,
    )

    private val _session = MutableStateFlow<WorkoutSession?>(null)
    private val _nowMono = MutableStateFlow(0L)
    private val _hints = MutableStateFlow(WorkoutItemHints())
    private val _events = MutableSharedFlow<WorkoutEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<WorkoutEvent> = _events.asSharedFlow()
    private val _cues = MutableSharedFlow<WorkoutCue>(extraBufferCapacity = 8)
    val cues: SharedFlow<WorkoutCue> = _cues.asSharedFlow()

    private val mutex = Mutex()
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)
    private var timedTickKey: Triple<Int, Int, Long>? = null
    private var lastTimedTickSecond: Int = Int.MAX_VALUE

    /** Active, non-archived exercises from "Моя тренировка" in plan order. */
    private val planFlow: Flow<List<WorkoutPlanEntry>> = combine(
        repository.observeWorkoutPlan(),
        repository.observeItems(includeArchived = true),
    ) { plan, items ->
        val byId = items.associateBy { it.id }
        plan.mapNotNull { row ->
            val item = byId[row.itemId] ?: return@mapNotNull null
            if (item.kind != TrackerKind.EXERCISE ||
                item.measurement == MeasurementType.DURATION ||
                item.archived
            ) {
                return@mapNotNull null
            }
            WorkoutPlanEntry(row, item)
        }
    }

    val state: StateFlow<WorkoutUiState> = combine(
        planFlow,
        _session,
        _nowMono,
        _hints,
        settingsRepository.observe(),
    ) { plan, session, nowMono, hints, settings ->
        val currentId = session?.currentItem?.id
        WorkoutUiState(
            plan = plan,
            session = session,
            nowMono = nowMono,
            settings = settings,
            hints = if (hints.itemId == currentId) hints else WorkoutItemHints(itemId = currentId),
            summary = if (session?.phase == WorkoutPhase.FINISHED) {
                WorkoutSummaryCalculator.calculate(session)
            } else {
                null
            },
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkoutUiState())

    init {
        viewModelScope.launch {
            _session
                .map { it?.currentItem?.id }
                .distinctUntilChanged()
                .collectLatest { itemId ->
                    if (itemId == null) {
                        _hints.value = WorkoutItemHints()
                        return@collectLatest
                    }
                    val entries = runCatching { repository.recentEntries(itemId, 6) }
                        .getOrDefault(emptyList())
                    val weights = runCatching { repository.recentWeights(itemId) }
                        .getOrDefault(emptyList())
                    _hints.value = WorkoutItemHints(itemId, entries, weights)
                }
        }
        viewModelScope.launch { runTicker() }
    }

    fun startWorkout() {
        launchAction {
            if (_session.value != null) return@launchAction
            val plan = planFlow.first()
            if (plan.isEmpty()) {
                _events.tryEmit(WorkoutEvent.Message("Добавьте упражнения в «Мою тренировку»", isError = true))
                return@launchAction
            }
            val settings = settingsRepository.observe().first()
            val nowMono = mono.now()
            val session = WorkoutEngine.start(
                plan = plan,
                restSeconds = settings.workoutRestSeconds,
                nowMono = nowMono,
                nowWall = clock.nowMillis(),
            ) ?: return@launchAction
            _session.value = session
            _nowMono.value = nowMono
        }
    }

    /** Manual "Готово": amount is required for rep exercises and ignored for timed ones. */
    fun completeSet(amount: Int?) {
        launchAction { completeLocked(amount, useTargetWhenMissing = false) }
    }

    /** Voice "готово [число]": missing number means target reps or early finish for timed. */
    fun completeByVoice(amount: Int?) {
        launchAction { completeLocked(amount, useTargetWhenMissing = true) }
    }

    private suspend fun completeLocked(amount: Int?, useTargetWhenMissing: Boolean) {
        val snapshot = _session.value ?: return
        if (snapshot.phase != WorkoutPhase.WORK) return
        val nowMono = mono.now()
        val nowWall = clock.nowMillis()
        val current = advance(snapshot, nowMono)
        if (current !== snapshot) {
            // The timer hit zero and the set was saved automatically.
            _session.value = current
            _nowMono.value = nowMono
            return
        }
        val entry = current.currentEntry ?: return
        val value = if (entry.isTimed) {
            val remaining = current.remainingSeconds(nowMono) ?: 0
            if (remaining <= 0) {
                current.plannedWorkSeconds
            } else {
                current.elapsedWorkSeconds(nowMono).coerceAtMost(current.plannedWorkSeconds)
            }
        } else if (entry.plan.target > 0 && entry.item.measurement == MeasurementType.CHECK) {
            1
        } else {
            val provided = amount?.takeIf { it > 0 }
            when {
                provided != null -> provided
                useTargetWhenMissing -> entry.plan.target
                else -> return
            }
        }
        if (value <= 0) return
        val entryId = saveEntryOrNull(current, value, nowWall) ?: return
        val next = WorkoutEngine.completeSet(current, value, entryId, nowMono, nowWall)
        _session.value = next
        _nowMono.value = nowMono
    }

    fun skipSet() {
        launchAction {
            val session = _session.value ?: return@launchAction
            if (session.phase != WorkoutPhase.WORK && session.phase != WorkoutPhase.PREPARE) {
                return@launchAction
            }
            val nowMono = mono.now()
            _session.value = WorkoutEngine.skipSet(session, nowMono, clock.nowMillis())
            _nowMono.value = nowMono
        }
    }

    /** Ends the rest countdown immediately and moves to the next set. */
    fun skipRest() {
        launchAction {
            val session = _session.value ?: return@launchAction
            if (session.phase != WorkoutPhase.REST) return@launchAction
            val nowMono = mono.now()
            _session.value = WorkoutEngine.finishRest(session, nowMono)
            _nowMono.value = nowMono
        }
    }

    fun skipExercise() {
        launchAction {
            val session = _session.value ?: return@launchAction
            if (!session.isRunning) return@launchAction
            val nowMono = mono.now()
            _session.value = WorkoutEngine.skipExercise(session, nowMono, clock.nowMillis())
            _nowMono.value = nowMono
        }
    }

    fun adjustTime(deltaSeconds: Int) {
        launchAction {
            val session = _session.value ?: return@launchAction
            val nowMono = mono.now()
            _session.value = WorkoutEngine.adjustTime(session, deltaSeconds, nowMono)
            _nowMono.value = nowMono
        }
    }

    fun finishEarly() {
        launchAction {
            val session = _session.value ?: return@launchAction
            if (!session.isRunning) return@launchAction
            _session.value = WorkoutEngine.finishEarly(session, clock.nowMillis())
        }
    }

    fun undoLast() {
        launchAction {
            val session = _session.value ?: return@launchAction
            if (!session.canUndo) return@launchAction
            val last = session.completed.lastOrNull() ?: return@launchAction
            if (last.entryId > 0L) {
                runCatching { repository.deleteEntry(last.entryId) }
            }
            val nowMono = mono.now()
            _session.value = WorkoutEngine.undoLast(session, nowMono)
            _nowMono.value = nowMono
        }
    }

    /** Sets the current exercise's working weight; null clears it (only for weighted exercises). */
    fun changeWeight(weightKg: Double?) {
        launchAction {
            val session = _session.value ?: return@launchAction
            val item = session.currentItem ?: return@launchAction
            if (item.equipment == Equipment.NONE) return@launchAction
            val normalized = weightKg?.takeIf { it.isFinite() && it > 0.0 }
            if (session.currentWeights.containsKey(item.id) &&
                session.currentWeights[item.id] == normalized
            ) {
                return@launchAction
            }
            _session.value = session.copy(
                currentWeights = session.currentWeights + (item.id to normalized),
            )
        }
    }

    fun resetWorkout() {
        launchAction {
            _session.value = null
            _nowMono.value = 0L
        }
    }

    fun movePlanItem(planId: Long, direction: Int) {
        viewModelScope.launch {
            repository.movePlanItem(planId, direction)
        }
    }

    private suspend fun saveEntryOrNull(
        session: WorkoutSession,
        amount: Int,
        performedAt: Long,
    ): Long? {
        val entry = session.currentEntry ?: return null
        val item = entry.item
        val weight = if (item.equipment == Equipment.NONE) null else session.currentWeightKg
        return runCatching {
            repository.insertEntry(
                TrackerEntry(
                    itemId = item.id,
                    amount = amount.coerceAtLeast(1),
                    performedAt = performedAt,
                    epochDay = clock.today().epochDayInt(),
                    equipment = item.equipment,
                    weightKg = weight,
                ),
            )
        }.onFailure {
            _events.tryEmit(WorkoutEvent.Message("Не удалось сохранить подход", isError = true))
        }.getOrNull()
    }

    /**
     * Applies elapsed deadlines: prepare → work, timed work → auto-save at zero,
     * rest → next ready phase. May suspend to save an entry.
     */
    private suspend fun advance(session: WorkoutSession, nowMono: Long): WorkoutSession {
        var current = session
        while (true) {
            when (current.phase) {
                WorkoutPhase.PREPARE -> {
                    if (nowMono < current.phaseDeadlineMono) return current
                    current = WorkoutEngine.startWork(current, current.phaseDeadlineMono)
                }

                WorkoutPhase.WORK -> {
                    val timed = current.currentEntry?.isTimed == true
                    if (!timed || current.phaseDeadlineMono <= 0L) return current
                    if (nowMono < current.phaseDeadlineMono) return current
                    val amount = current.plannedWorkSeconds
                    val wall = clock.nowMillis()
                    val entryId = saveEntryOrNull(current, amount, wall) ?: return current
                    current = WorkoutEngine.completeSet(
                        session = current,
                        amount = amount,
                        entryId = entryId,
                        nowMono = current.phaseDeadlineMono,
                        nowWall = wall,
                    )
                }

                WorkoutPhase.REST -> {
                    if (nowMono < current.phaseDeadlineMono) return current
                    _cues.tryEmit(WorkoutCue.REST_DONE)
                    current = WorkoutEngine.finishRest(current, current.phaseDeadlineMono)
                }

                else -> return current
            }
        }
    }

    private fun nextWaitMs(session: WorkoutSession, nowMono: Long): Long {
        val deadline = session.phaseDeadlineMono
        if (deadline <= 0L) return 1000L
        val remaining = deadline - nowMono
        if (remaining <= 0L) return 16L
        val toSecondBoundary = remaining % 1000L
        return (if (toSecondBoundary == 0L) 1000L else toSecondBoundary).coerceAtLeast(16L)
    }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            mutex.withLock { block() }
            wakeSignal.trySend(Unit)
        }
    }

    /** Single ticker coroutine: wakes on timeouts and explicit action signals. */
    private suspend fun runTicker() {
        while (currentCoroutineContext().isActive) {
            val waitMs = mutex.withLock { tickOnce() }
            if (waitMs == null) {
                wakeSignal.receiveCatching()
            } else {
                withTimeoutOrNull(waitMs.coerceAtLeast(1L)) {
                    wakeSignal.receiveCatching()
                }
            }
        }
    }

    /** Advances deadlines once under [mutex]; returns null when no active timer needs ticks. */
    private suspend fun tickOnce(): Long? {
        val current = _session.value
        if (current == null || !current.isRunning) return null
        val nowMono = mono.now()
        val advanced = advance(current, nowMono)
        if (advanced !== current) {
            _session.value = advanced
        }
        if (current.phaseDeadlineMono > 0L || advanced.phaseDeadlineMono > 0L) {
            _nowMono.value = nowMono
        }
        emitTimedTicks(advanced, nowMono)
        if (!advanced.isRunning) return null
        return nextWaitMs(advanced, nowMono)
    }

    /** Emits [WorkoutCue.TIMED_TICK] once for each of the last seconds of a timed set or rest. */
    private fun emitTimedTicks(session: WorkoutSession, nowMono: Long) {
        val isTimedWork = session.phase == WorkoutPhase.WORK && session.currentEntry?.isTimed == true
        val isRest = session.phase == WorkoutPhase.REST
        if (!isTimedWork && !isRest) return
        val key = Triple(session.exerciseIndex, session.setIndex, session.phaseDeadlineMono)
        if (key != timedTickKey) {
            timedTickKey = key
            lastTimedTickSecond = Int.MAX_VALUE
        }
        val remaining = session.remainingSeconds(nowMono) ?: return
        // Rest: warn 5 seconds before end. Timed work: last 3 seconds.
        val window = if (isRest) 5 else 3
        if (remaining in 1..window && remaining < lastTimedTickSecond) {
            lastTimedTickSecond = remaining
            _cues.tryEmit(WorkoutCue.TIMED_TICK)
        }
    }
}
