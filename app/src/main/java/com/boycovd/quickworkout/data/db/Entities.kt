package com.boycovd.quickworkout.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tracker_items")
data class TrackerItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val kind: String,
    val measurement: String,
    val unitLabel: String,
    val quickAddAmount: Int? = null,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val accentColor: Long? = null,
    val createdAt: Long = 0L,
    val equipment: String = "NONE",
    val defaultWeightKg: Double? = null,
)

@Entity(tableName = "item_goals", primaryKeys = ["itemId", "year"])
data class ItemGoalEntity(
    val itemId: Long,
    val year: Int,
    val period: String,
    val target: Int,
)

@Entity(
    tableName = "entries",
    indices = [Index("itemId"), Index("epochDay"), Index("performedAt")],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val itemId: Long,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
    val equipment: String = "NONE",
    val weightKg: Double? = null,
)

@Entity(
    tableName = "workout_plan_items",
    indices = [Index(value = ["itemId"], unique = true)],
)
data class WorkoutPlanItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val itemId: Long,
    val sets: Int,
    val target: Int,
    val sortOrder: Int,
)

@Entity(
    tableName = "weight_entries",
    indices = [Index(value = ["epochDay"], unique = true)],
)
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Int,
    val weightKg: Double,
    val recordedAt: Long = 0L,
)

data class ExportRowEntity(
    @ColumnInfo(name = "itemName") val itemName: String,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
    val equipment: String = "NONE",
    val weightKg: Double? = null,
)
