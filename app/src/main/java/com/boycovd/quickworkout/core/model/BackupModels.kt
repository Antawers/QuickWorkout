package com.boycovd.quickworkout.core.model

/** Raw rows of the local database, independent of the currently selected year. */
data class TrackerSnapshot(
    val items: List<BackupItem> = emptyList(),
    val goals: List<BackupGoal> = emptyList(),
    val entries: List<BackupEntry> = emptyList(),
)

data class BackupItem(
    val id: Long,
    val name: String,
    val kind: TrackerKind,
    val measurement: MeasurementType,
    val unitLabel: String,
    val quickAddAmount: Int?,
    val archived: Boolean,
    val sortOrder: Int,
    val accentColor: Long?,
    val createdAt: Long,
)

data class BackupGoal(
    val itemId: Long,
    val year: Int,
    val period: GoalPeriod,
    val target: Int,
)

data class BackupEntry(
    val id: Long,
    val itemId: Long,
    val amount: Int,
    val performedAt: Long,
    val epochDay: Int,
)

data class BackupRestoreResult(
    val items: Int,
    val goals: Int,
    val entries: Int,
)
