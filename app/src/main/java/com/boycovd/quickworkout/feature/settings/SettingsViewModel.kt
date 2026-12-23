package com.boycovd.quickworkout.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.TrackerItem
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
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val state: StateFlow<SettingsUiState> = combine(
        container.settingsRepository.observe(),
        container.trackerRepository.observeItems(includeArchived = true),
    ) { settings, items -> SettingsUiState(settings, items) }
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
            _events.emit("Сохранено")
        }
    }

    fun setGoal(itemId: Long, goal: Goal) {
        viewModelScope.launch {
            container.trackerRepository.setGoal(itemId, container.clock.today().year, goal)
            _events.emit("Цель обновлена")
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
            _events.emit("Порядок обновлён")
        }
    }

    fun setArchived(itemId: Long, archived: Boolean) {
        viewModelScope.launch {
            container.trackerRepository.setArchived(itemId, archived)
            _events.emit(if (archived) "В архиве" else "Возвращено")
        }
    }

    fun delete(itemId: Long) {
        viewModelScope.launch {
            container.trackerRepository.delete(itemId)
            _events.emit("Удалено безвозвратно")
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            container.trackerRepository.observeItems(true).first()
                .forEach { container.trackerRepository.delete(it.id) }
            _events.emit("Все данные удалены")
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            val result = container.backupRepository.exportCsv(uri)
            _events.emit(result.exceptionOrNull()?.message ?: "Экспорт готов")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = container.backupRepository.exportBackup(uri)
            _events.emit(
                result.exceptionOrNull()?.let { "Ошибка: ${it.message}" } ?: "Бэкап сохранён",
            )
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            container.backupRepository.importBackup(uri).fold(
                onSuccess = { result ->
                    _events.emit(
                        "Восстановлено: ${result.items} элементов, " +
                            "${result.goals} целей, ${result.entries} записей",
                    )
                },
                onFailure = { error ->
                    _events.emit("Ошибка восстановления: ${error.message}")
                },
            )
        }
    }
}
