package com.boycovd.quickworkout.core.domain.usecase

import com.boycovd.quickworkout.core.domain.AppClock
import com.boycovd.quickworkout.core.domain.UndoManager
import com.boycovd.quickworkout.core.domain.epochDayInt
import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem

sealed interface AddResult {
    data class Added(val entryId: Long) : AddResult
    data object Removed : AddResult
    data object Invalid : AddResult
}

class AddEntryUseCase(
    private val repository: TrackerRepository,
    private val clock: AppClock,
    private val undoManager: UndoManager,
) {
    suspend operator fun invoke(item: TrackerItem, amount: Int?): AddResult {
        val today = clock.today()
        val value = if (item.measurement == MeasurementType.CHECK) 1 else amount
        if (value == null || value <= 0) return AddResult.Invalid

        if (item.measurement == MeasurementType.CHECK) {
            val existing = repository.checkedToday(item.id, today.epochDayInt())
            if (existing != null) {
                repository.deleteEntry(existing.id)
                undoManager.clear()
                return AddResult.Removed
            }
        }

        val id = repository.insertEntry(
            TrackerEntry(
                itemId = item.id,
                amount = value,
                performedAt = clock.nowMillis(),
                epochDay = today.epochDayInt(),
            ),
        )
        undoManager.remember(id)
        return AddResult.Added(id)
    }
}

sealed interface QuickAddResult {
    data object Added : QuickAddResult
    data object Removed : QuickAddResult
    data class NeedsInput(val item: TrackerItem) : QuickAddResult
    data object Missing : QuickAddResult
}

class QuickAddUseCase(
    private val repository: TrackerRepository,
    private val addEntry: AddEntryUseCase,
) {
    suspend operator fun invoke(itemId: Long): QuickAddResult {
        val item = repository.item(itemId) ?: return QuickAddResult.Missing
        if (item.measurement == MeasurementType.CHECK) {
            return when (addEntry(item, 1)) {
                is AddResult.Added -> QuickAddResult.Added
                AddResult.Removed -> QuickAddResult.Removed
                AddResult.Invalid -> QuickAddResult.Missing
            }
        }
        val amount = item.quickAddAmount ?: return QuickAddResult.NeedsInput(item)
        return when (addEntry(item, amount)) {
            is AddResult.Added -> QuickAddResult.Added
            AddResult.Removed -> QuickAddResult.Removed
            AddResult.Invalid -> QuickAddResult.Missing
        }
    }
}
