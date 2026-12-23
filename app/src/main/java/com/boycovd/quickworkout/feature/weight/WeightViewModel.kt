package com.boycovd.quickworkout.feature.weight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WeightViewModel(private val container: AppContainer) : ViewModel() {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val weights: StateFlow<List<WeightEntry>> =
        container.weightRepository.observeEntries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveToday(kg: Double) {
        val epochDay = container.clock.today().toEpochDay().toInt()
        val existing = weights.value.firstOrNull { it.epochDay == epochDay }
        save(
            WeightEntry(
                id = existing?.id ?: 0L,
                epochDay = epochDay,
                weightKg = kg,
                recordedAt = container.clock.nowMillis(),
            ),
        )
    }

    fun saveEntry(entry: WeightEntry) {
        viewModelScope.launch {
            container.weightRepository.save(
                if (entry.recordedAt == 0L) entry.copy(recordedAt = container.clock.nowMillis())
                else entry,
            )
            _events.emit("Вес сохранён")
        }
    }

    private fun save(entry: WeightEntry) {
        viewModelScope.launch {
            container.weightRepository.save(entry)
            _events.emit("Вес сохранён")
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.weightRepository.delete(id)
            _events.emit("Вес удалён")
        }
    }

    fun importEntries(entries: List<WeightEntry>) {
        viewModelScope.launch {
            container.weightRepository.importEntries(entries)
            _events.emit("Загружено записей: ${entries.size}")
        }
    }
}
