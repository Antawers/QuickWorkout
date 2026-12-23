package com.boycovd.quickworkout.feature.workout

import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.MonotonicClock
import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.ExportRow
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerSnapshot
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val pushups = TrackerItem(id = 1L, name = "Отжимания", measurement = MeasurementType.COUNT)
    private val kettlebellSwings = TrackerItem(
        id = 2L,
        name = "Махи гирей",
        measurement = MeasurementType.COUNT,
        equipment = Equipment.KETTLEBELL,
        defaultWeightKg = 16.0,
    )
    private val plank = TrackerItem(id = 3L, name = "Планка", measurement = MeasurementType.SECONDS)

    private fun TestCoroutineScheduler.appClock() = object : AppClock {
        private val today = LocalDate.of(2026, 12, 23)
        override fun today(): LocalDate = today
        override fun nowMillis(): Long = 10_000_000L + currentTime
        override fun observeToday(): Flow<LocalDate> = flowOf(today)
    }

    private fun TestCoroutineScheduler.monoClock() = object : MonotonicClock {
        override fun now(): Long = currentTime
    }

    @Test
    fun repsWorkoutSavesSetsRestAndSummary() = runTest {
        val repo = FakeTrackerRepository().apply {
            itemsFlow.value = listOf(pushups, kettlebellSwings)
            planFlow.value = listOf(
                WorkoutPlanItem(id = 10L, itemId = 1L, sets = 2, target = 10, sortOrder = 0),
                WorkoutPlanItem(id = 11L, itemId = 2L, sets = 1, target = 8, sortOrder = 1),
            )
        }
        val settings = FakeSettingsRepository(
            AppSettings(workoutModeEnabled = true, workoutRestSeconds = 30),
        )
        val vm = WorkoutViewModel(repo, settings, testScheduler.appClock(), testScheduler.monoClock())
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect {}
        }
        runCurrent()

        vm.startWorkout()
        runCurrent()
        var session = vm.state.value.session
        assertEquals(WorkoutPhase.WORK, session?.phase)
        assertEquals("Отжимания", session?.currentItem?.name)

        vm.completeSet(10)
        runCurrent()
        assertEquals(WorkoutPhase.REST, vm.state.value.session?.phase)
        assertEquals(1, repo.entries.size)
        assertEquals(10, repo.entries.single().amount)
        assertEquals(Equipment.NONE, repo.entries.single().equipment)
        assertNull(repo.entries.single().weightKg)
        assertEquals(30, vm.state.value.remainingSeconds)

        advanceTimeBy(30_000)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.WORK, session?.phase)
        assertEquals(1, session?.setIndex)
        assertEquals(0, session?.exerciseIndex)

        vm.completeSet(12)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.REST, session?.phase)
        assertEquals(1, session?.exerciseIndex)
        assertEquals(2, repo.entries.size)

        // Change weight while resting before the weighted exercise.
        vm.changeWeight(24.0)
        runCurrent()
        assertEquals(24.0, vm.state.value.session?.currentWeightKg)

        advanceTimeBy(30_000)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.WORK, session?.phase)
        assertEquals("Махи гирей", session?.currentItem?.name)
        assertEquals(24.0, session?.currentWeightKg)

        vm.completeSet(8)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.FINISHED, session?.phase)
        val lastEntry = repo.entries.last()
        assertEquals(8, lastEntry.amount)
        assertEquals(Equipment.KETTLEBELL, lastEntry.equipment)
        assertEquals(24.0, lastEntry.weightKg)
        val summary = vm.state.value.summary
        assertEquals(3, summary?.setsCompleted)
        assertEquals(192.0, summary?.totalVolumeKg ?: 0.0, 0.001)
        assertTrue(summary?.hasVolume == true)

        vm.undoLast()
        runCurrent()
        assertEquals(2, repo.entries.size)
        assertEquals(WorkoutPhase.WORK, vm.state.value.session?.phase)
        assertNull(vm.state.value.summary)

        vm.finishEarly()
        runCurrent()
        assertEquals(WorkoutPhase.FINISHED, vm.state.value.session?.phase)
        assertEquals(2, vm.state.value.summary?.setsCompleted)

        vm.resetWorkout()
        runCurrent()
        assertNull(vm.state.value.session)
        collector.cancel()
    }

    @Test
    fun timedWorkoutPreparesAutoSavesAtZeroAndSupportsEarlyFinish() = runTest {
        val repo = FakeTrackerRepository().apply {
            itemsFlow.value = listOf(plank)
            planFlow.value = listOf(
                WorkoutPlanItem(id = 20L, itemId = 3L, sets = 2, target = 45, sortOrder = 0),
            )
        }
        val settings = FakeSettingsRepository(
            AppSettings(workoutModeEnabled = true, workoutRestSeconds = 20),
        )
        val vm = WorkoutViewModel(repo, settings, testScheduler.appClock(), testScheduler.monoClock())
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect {}
        }
        runCurrent()

        vm.startWorkout()
        runCurrent()
        var session = vm.state.value.session
        assertEquals(WorkoutPhase.PREPARE, session?.phase)
        assertEquals(3, vm.state.value.remainingSeconds)
        assertTrue(repo.entries.isEmpty())

        advanceTimeBy(3_000)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.WORK, session?.phase)
        assertEquals(45, vm.state.value.remainingSeconds)

        vm.adjustTime(15)
        runCurrent()
        assertEquals(15, vm.state.value.session?.workExtraSeconds)
        assertEquals(60, vm.state.value.remainingSeconds)

        vm.adjustTime(-15)
        runCurrent()
        assertEquals(0, vm.state.value.session?.workExtraSeconds)
        assertEquals(45, vm.state.value.remainingSeconds)

        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(25, vm.state.value.remainingSeconds)

        // Early finish stores actual elapsed seconds (20) instead of the target.
        vm.completeSet(null)
        runCurrent()
        assertEquals(WorkoutPhase.REST, vm.state.value.session?.phase)
        assertEquals(1, repo.entries.size)
        assertEquals(20, repo.entries.single().amount)

        // Rest 20 s → prepare 3 s → second set runs to zero and auto-saves 45 s.
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(WorkoutPhase.PREPARE, vm.state.value.session?.phase)
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(WorkoutPhase.WORK, vm.state.value.session?.phase)
        advanceTimeBy(45_000)
        runCurrent()
        session = vm.state.value.session
        assertEquals(WorkoutPhase.FINISHED, session?.phase)
        assertEquals(2, repo.entries.size)
        assertEquals(45, repo.entries.last().amount)
        val summary = vm.state.value.summary
        assertEquals(2, summary?.setsCompleted)
        assertEquals(65, summary?.totalSeconds)
        assertFalse(summary?.hasVolume == true)
        assertNull(summary?.exercises?.single()?.volumeKg)
        collector.cancel()
    }

    @Test
    fun skipSetAndFinishEarlyKeepCompletedResults() = runTest {
        val repo = FakeTrackerRepository().apply {
            itemsFlow.value = listOf(pushups)
            planFlow.value = listOf(
                WorkoutPlanItem(id = 30L, itemId = 1L, sets = 2, target = 10, sortOrder = 0),
            )
        }
        val settings = FakeSettingsRepository(AppSettings(workoutRestSeconds = 60))
        val vm = WorkoutViewModel(repo, settings, testScheduler.appClock(), testScheduler.monoClock())
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect {}
        }
        runCurrent()

        vm.startWorkout()
        runCurrent()
        vm.skipSet()
        runCurrent()
        assertEquals(WorkoutPhase.REST, vm.state.value.session?.phase)
        assertTrue(repo.entries.isEmpty())

        vm.skipRest()
        runCurrent()
        assertEquals(WorkoutPhase.WORK, vm.state.value.session?.phase)
        assertEquals(1, vm.state.value.session?.setIndex)

        vm.completeByVoice(null)
        runCurrent()
        assertEquals(WorkoutPhase.FINISHED, vm.state.value.session?.phase)
        assertEquals(1, repo.entries.size)
        assertEquals(10, repo.entries.single().amount)
        collector.cancel()
    }

    private class FakeSettingsRepository(initial: AppSettings) : SettingsRepository {
        private val flow = MutableStateFlow(initial)
        override fun observe(): Flow<AppSettings> = flow
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            flow.value = transform(flow.value)
        }

        override suspend fun replace(settings: AppSettings) {
            flow.value = settings
        }
    }

    private class FakeTrackerRepository : TrackerRepository {
        val itemsFlow = MutableStateFlow<List<TrackerItem>>(emptyList())
        val planFlow = MutableStateFlow<List<WorkoutPlanItem>>(emptyList())
        val entries = mutableListOf<TrackerEntry>()
        private var nextId = 1L

        override fun observeItems(includeArchived: Boolean): Flow<List<TrackerItem>> = itemsFlow
        override suspend fun item(id: Long): TrackerItem? = itemsFlow.value.firstOrNull { it.id == id }
        override suspend fun countItems(): Int = itemsFlow.value.size
        override suspend fun add(item: TrackerItem): Long = 0L
        override suspend fun update(item: TrackerItem) = Unit
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun setGoal(itemId: Long, year: Int, goal: Goal) = Unit
        override suspend fun goal(itemId: Long, year: Int): Goal = Goal()
        override fun observeEntries(itemId: Long): Flow<List<TrackerEntry>> =
            flowOf(entries.filter { it.itemId == itemId })

        override fun observeEntriesSince(fromEpochDay: Int): Flow<List<TrackerEntry>> = flowOf(emptyList())
        override suspend fun checkedToday(itemId: Long, epochDay: Int): TrackerEntry? = null
        override suspend fun insertEntry(entry: TrackerEntry): Long {
            val id = nextId++
            entries += entry.copy(id = id)
            return id
        }

        override suspend fun updateEntry(entry: TrackerEntry) = Unit
        override suspend fun deleteEntry(id: Long) {
            entries.removeAll { it.id == id }
        }

        override fun observeExportRows(): Flow<List<ExportRow>> = flowOf(emptyList())
        override suspend fun recentEntries(itemId: Long, limit: Int): List<TrackerEntry> =
            entries.filter { it.itemId == itemId }.sortedByDescending { it.performedAt }.take(limit)

        override suspend fun recentWeights(itemId: Long): List<Double> =
            entries.filter { it.itemId == itemId && it.weightKg != null }
                .mapNotNull { it.weightKg }
                .distinct()

        override fun observeWorkoutPlan(): Flow<List<WorkoutPlanItem>> = planFlow
        override suspend fun workoutPlan(): List<WorkoutPlanItem> = planFlow.value
        override suspend fun savePlanItem(planItem: WorkoutPlanItem): Long = 0L
        override suspend fun deletePlanItem(id: Long) = Unit
        override suspend fun movePlanItem(id: Long, direction: Int) = Unit
        override suspend fun snapshot(): TrackerSnapshot = TrackerSnapshot()
        override suspend fun restore(snapshot: TrackerSnapshot) = Unit
    }
}
