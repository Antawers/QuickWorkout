package com.boycovd.quickworkout.core.domain.repository

import android.net.Uri
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.BackupRestoreResult
import com.boycovd.quickworkout.core.model.ExportRow
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerSnapshot
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import kotlinx.coroutines.flow.Flow

interface TrackerRepository {
    fun observeItems(includeArchived: Boolean = false): Flow<List<TrackerItem>>
    suspend fun item(id: Long): TrackerItem?
    suspend fun countItems(): Int
    suspend fun add(item: TrackerItem): Long
    suspend fun update(item: TrackerItem)
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun delete(id: Long)
    suspend fun setGoal(itemId: Long, year: Int, goal: Goal)
    suspend fun goal(itemId: Long, year: Int): Goal
    fun observeEntries(itemId: Long): Flow<List<TrackerEntry>>
    fun observeEntriesSince(fromEpochDay: Int): Flow<List<TrackerEntry>>
    suspend fun checkedToday(itemId: Long, epochDay: Int): TrackerEntry?
    suspend fun insertEntry(entry: TrackerEntry): Long
    suspend fun updateEntry(entry: TrackerEntry)
    suspend fun deleteEntry(id: Long)
    fun observeExportRows(): Flow<List<ExportRow>>
    suspend fun recentEntries(itemId: Long, limit: Int = 8): List<TrackerEntry>
    suspend fun recentWeights(itemId: Long): List<Double>
    fun observeWorkoutPlan(): Flow<List<WorkoutPlanItem>>
    suspend fun workoutPlan(): List<WorkoutPlanItem>
    suspend fun savePlanItem(planItem: WorkoutPlanItem): Long
    suspend fun deletePlanItem(id: Long)
    suspend fun movePlanItem(id: Long, direction: Int)
    suspend fun snapshot(): TrackerSnapshot
    suspend fun restore(snapshot: TrackerSnapshot)
}

interface SettingsRepository {
    fun observe(): Flow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
    suspend fun replace(settings: AppSettings)
}

interface WeightRepository {
    fun observeEntries(): Flow<List<WeightEntry>>
    suspend fun save(entry: WeightEntry)
    suspend fun delete(id: Long)
    suspend fun all(): List<WeightEntry>
    suspend fun importEntries(entries: List<WeightEntry>)
    suspend fun replaceAll(entries: List<WeightEntry>)
}

interface BackupRepository {
    suspend fun exportCsv(uri: Uri): Result<Unit>
    suspend fun exportBackup(uri: Uri): Result<Unit>
    suspend fun importBackup(uri: Uri): Result<BackupRestoreResult>
}
