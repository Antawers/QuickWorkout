package com.boycovd.quickworkout.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerKind
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutPlanItem
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.hapticToggleable

@Composable
internal fun WorkoutSettingsSection(
    settings: AppSettings,
    items: List<TrackerItem>,
    plan: List<WorkoutPlanEntry>,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSavePlanItem: (WorkoutPlanItem) -> Unit,
    onDeletePlanItem: (Long) -> Unit,
    onMovePlanItem: (Long, Int) -> Unit,
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<WorkoutPlanItem?>(null) }

    SettingsSectionTitle("Режим тренировки")
    WorkoutSwitchRow(
        label = "Режим тренировки",
        checked = settings.workoutModeEnabled,
        onChange = { value ->
            onUpdateSettings { it.copy(workoutModeEnabled = value) }
        },
    )
    Text(
        "После включения появится вкладка «Тренировка» с одной тренировкой «Моя тренировка».",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(Modifier.height(16.dp))
    SettingsSectionTitle("Отдых между подходами")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(
            onClick = hapticClick {
                onUpdateSettings {
                    it.copy(workoutRestSeconds = (it.workoutRestSeconds - 15).coerceAtLeast(5))
                }
            },
            enabled = settings.workoutRestSeconds > 5,
        ) { Text("−15 сек") }
        Text(
            "${settings.workoutRestSeconds} сек",
            style = MaterialTheme.typography.headlineMedium,
        )
        TextButton(
            onClick = hapticClick {
                onUpdateSettings {
                    it.copy(workoutRestSeconds = (it.workoutRestSeconds + 15).coerceAtMost(600))
                }
            },
            enabled = settings.workoutRestSeconds < 600,
        ) { Text("+15 сек") }
    }
    Text(
        "Один общий отдых на всю тренировку. Во время отдыха можно менять его на ±15 секунд.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(Modifier.height(16.dp))
    SettingsSectionTitle("Голос и сигналы")
    WorkoutSwitchRow(
        label = "Голос «готово» без нажатия",
        checked = settings.workoutVoiceEnabled,
        onChange = { value ->
            onUpdateSettings { it.copy(workoutVoiceEnabled = value) }
        },
    )
    Text(
        "Во время подхода приложение слушает «готово 30» (или «готова 30»). " +
            "Кнопка микрофона и ручной ввод остаются доступны всегда. " +
            "Для постоянного прослушивания нужен доступ к микрофону. " +
            "При нажатии кнопка подсветится зеленым на 0.5 сек.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    WorkoutSwitchRow(
        label = "Звуковые сигналы",
        checked = settings.workoutSoundEnabled,
        onChange = { value ->
            onUpdateSettings { it.copy(workoutSoundEnabled = value) }
        },
    )
    WorkoutSwitchRow(
        label = "Вибрация тренировки",
        checked = settings.workoutVibrationEnabled,
        onChange = { value ->
            onUpdateSettings { it.copy(workoutVibrationEnabled = value) }
        },
    )

    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Моя тренировка", style = MaterialTheme.typography.titleLarge)
        TextButton(
            onClick = hapticClick {
                editorTarget = null
                editorOpen = true
            },
        ) { Text("+ Добавить") }
    }
    if (plan.isEmpty()) {
        Text(
            "Пока пусто. Добавьте упражнения, укажите подходы и цель — например, 4 × 12 или 3 × 45 сек.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    plan.forEachIndexed { index, entry ->
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.item.name, style = MaterialTheme.typography.titleLarge)
                    val subtitle = buildString {
                        append(entry.prescription)
                        entry.equipmentLabel?.let { append(" · $it") }
                        if (entry.item.archived) append(" · в архиве")
                    }
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = hapticClick { onMovePlanItem(entry.plan.id, -1) },
                    enabled = index > 0,
                ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Выше") }
                IconButton(
                    onClick = hapticClick { onMovePlanItem(entry.plan.id, 1) },
                    enabled = index < plan.lastIndex,
                ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Ниже") }
                IconButton(
                    onClick = hapticClick {
                        editorTarget = entry.plan
                        editorOpen = true
                    },
                ) { Icon(Icons.Filled.Edit, contentDescription = "Изменить") }
                IconButton(onClick = hapticClick { onDeletePlanItem(entry.plan.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Убрать из тренировки")
                }
            }
        }
    }

    if (editorOpen) {
        WorkoutPlanEditorDialog(
            existing = editorTarget,
            items = items,
            plan = plan.map { it.plan },
            onDismiss = { editorOpen = false },
            onSave = { planItem ->
                onSavePlanItem(planItem)
                editorOpen = false
            },
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun WorkoutSwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticToggleable(value = checked, onValueChange = onChange)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun WorkoutPlanEditorDialog(
    existing: WorkoutPlanItem?,
    items: List<TrackerItem>,
    plan: List<WorkoutPlanItem>,
    onDismiss: () -> Unit,
    onSave: (WorkoutPlanItem) -> Unit,
) {
    val usedIds = plan.map { it.itemId }.toSet()
    val options = remember(existing, items, plan) {
        items.filter { item ->
            item.kind == TrackerKind.EXERCISE &&
                item.measurement != MeasurementType.DURATION &&
                !item.archived &&
                (item.id !in usedIds || item.id == existing?.itemId)
        }
    }
    val allItemsById = remember(items) { items.associateBy { it.id } }
    val initialSelectedId = existing?.itemId ?: options.firstOrNull()?.id
    var selectedId by remember(existing?.id, options) { mutableStateOf(initialSelectedId) }
    var sets by remember(existing?.id) { mutableStateOf((existing?.sets ?: 3).toString()) }
    var target by remember(existing?.id, selectedId) {
        mutableStateOf(
            (existing?.target ?: defaultTarget(allItemsById[selectedId]?.measurement)).toString(),
        )
    }
    val selected = selectedId?.let(allItemsById::get)
    val parsedSets = sets.toIntOrNull()?.takeIf { it in 1..99 }
    val parsedTarget = if (selected?.measurement == MeasurementType.CHECK) {
        1
    } else {
        target.toIntOrNull()?.takeIf { it in 1..9999 }
    }
    val canSave = selected != null && parsedSets != null && parsedTarget != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Упражнение в тренировке" else "Изменить упражнение") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (existing == null) {
                    Text("Выберите упражнение", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    if (options.isEmpty()) {
                        Text(
                            "Нет доступных упражнений. Добавьте упражнение в разделе «Упражнения и привычки» " +
                                "(минуты в тренировку не добавляются — используйте секунды).",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        options.forEach { item ->
                            FilterChip(
                                selected = selectedId == item.id,
                                onClick = hapticClick {
                                    selectedId = item.id
                                    target = defaultTarget(item.measurement).toString()
                                },
                                label = {
                                    val equipment = item.equipment.describe(item.defaultWeightKg)
                                    Text(if (equipment == null) item.name else "${item.name} · $equipment")
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                } else if (selected != null) {
                    Text(selected.name, style = MaterialTheme.typography.titleLarge)
                    selected.equipment.describe(selected.defaultWeightKg)?.let { equipment ->
                        Text(equipment, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sets,
                    onValueChange = { value ->
                        if (value.all(Char::isDigit)) sets = value.take(3)
                    },
                    label = { Text("Подходов") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selected?.measurement != MeasurementType.CHECK) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = target,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit)) target = value.take(4)
                        },
                        label = {
                            Text(
                                if (selected?.measurement == MeasurementType.SECONDS) {
                                    "Цель, секунд"
                                } else {
                                    "Цель, повторений"
                                },
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        "Для отметки «Чек» один подход = одно выполнение.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selected != null) {
                    Spacer(Modifier.height(8.dp))
                    val label = selected.equipment.describe(selected.defaultWeightKg)
                    val result = if (selected.measurement == MeasurementType.SECONDS) {
                        "${parsedSets ?: "?"} × ${parsedTarget ?: "?"} сек"
                    } else {
                        "${parsedSets ?: "?"} × ${parsedTarget ?: "?"} раз"
                    }
                    Text(
                        buildString {
                            append(result)
                            if (label != null) append(" · $label")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = hapticClick {
                    val item = selected ?: return@hapticClick
                    onSave(
                        WorkoutPlanItem(
                            id = existing?.id ?: 0L,
                            itemId = item.id,
                            sets = parsedSets ?: return@hapticClick,
                            target = parsedTarget ?: return@hapticClick,
                            sortOrder = existing?.sortOrder ?: 0,
                        ),
                    )
                },
                enabled = canSave,
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = hapticClick(onDismiss)) { Text("Отмена") }
        },
    )
}

private fun defaultTarget(measurement: MeasurementType?): Int = when (measurement) {
    MeasurementType.SECONDS -> 45
    MeasurementType.CHECK -> 1
    else -> 12
}
