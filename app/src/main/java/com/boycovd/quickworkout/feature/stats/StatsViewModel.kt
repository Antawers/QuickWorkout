package com.boycovd.quickworkout.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.StatsData
import com.boycovd.quickworkout.core.model.StatsRange
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatsUiState(
    val items: List<TrackerItem> = emptyList(),
    val selectedItemId: Long? = null,
    val range: StatsRange = StatsRange.WEEK,
    val data: StatsData? = null,
    val allowStatsEditing: Boolean = false,
    val settings: AppSettings = AppSettings(),
)

private data class StatsInput(
    val items: List<TrackerItem>,
    val selectedId: Long?,
    val range: StatsRange,
    val allowStatsEditing: Boolean,
    val settings: AppSettings,
)

class StatsViewModel(private val container: AppContainer) : ViewModel() {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val selectedId = MutableStateFlow<Long?>(null)
    private val range = MutableStateFlow(StatsRange.WEEK)

    private val items: StateFlow<List<TrackerItem>> =
        container.trackerRepository.observeItems(includeArchived = true)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allowStatsEditing: StateFlow<Boolean> =
        container.settingsRepository.observe()
            .map { it.effectiveFlags.allowStatsEditing }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val settings: StateFlow<AppSettings> =
        container.settingsRepository.observe()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val state: StateFlow<StatsUiState> = combine(
        items,
        selectedId,
        range,
        allowStatsEditing,
        settings,
    ) { list, id, currentRange, canEdit, appSettings ->
        StatsInput(list, id, currentRange, canEdit, appSettings)
    }.flatMapLatest { input ->
        val effectiveId = if (input.selectedId != null && input.items.any { it.id == input.selectedId }) {
            input.selectedId
        } else {
            input.items.firstOrNull()?.id
        }
        val statsFlow: Flow<StatsData?> = if (effectiveId == null) {
            kotlinx.coroutines.flow.flowOf(null)
        } else {
            container.observeStatsUseCase(effectiveId, input.range)
        }
        statsFlow.map { data ->
            StatsUiState(
                items = input.items,
                selectedItemId = effectiveId,
                range = input.range,
                data = data,
                allowStatsEditing = input.allowStatsEditing,
                settings = input.settings,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    init {
        viewModelScope.launch {
            val first = items.first { it.isNotEmpty() }.first().id
            if (selectedId.value == null) selectedId.value = first
        }
    }

    fun selectItem(id: Long) {
        selectedId.value = id
    }

    fun selectRange(value: StatsRange) {
        range.value = value
    }

    fun saveEntry(entry: TrackerEntry) {
        viewModelScope.launch {
            if (entry.id == 0L) container.trackerRepository.insertEntry(entry)
            else container.trackerRepository.updateEntry(entry)
            _events.emit("Запись сохранена")
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            container.trackerRepository.deleteEntry(id)
            _events.emit("Запись удалена")
        }
    }

}
