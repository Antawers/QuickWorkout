package com.boycovd.quickworkout.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.DashboardSummary
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.domain.usecase.AddResult
import com.boycovd.quickworkout.core.domain.usecase.QuickAddResult
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val items: List<DashboardItem> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val settings: AppSettings = AppSettings(),
)

sealed interface DashboardEvent {
    data class OpenInput(val item: TrackerItem) : DashboardEvent
    data class Message(
        val text: String,
        val canUndo: Boolean = false,
        val isError: Boolean = false,
    ) : DashboardEvent
}

class DashboardViewModel(private val container: AppContainer) : ViewModel() {
    private val _events = MutableSharedFlow<DashboardEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DashboardEvent> = _events.asSharedFlow()

    val state: StateFlow<DashboardUiState> = combine(
        container.settingsRepository.observe(),
        container.observeDashboardUseCase(),
    ) { settings, dashboard ->
        DashboardUiState(
            items = dashboard.items,
            summary = dashboard.summary,
            settings = settings,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun quickAdd(itemId: Long) {
        viewModelScope.launch {
            when (val result = container.quickAddUseCase(itemId)) {
                QuickAddResult.Added -> _events.emit(DashboardEvent.Message("Записано", true))
                QuickAddResult.Removed -> _events.emit(DashboardEvent.Message("Снято"))
                is QuickAddResult.NeedsInput -> _events.emit(DashboardEvent.OpenInput(result.item))
                QuickAddResult.Missing -> Unit
            }
        }
    }

    fun save(item: TrackerItem, amount: Int) {
        viewModelScope.launch {
            when (container.addEntryUseCase(item, amount)) {
                is AddResult.Added -> _events.emit(DashboardEvent.Message("Записано", true))
                AddResult.Removed -> _events.emit(DashboardEvent.Message("Снято"))
                AddResult.Invalid -> _events.emit(
                    DashboardEvent.Message("Введите число больше нуля", isError = true),
                )
            }
        }
    }

    fun processVoice(spoken: String) {
        viewModelScope.launch { container.voiceCoordinator.process(spoken) }
    }

    fun undo() {
        viewModelScope.launch {
            container.undoManager.undo()
            _events.emit(DashboardEvent.Message("Отменено"))
        }
    }

    fun setFocusItem(id: Long) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(focusItemId = id) }
        }
    }
}
