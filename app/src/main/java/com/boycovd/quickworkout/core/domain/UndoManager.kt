package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.domain.repository.TrackerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory undo for the last committed set. Deliberately tiny and process-scoped. */
class UndoManager(private val repository: TrackerRepository) {
    private val _lastEntryId = MutableStateFlow<Long?>(null)
    val lastEntryId: StateFlow<Long?> = _lastEntryId.asStateFlow()

    fun remember(entryId: Long) {
        _lastEntryId.value = entryId
    }

    suspend fun undo() {
        _lastEntryId.value?.let { id ->
            repository.deleteEntry(id)
            _lastEntryId.value = null
        }
    }

    fun clear() {
        _lastEntryId.value = null
    }
}
