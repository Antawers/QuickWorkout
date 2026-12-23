package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.domain.repository.SettingsRepository
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.domain.usecase.AddEntryUseCase
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.ExportRow
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerSnapshot
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VoiceCommandCoordinatorTest {
    private val clock = FixedClock(LocalDate.of(2026, 12, 22))

    @Test
    fun savesEntryFromTriggerPhrase() = runTest {
        val repo = FakeTrackerRepository()
        val settings = MutableStateFlow(AppSettings())
        val coordinator = VoiceCommandCoordinator(
            object : SettingsRepository {
                override fun observe(): Flow<AppSettings> = settings
                override suspend fun update(transform: (AppSettings) -> AppSettings) { settings.value = transform(settings.value) }
                override suspend fun replace(value: AppSettings) { settings.value = value }
            },
            repo,
            AddEntryUseCase(repo, clock, UndoManager(repo)),
            kotlinx.coroutines.flow.MutableSharedFlow(),
        )

        val result = coordinator.process("запиши отжимания тридцать")
        assertTrue(result.canUndo)
        assertEquals("Отжимания: +30", result.message)
        assertEquals(30, repo.entries.single().amount)
        assertEquals(1L, repo.entries.single().itemId)
    }

    @Test
    fun savesEntryWithoutTrigger() = runTest {
        val repo = FakeTrackerRepository()
        val settings = AppSettings()
        val coordinator = VoiceCommandCoordinator(
            object : SettingsRepository {
                override fun observe(): Flow<AppSettings> = flowOf(settings)
                override suspend fun update(transform: (AppSettings) -> AppSettings) = Unit
                override suspend fun replace(value: AppSettings) = Unit
            },
            repo,
            AddEntryUseCase(repo, clock, UndoManager(repo)),
            kotlinx.coroutines.flow.MutableSharedFlow(),
        )

        val result = coordinator.process("подтягивания 15")
        assertFalse(result.isError)
        assertEquals(2L, repo.entries.single().itemId)
        assertEquals(15, repo.entries.single().amount)
    }

    private class FakeTrackerRepository : TrackerRepository {
        val items = listOf(
            TrackerItem(id = 1L, name = "Отжимания"),
            TrackerItem(id = 2L, name = "Подтягивания"),
        )
        val entries = mutableListOf<TrackerEntry>()
        private var nextId = 1L

        override fun observeItems(includeArchived: Boolean): Flow<List<TrackerItem>> = flowOf(items)
        override suspend fun item(id: Long): TrackerItem? = items.firstOrNull { it.id == id }
        override suspend fun countItems(): Int = items.size
        override suspend fun add(item: TrackerItem): Long = error("unused")
        override suspend fun update(item: TrackerItem) = Unit
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun setGoal(itemId: Long, year: Int, goal: Goal) = Unit
        override suspend fun goal(itemId: Long, year: Int): Goal = Goal()
        override fun observeEntries(itemId: Long): Flow<List<TrackerEntry>> = flowOf(entries.filter { it.itemId == itemId })
        override fun observeEntriesSince(fromEpochDay: Int): Flow<List<TrackerEntry>> = flowOf(entries)
        override suspend fun checkedToday(itemId: Long, epochDay: Int): TrackerEntry? = null
        override suspend fun insertEntry(entry: TrackerEntry): Long {
            val id = nextId++
            entries.add(entry.copy(id = id))
            return id
        }
        override suspend fun updateEntry(entry: TrackerEntry) = Unit
        override suspend fun deleteEntry(id: Long) { entries.removeAll { it.id == id } }
        override fun observeExportRows(): Flow<List<ExportRow>> = flowOf(emptyList())
        override suspend fun recentEntries(itemId: Long, limit: Int): List<TrackerEntry> =
            entries.filter { it.itemId == itemId }.sortedByDescending { it.performedAt }.take(limit)
        override suspend fun recentWeights(itemId: Long): List<Double> = emptyList()
        override fun observeWorkoutPlan(): Flow<List<WorkoutPlanItem>> = flowOf(emptyList())
        override suspend fun workoutPlan(): List<WorkoutPlanItem> = emptyList()
        override suspend fun savePlanItem(planItem: WorkoutPlanItem): Long = 0L
        override suspend fun deletePlanItem(id: Long) = Unit
        override suspend fun movePlanItem(id: Long, direction: Int) = Unit
        override suspend fun snapshot(): TrackerSnapshot = TrackerSnapshot(
            items = items.map {
                com.boycovd.quickworkout.core.model.BackupItem(
                    id = it.id,
                    name = it.name,
                    kind = it.kind,
                    measurement = it.measurement,
                    unitLabel = it.unitLabel,
                    quickAddAmount = it.quickAddAmount,
                    archived = it.archived,
                    sortOrder = it.sortOrder,
                    accentColor = it.accentColor,
                    createdAt = it.createdAt,
                )
            },
            entries = entries.map {
                com.boycovd.quickworkout.core.model.BackupEntry(
                    id = it.id,
                    itemId = it.itemId,
                    amount = it.amount,
                    performedAt = it.performedAt,
                    epochDay = it.epochDay,
                )
            },
        )
        override suspend fun restore(snapshot: TrackerSnapshot) = Unit
    }
}
