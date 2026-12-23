package com.boycovd.quickworkout.data.db

import com.boycovd.quickworkout.core.model.BackupEntry
import com.boycovd.quickworkout.core.model.BackupGoal
import com.boycovd.quickworkout.core.model.BackupItem
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.ExportRow
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerKind
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem

internal object Mappers {
    fun equipment(raw: String?): Equipment =
        runCatching { Equipment.valueOf(raw.orEmpty()) }.getOrDefault(Equipment.NONE)

    fun weight(value: Double?): Double? =
        value?.takeIf { it.isFinite() && it > 0.0 }

    fun item(entity: TrackerItemEntity, goal: Goal = Goal()): TrackerItem = TrackerItem(
        id = entity.id,
        name = entity.name,
        kind = runCatching { TrackerKind.valueOf(entity.kind) }.getOrDefault(TrackerKind.EXERCISE),
        measurement = runCatching { MeasurementType.valueOf(entity.measurement) }
            .getOrDefault(MeasurementType.COUNT),
        unitLabel = entity.unitLabel,
        quickAddAmount = entity.quickAddAmount,
        goal = goal,
        archived = entity.archived,
        sortOrder = entity.sortOrder,
        accentColor = entity.accentColor,
        createdAt = entity.createdAt,
        equipment = equipment(entity.equipment),
        defaultWeightKg = weight(entity.defaultWeightKg),
    )

    fun itemEntity(item: TrackerItem): TrackerItemEntity = TrackerItemEntity(
        id = item.id,
        name = item.name,
        kind = item.kind.name,
        measurement = item.measurement.name,
        unitLabel = item.unitLabel,
        quickAddAmount = item.quickAddAmount,
        archived = item.archived,
        sortOrder = item.sortOrder,
        accentColor = item.accentColor,
        createdAt = item.createdAt,
        equipment = item.equipment.name,
        defaultWeightKg = item.defaultWeightKg,
    )

    fun goal(entity: ItemGoalEntity?): Goal {
        if (entity == null) return Goal()
        val period = runCatching { GoalPeriod.valueOf(entity.period) }
            .getOrDefault(GoalPeriod.NONE)
        if (period == GoalPeriod.NONE) return Goal()
        return Goal(period = period, target = entity.target)
    }

    fun goalEntity(itemId: Long, year: Int, goal: Goal): ItemGoalEntity? =
        if (goal.period == GoalPeriod.NONE || goal.target == null || goal.target <= 0) {
            null
        } else {
            ItemGoalEntity(itemId, year, goal.period.name, goal.target)
        }

    fun entry(entity: EntryEntity): TrackerEntry = TrackerEntry(
        id = entity.id,
        itemId = entity.itemId,
        amount = entity.amount,
        performedAt = entity.performedAt,
        epochDay = entity.epochDay,
        equipment = equipment(entity.equipment),
        weightKg = weight(entity.weightKg),
    )

    fun entryEntity(entry: TrackerEntry): EntryEntity = EntryEntity(
        id = entry.id,
        itemId = entry.itemId,
        amount = entry.amount,
        performedAt = entry.performedAt,
        epochDay = entry.epochDay,
        equipment = entry.equipment.name,
        weightKg = entry.weightKg,
    )

    fun exportRow(entity: ExportRowEntity): ExportRow = ExportRow(
        itemName = entity.itemName,
        amount = entity.amount,
        performedAt = entity.performedAt,
        epochDay = entity.epochDay,
        equipment = equipment(entity.equipment),
        weightKg = weight(entity.weightKg),
    )

    fun planItem(entity: WorkoutPlanItemEntity): WorkoutPlanItem = WorkoutPlanItem(
        id = entity.id,
        itemId = entity.itemId,
        sets = entity.sets,
        target = entity.target,
        sortOrder = entity.sortOrder,
    )

    fun planItemEntity(item: WorkoutPlanItem): WorkoutPlanItemEntity = WorkoutPlanItemEntity(
        id = item.id,
        itemId = item.itemId,
        sets = item.sets,
        target = item.target,
        sortOrder = item.sortOrder,
    )

    fun backupItem(entity: TrackerItemEntity): BackupItem = BackupItem(
        id = entity.id,
        name = entity.name,
        kind = runCatching { TrackerKind.valueOf(entity.kind) }.getOrDefault(TrackerKind.EXERCISE),
        measurement = runCatching { MeasurementType.valueOf(entity.measurement) }
            .getOrDefault(MeasurementType.COUNT),
        unitLabel = entity.unitLabel,
        quickAddAmount = entity.quickAddAmount,
        archived = entity.archived,
        sortOrder = entity.sortOrder,
        accentColor = entity.accentColor,
        createdAt = entity.createdAt,
        equipment = equipment(entity.equipment),
        defaultWeightKg = weight(entity.defaultWeightKg),
    )

    fun backupItemEntity(item: BackupItem): TrackerItemEntity = TrackerItemEntity(
        id = item.id,
        name = item.name,
        kind = item.kind.name,
        measurement = item.measurement.name,
        unitLabel = item.unitLabel,
        quickAddAmount = item.quickAddAmount,
        archived = item.archived,
        sortOrder = item.sortOrder,
        accentColor = item.accentColor,
        createdAt = item.createdAt,
        equipment = item.equipment.name,
        defaultWeightKg = item.defaultWeightKg,
    )

    fun backupGoal(entity: ItemGoalEntity): BackupGoal = BackupGoal(
        itemId = entity.itemId,
        year = entity.year,
        period = runCatching { GoalPeriod.valueOf(entity.period) }
            .getOrDefault(GoalPeriod.NONE),
        target = entity.target,
    )

    fun backupGoalEntity(goal: BackupGoal): ItemGoalEntity = ItemGoalEntity(
        itemId = goal.itemId,
        year = goal.year,
        period = goal.period.name,
        target = goal.target,
    )

    fun backupEntry(entity: EntryEntity): BackupEntry = BackupEntry(
        id = entity.id,
        itemId = entity.itemId,
        amount = entity.amount,
        performedAt = entity.performedAt,
        epochDay = entity.epochDay,
        equipment = equipment(entity.equipment),
        weightKg = weight(entity.weightKg),
    )

    fun backupEntryEntity(entry: BackupEntry): EntryEntity = EntryEntity(
        id = entry.id,
        itemId = entry.itemId,
        amount = entry.amount,
        performedAt = entry.performedAt,
        epochDay = entry.epochDay,
        equipment = entry.equipment.name,
        weightKg = entry.weightKg,
    )

    fun weight(entity: WeightEntryEntity): WeightEntry = WeightEntry(
        id = entity.id,
        epochDay = entity.epochDay,
        weightKg = entity.weightKg,
        recordedAt = entity.recordedAt,
    )

    fun weightEntity(entry: WeightEntry): WeightEntryEntity = WeightEntryEntity(
        id = entry.id,
        epochDay = entry.epochDay,
        weightKg = entry.weightKg,
        recordedAt = entry.recordedAt,
    )
}
