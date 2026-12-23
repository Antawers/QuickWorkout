package com.boycovd.quickworkout.feature.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.Goal
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.TrackerKind
import com.boycovd.quickworkout.core.model.defaultQuickAdd
import com.boycovd.quickworkout.core.model.displayName
import com.boycovd.quickworkout.core.model.formatWeightKg
import com.boycovd.quickworkout.ui.theme.SurfaceDark
import com.boycovd.quickworkout.ui.util.hapticClick

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditorSheet(
    item: TrackerItem?,
    onDismiss: () -> Unit,
    onSave: (TrackerItem) -> Unit,
) {
    val current = item ?: TrackerItem(name = "")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by rememberSaveable(item?.id) { mutableStateOf(current.name) }
    var kind by rememberSaveable(item?.id) { mutableStateOf(current.kind) }
    var measurement by rememberSaveable(item?.id) { mutableStateOf(current.measurement) }
    var unit by rememberSaveable(item?.id) { mutableStateOf(current.unitLabel) }
    var quickAdd by rememberSaveable(item?.id) {
        mutableStateOf(current.quickAddAmount?.toString() ?: "")
    }
    var period by rememberSaveable(item?.id) { mutableStateOf(current.goal.period) }
    var target by rememberSaveable(item?.id) {
        mutableStateOf(current.goal.target?.toString() ?: "")
    }
    var equipment by rememberSaveable(item?.id) { mutableStateOf(current.equipment) }
    var weight by rememberSaveable(item?.id) {
        mutableStateOf(current.defaultWeightKg?.let(::formatWeightKg) ?: "")
    }

    fun chooseMeasurement(value: MeasurementType) {
        measurement = value
        unit = value.defaultUnit
        quickAdd = value.defaultQuickAdd()?.toString() ?: ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(
                text = if (item == null) "Новый элемент" else "Редактирование",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            Text("Тип", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                TrackerKind.entries.forEach { value ->
                    FilterChip(
                        selected = kind == value,
                        onClick = hapticClick { kind = value },
                        label = { Text(if (value == TrackerKind.EXERCISE) "Упражнение" else "Привычка") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            Text("Измерение", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                MeasurementType.entries.forEach { value ->
                    FilterChip(
                        selected = measurement == value,
                        onClick = hapticClick { chooseMeasurement(value) },
                        label = { Text(value.displayName()) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            Text("Снаряд (необязательно)", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                Equipment.entries.forEach { value ->
                    FilterChip(
                        selected = equipment == value,
                        onClick = hapticClick { equipment = value },
                        label = { Text(if (value == Equipment.NONE) "Нет" else value.title) },
                    )
                }
            }
            if (equipment != Equipment.NONE) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = weight,
                    onValueChange = { value ->
                        val normalized = value.replace(',', '.')
                        if (normalized.length <= 6 && normalized.matches(Regex("\\d*(\\.\\d*)?"))) {
                            weight = value
                        }
                    },
                    label = { Text("Вес по умолчанию, кг") },
                    supportingText = { Text("Можно менять перед каждым подходом") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Единица") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = quickAdd,
                    onValueChange = { if (it.all { ch -> ch.isDigit() }) quickAdd = it },
                    label = { Text("Кнопка +") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))

            Text("Цель", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                GoalPeriod.entries.forEach { value ->
                    FilterChip(
                        selected = period == value,
                        onClick = hapticClick { period = value },
                        label = {
                            Text(
                                when (value) {
                                    GoalPeriod.NONE -> "Нет"
                                    GoalPeriod.DAILY -> "День"
                                    GoalPeriod.YEARLY -> "Год"
                                },
                            )
                        },
                    )
                }
            }
            if (period != GoalPeriod.NONE) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = target,
                    onValueChange = { if (it.all { ch -> ch.isDigit() }) target = it },
                    label = { Text("Целевое значение") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(20.dp))

            val canSave = name.isNotBlank() &&
                (period == GoalPeriod.NONE || (target.toIntOrNull() ?: 0) > 0)
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    onClick = hapticClick { onDismiss() },
                    modifier = Modifier.weight(1f),
                ) { Text("Отмена") }
                Button(
                    onClick = hapticClick {
                        onSave(
                            current.copy(
                                name = name.trim(),
                                kind = kind,
                                measurement = measurement,
                                unitLabel = unit.trim().ifBlank { measurement.defaultUnit },
                                quickAddAmount = quickAdd.toIntOrNull()?.takeIf { it > 0 },
                                goal = Goal(period, target.toIntOrNull()?.takeIf { it > 0 }),
                                equipment = equipment,
                                defaultWeightKg = if (equipment == Equipment.NONE) {
                                    null
                                } else {
                                    weight.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                                },
                            ),
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) { Text("Сохранить") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
