package com.boycovd.quickworkout.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackerDao {
    @Query("SELECT * FROM tracker_items WHERE archived = :archived ORDER BY sortOrder, id")
    fun observeByArchived(archived: Boolean): Flow<List<TrackerItemEntity>>

    @Query("SELECT * FROM tracker_items ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<TrackerItemEntity>>

    @Query("SELECT * FROM tracker_items WHERE id = :id")
    suspend fun item(id: Long): TrackerItemEntity?

    @Query("SELECT COUNT(*) FROM tracker_items")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM tracker_items")
    suspend fun nextSortOrder(): Int

    @Insert
    suspend fun insert(item: TrackerItemEntity): Long

    @Update
    suspend fun update(item: TrackerItemEntity)

    @Query("UPDATE tracker_items SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM tracker_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM entries WHERE itemId = :itemId")
    suspend fun deleteEntriesOfItem(itemId: Long)

    @Query("DELETE FROM item_goals WHERE itemId = :itemId")
    suspend fun deleteGoalsOfItem(itemId: Long)

    @Query("DELETE FROM workout_plan_items WHERE itemId = :itemId")
    suspend fun deletePlanOfItem(itemId: Long)

    @Query("SELECT * FROM workout_plan_items ORDER BY sortOrder, id")
    fun observePlan(): Flow<List<WorkoutPlanItemEntity>>

    @Query("SELECT * FROM workout_plan_items ORDER BY sortOrder, id")
    suspend fun allPlan(): List<WorkoutPlanItemEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM workout_plan_items")
    suspend fun nextPlanSortOrder(): Int

    @Insert
    suspend fun insertPlan(item: WorkoutPlanItemEntity): Long

    @Update
    suspend fun updatePlan(item: WorkoutPlanItemEntity)

    @Query("DELETE FROM workout_plan_items WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlanAll(items: List<WorkoutPlanItemEntity>)

    @Query("DELETE FROM workout_plan_items")
    suspend fun clearPlan()

    @Query(
        "SELECT * FROM item_goals WHERE itemId = :itemId AND year <= :year " +
            "ORDER BY year DESC LIMIT 1",
    )
    suspend fun goal(itemId: Long, year: Int): ItemGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: ItemGoalEntity)

    @Query("DELETE FROM item_goals WHERE itemId = :itemId AND year = :year")
    suspend fun clearGoal(itemId: Long, year: Int)

    @Query("SELECT * FROM tracker_items ORDER BY sortOrder, id")
    suspend fun allItems(): List<TrackerItemEntity>

    @Query("SELECT * FROM item_goals ORDER BY itemId, year")
    suspend fun allGoals(): List<ItemGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TrackerItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<ItemGoalEntity>)

    @Query("DELETE FROM tracker_items")
    suspend fun clearItems()

    @Query("DELETE FROM item_goals")
    suspend fun clearGoals()
}

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE itemId = :itemId ORDER BY performedAt")
    fun observeEntries(itemId: Long): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE epochDay >= :fromEpochDay ORDER BY performedAt")
    fun observeEntriesSince(fromEpochDay: Int): Flow<List<EntryEntity>>

    @Query(
        "SELECT * FROM entries WHERE itemId = :itemId AND epochDay = :epochDay " +
            "ORDER BY performedAt DESC LIMIT 1",
    )
    suspend fun checkedToday(itemId: Long, epochDay: Int): EntryEntity?

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM entries WHERE itemId = :itemId ORDER BY performedAt DESC, id DESC LIMIT :limit")
    suspend fun recentEntries(itemId: Long, limit: Int): List<EntryEntity>

    @Query(
        "SELECT weightKg FROM entries WHERE itemId = :itemId AND weightKg IS NOT NULL " +
            "GROUP BY weightKg ORDER BY MAX(performedAt) DESC LIMIT 12",
    )
    suspend fun recentWeights(itemId: Long): List<Double>

    @Query(
        "SELECT i.name AS itemName, e.amount AS amount, " +
            "e.performedAt AS performedAt, e.epochDay AS epochDay, " +
            "e.equipment AS equipment, e.weightKg AS weightKg " +
            "FROM entries e JOIN tracker_items i ON i.id = e.itemId ORDER BY e.performedAt",
    )
    fun observeExportRows(): Flow<List<ExportRowEntity>>

    @Query("SELECT * FROM entries ORDER BY id")
    suspend fun allEntries(): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)

    @Query("DELETE FROM entries")
    suspend fun clear()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weight_entries ORDER BY epochDay")
    fun observeAll(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries ORDER BY epochDay")
    suspend fun all(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WeightEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WeightEntryEntity>)

    @Query("DELETE FROM weight_entries WHERE epochDay = :epochDay AND id != :id")
    suspend fun deleteOtherForDay(epochDay: Int, id: Long)

    @Query("DELETE FROM weight_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM weight_entries")
    suspend fun clear()
}
