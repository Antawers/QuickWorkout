package com.boycovd.quickworkout.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.di.AppContainer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val items: List<TrackerItem> = emptyList(),
    val workoutPlan: List<WorkoutPlanEntry> = emptyList(),
)

data class SettingsMessage(
    val text: String,
    val isError: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _events = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 8)
    val events: SharedFlow<SettingsMessage> = _events.asSharedFlow()

    val state: StateFlow<SettingsUiState> = combine(
        container.settingsRepository.observe(),
        container.trackerRepository.observeItems(includeArchived = true),
        container.trackerRepository.observeWorkoutPlan(),
    ) { settings, items, plan ->
        val byId = items.associateBy { it.id }
        SettingsUiState(
            settings = settings,
            items = items,
            workoutPlan = plan.mapNotNull { row ->
                byId[row.itemId]?.let { WorkoutPlanEntry(row, it) }
            },
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setMode(mode: DisplayMode) {
        viewModelScope.launch {
            container.settingsRepository.update { it.withPreset(mode) }
        }
    }

    fun updateFlags(transform: (DisplayFlags) -> DisplayFlags) {
        viewModelScope.launch {
            container.settingsRepository.update { settings ->
                val current = settings.customFlags ?: settings.effectiveFlags
                settings.copy(customFlags = transform(current))
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { container.settingsRepository.update(transform) }
    }

    fun saveItem(item: TrackerItem) {
        viewModelScope.launch {
            if (item.id == 0L) {
                container.trackerRepository.add(item.copy(id = 0, sortOrder = -1))
            } else {
                container.trackerRepository.update(item)
            }
            _events.emit(SettingsMessage("Сохранено"))
        }
    }

    fun setGoal(itemId: Long, goal: Goal) {
        viewModelScope.launch {
            container.trackerRepository.setGoal(itemId, container.clock.today().year, goal)
            _events.emit(SettingsMessage("Цель обновлена"))
        }
    }

    fun moveItem(itemId: Long, direction: Int) {
        viewModelScope.launch {
            val list = container.trackerRepository.observeItems(includeArchived = true).first()
            val index = list.indexOfFirst { it.id == itemId }
            val target = index + direction
            if (index !in list.indices || target !in list.indices) return@launch
            val current = list[index]
            val other = list[target]
            container.trackerRepository.update(current.copy(sortOrder = other.sortOrder))
            container.trackerRepository.update(other.copy(sortOrder = current.sortOrder))
            _events.emit(SettingsMessage("Порядок обновлён"))
        }
    }

    fun setArchived(itemId: Long, archived: Boolean) {
        viewModelScope.launch {
            container.trackerRepository.setArchived(itemId, archived)
            _events.emit(SettingsMessage(if (archived) "В архиве" else "Возвращено"))
        }
    }

    fun delete(itemId: Long) {
        viewModelScope.launch {
            container.trackerRepository.delete(itemId)
            _events.emit(SettingsMessage("Удалено безвозвратно"))
        }
    }

    fun saveWorkoutPlanItem(planItem: WorkoutPlanItem) {
        viewModelScope.launch {
            container.trackerRepository.savePlanItem(planItem)
            _events.emit(SettingsMessage("План тренировки обновлён"))
        }
    }

    fun deleteWorkoutPlanItem(id: Long) {
        viewModelScope.launch {
            container.trackerRepository.deletePlanItem(id)
            _events.emit(SettingsMessage("Упражнение убрано из тренировки"))
        }
    }

    fun moveWorkoutPlanItem(id: Long, direction: Int) {
        viewModelScope.launch {
            container.trackerRepository.movePlanItem(id, direction)
            _events.emit(SettingsMessage("Порядок тренировки обновлён"))
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            container.trackerRepository.observeItems(true).first()
                .forEach { container.trackerRepository.delete(it.id) }
            container.trackerRepository.observeWorkoutPlan().first()
                .forEach { container.trackerRepository.deletePlanItem(it.id) }
            _events.emit(SettingsMessage("Все данные удалены"))
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            val result = container.backupRepository.exportCsv(uri)
            val error = result.exceptionOrNull()
            _events.emit(
                if (error == null) {
                    SettingsMessage("Экспорт готов")
                } else {
                    SettingsMessage(error.message ?: "Ошибка экспорта", isError = true)
                },
            )
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = container.backupRepository.exportBackup(uri)
            _events.emit(
                result.exceptionOrNull()?.let { SettingsMessage("Ошибка: ${it.message}", isError = true) }
                    ?: SettingsMessage("Бэкап сохранён"),
            )
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            container.backupRepository.importBackup(uri).fold(
                onSuccess = { result ->
                    _events.emit(
                        SettingsMessage(
                            "Восстановлено: ${result.items} элементов, " +
                                "${result.goals} целей, ${result.entries} записей, " +
                                "${result.plan} в плане тренировки",
                        ),
                    )
                },
                onFailure = { error ->
                    _events.emit(
                        SettingsMessage(
                            "Ошибка восстановления: ${error.message}",
                            isError = true,
                        ),
                    )
                },
            )
        }
    }
}
