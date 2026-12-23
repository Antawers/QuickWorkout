package com.boycovd.quickworkout.data.repository

import androidx.room.withTransaction
import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.ExportRow
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerSnapshot
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.data.db.AppDatabase
import com.boycovd.quickworkout.data.db.ItemGoalEntity
import com.boycovd.quickworkout.data.db.Mappers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class TrackerRepositoryImpl(
    private val database: AppDatabase,
    private val clock: AppClock,
) : TrackerRepository {
    private val trackerDao = database.trackerDao()
    private val entryDao = database.entryDao()

    override fun observeItems(includeArchived: Boolean): Flow<List<TrackerItem>> {
        val source = if (includeArchived) trackerDao.observeAll() else trackerDao.observeByArchived(false)
        return source.map { entities ->
            val year = clock.today().year
            entities.map { entity ->
                Mappers.item(entity, Mappers.goal(trackerDao.goal(entity.id, year)))
            }
        }
    }

    override suspend fun item(id: Long): TrackerItem? {
        val entity = trackerDao.item(id) ?: return null
        return Mappers.item(entity, Mappers.goal(trackerDao.goal(id, clock.today().year)))
    }

    override suspend fun countItems(): Int = trackerDao.count()

    override suspend fun add(item: TrackerItem): Long {
        val order = if (item.sortOrder >= 0) item.sortOrder else trackerDao.nextSortOrder() + 1
        val copy = item.copy(
            sortOrder = order,
            createdAt = if (item.createdAt == 0L) clock.nowMillis() else item.createdAt,
        )
        val id = trackerDao.insert(Mappers.itemEntity(copy))
        setGoal(id, clock.today().year, item.goal)
        return id
    }

    override suspend fun update(item: TrackerItem) {
        trackerDao.update(Mappers.itemEntity(item))
        setGoal(item.id, clock.today().year, item.goal)
    }

    override suspend fun setArchived(id: Long, archived: Boolean) = trackerDao.setArchived(id, archived)

    override suspend fun delete(id: Long) {
        database.withTransaction {
            trackerDao.deleteEntriesOfItem(id)
            trackerDao.deleteGoalsOfItem(id)
            trackerDao.deletePlanOfItem(id)
            trackerDao.delete(id)
        }
    }

    override suspend fun setGoal(itemId: Long, year: Int, goal: Goal) {
        trackerDao.clearGoal(itemId, year)
        // A placeholder NONE row stops the "latest previous year" fallback, so clearing
        // a goal cannot resurrect last year's target.
        val entity = Mappers.goalEntity(itemId, year, goal)
            ?: ItemGoalEntity(itemId, year, GoalPeriod.NONE.name, 0)
        trackerDao.upsertGoal(entity)
    }

    override suspend fun goal(itemId: Long, year: Int): Goal =
        Mappers.goal(trackerDao.goal(itemId, year))

    override fun observeEntries(itemId: Long): Flow<List<TrackerEntry>> =
        entryDao.observeEntries(itemId).map { list -> list.map(Mappers::entry) }

    override fun observeEntriesSince(fromEpochDay: Int): Flow<List<TrackerEntry>> =
        entryDao.observeEntriesSince(fromEpochDay).map { list -> list.map(Mappers::entry) }

    override suspend fun checkedToday(itemId: Long, epochDay: Int): TrackerEntry? =
        entryDao.checkedToday(itemId, epochDay)?.let(Mappers::entry)

    override suspend fun insertEntry(entry: TrackerEntry): Long =
        entryDao.insert(Mappers.entryEntity(entry))

    override suspend fun updateEntry(entry: TrackerEntry) =
        entryDao.update(Mappers.entryEntity(entry))

    override suspend fun deleteEntry(id: Long) = entryDao.delete(id)

    override fun observeExportRows(): Flow<List<ExportRow>> =
        entryDao.observeExportRows().map { list -> list.map(Mappers::exportRow) }

    override suspend fun recentEntries(itemId: Long, limit: Int): List<TrackerEntry> =
        entryDao.recentEntries(itemId, limit).map(Mappers::entry)

    override suspend fun recentWeights(itemId: Long): List<Double> =
        entryDao.recentWeights(itemId).mapNotNull(Mappers::weight)

    override fun observeWorkoutPlan(): Flow<List<WorkoutPlanItem>> =
        trackerDao.observePlan().map { list -> list.map(Mappers::planItem) }

    override suspend fun workoutPlan(): List<WorkoutPlanItem> =
        trackerDao.allPlan().map(Mappers::planItem)

    override suspend fun savePlanItem(planItem: WorkoutPlanItem): Long {
        val normalized = planItem.copy(
            sets = planItem.sets.coerceAtLeast(1),
            target = planItem.target.coerceAtLeast(1),
        )
        return database.withTransaction {
            if (normalized.id == 0L) {
                val existing = trackerDao.allPlan().firstOrNull { it.itemId == normalized.itemId }
                if (existing != null) {
                    trackerDao.updatePlan(
                        Mappers.planItemEntity(
                            normalized.copy(id = existing.id, sortOrder = existing.sortOrder),
                        ),
                    )
                    existing.id
                } else {
                    val order = trackerDao.nextPlanSortOrder() + 1
                    trackerDao.insertPlan(
                        Mappers.planItemEntity(normalized.copy(id = 0L, sortOrder = order)),
                    )
                }
            } else {
                trackerDao.updatePlan(Mappers.planItemEntity(normalized))
                normalized.id
            }
        }
    }

    override suspend fun deletePlanItem(id: Long) = trackerDao.deletePlan(id)

    override suspend fun movePlanItem(id: Long, direction: Int) {
        if (direction == 0) return
        database.withTransaction {
            val current = trackerDao.allPlan().toMutableList()
            val index = current.indexOfFirst { it.id == id }
            val target = index + direction
            if (index !in current.indices || target !in current.indices) return@withTransaction
            val moved = current.removeAt(index)
            current.add(target, moved)
            current.forEachIndexed { order, entity ->
                trackerDao.updatePlan(entity.copy(sortOrder = order))
            }
        }
    }

    suspend fun allItems(): List<TrackerItem> = observeItems(includeArchived = true).first()

    override suspend fun snapshot(): TrackerSnapshot = database.withTransaction {
        TrackerSnapshot(
            items = trackerDao.allItems().map(Mappers::backupItem),
            goals = trackerDao.allGoals().map(Mappers::backupGoal),
            entries = entryDao.allEntries().map(Mappers::backupEntry),
            plan = trackerDao.allPlan().map(Mappers::planItem),
        )
    }

    override suspend fun restore(snapshot: TrackerSnapshot) = database.withTransaction {
        entryDao.clear()
        trackerDao.clearGoals()
        trackerDao.clearPlan()
        trackerDao.clearItems()
        trackerDao.insertAll(snapshot.items.map(Mappers::backupItemEntity))
        trackerDao.insertGoals(snapshot.goals.map(Mappers::backupGoalEntity))
        entryDao.insertAll(snapshot.entries.map(Mappers::backupEntryEntity))
        val itemIds = snapshot.items.map { it.id }.toSet()
        trackerDao.insertPlanAll(
            snapshot.plan
                .filter { it.itemId in itemIds }
                .map(Mappers::planItemEntity),
        )
    }
}
