package com.boycovd.quickworkout.feature.weight

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boycovd.quickworkout.core.domain.WeightCsvParser
import com.boycovd.quickworkout.core.domain.epochDayToDate
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.ui.components.AppSnackbarHost
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.showBriefSnackbar
import kotlinx.coroutines.launch

@Composable
fun WeightScreen(
    viewModel: WeightViewModel,
    modifier: Modifier = Modifier,
) {
    val weights by viewModel.weights.collectAsStateWithLifecycle()
    var weightText by remember { mutableStateOf("") }
    var editTarget by remember { mutableStateOf<WeightEntry?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val infoMessagesEnabled by rememberUpdatedState(LocalInfoMessagesEnabled.current)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showBriefSnackbar(
                message = message,
                infoMessagesEnabled = infoMessagesEnabled,
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
        if (text == null) {
            scope.launch {
                snackbarHostState.showBriefSnackbar(
                    message = "Не удалось прочитать файл",
                    informational = false,
                )
            }
            return@rememberLauncherForActivityResult
        }
        val entries = WeightCsvParser.parse(text)
        if (entries.isEmpty()) {
            scope.launch {
                snackbarHostState.showBriefSnackbar(
                    message = "В файле не найдено записей о весе",
                    informational = false,
                )
            }
        } else {
            viewModel.importEntries(entries)
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
        ) {
            Text("Вес", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(16.dp))

            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Записать вес сегодня", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() || it == ',' || it == '.' }) weightText = value
                            },
                            label = { Text("Вес, кг") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.padding(start = 8.dp))
                        Button(
                            onClick = hapticClick {
                                val kg = weightText.replace(',', '.').toDoubleOrNull()
                                if (kg != null && kg > 0) {
                                    viewModel.saveToday(kg)
                                    weightText = ""
                                }
                            },
                            enabled = weightText.replace(',', '.').toDoubleOrNull()?.let { it > 0 } ?: false,
                        ) { Text("Сохранить") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = hapticClick {
                            importLauncher.launch(arrayOf("text/csv", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Загрузить файл CSV") }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Формат файла: дата;вес — например 2026-12-19;78,5. " +
                            "Подойдут также dd.mm.yyyy и разделитель «,».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("История", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            WeightChart(weights)
            Spacer(Modifier.height(16.dp))

            weights.sortedByDescending { it.epochDay }.forEach { weight ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${epochDayToDate(weight.epochDay)} · ${formatKg(weight.weightKg)} кг",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = hapticClick { editTarget = weight }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Изменить вес")
                    }
                    IconButton(onClick = hapticClick { viewModel.delete(weight.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Удалить вес")
                    }
                }
            }
        }
    }

    editTarget?.let { entry ->
        WeightEditDialog(
            entry = entry,
            onDismiss = { editTarget = null },
            onSave = { epochDay, kg ->
                viewModel.saveEntry(entry.copy(epochDay = epochDay, weightKg = kg, recordedAt = 0L))
                editTarget = null
            },
        )
    }
}

private fun formatKg(kg: Double): String = String.format("%.1f", kg)

@Composable
private fun WeightEditDialog(
    entry: WeightEntry,
    onDismiss: () -> Unit,
    onSave: (Int, Double) -> Unit,
) {
    var dateText by remember { mutableStateOf(epochDayToDate(entry.epochDay).toString()) }
    var kgText by remember { mutableStateOf(formatKg(entry.weightKg)) }
    val date = WeightCsvParser.parseDate(dateText)
    val kg = kgText.replace(',', '.').toDoubleOrNull()
    val canSave = date != null && kg != null && kg > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменить вес") },
        text = {
            Column {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Дата (ГГГГ-ММ-ДД или ДД.ММ.ГГГГ)") },
                    singleLine = true,
                )
                if (date == null) {
                    Text("Неверная дата", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = kgText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() || it == ',' || it == '.' }) kgText = value
                    },
                    label = { Text("Вес, кг") },
                    singleLine = true,
                )
                if (kg == null || kg <= 0) {
                    Text("Неверный вес", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = hapticClick { onSave(date!!.toEpochDay().toInt(), kg!!) },
                enabled = canSave,
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = hapticClick { onDismiss() }) { Text("Отмена") }
        },
    )
}
