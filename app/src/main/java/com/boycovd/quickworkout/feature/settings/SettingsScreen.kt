package com.boycovd.quickworkout.feature.settings

import android.Manifest
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.core.model.displayName
import com.boycovd.quickworkout.feature.voice.VoicePermissions
import com.boycovd.quickworkout.ui.components.AppSnackbarHost
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.hapticClickable
import com.boycovd.quickworkout.ui.util.hapticToggleable
import com.boycovd.quickworkout.ui.util.pressFeedback
import com.boycovd.quickworkout.ui.util.showBriefSnackbar
import java.time.LocalDate
import kotlinx.coroutines.launch

private enum class SettingsCategory(val title: String, val subtitle: String) {
    SCREEN("Экран и режим", "Полный, минимум, фокус, панели"),
    VOICE("Голос", "Кнопка и триггер «Запиши»"),
    ITEMS("Упражнения и привычки", "Список, порядок, цели"),
    WORKOUT("Тренировка", "Режим, план, отдых, голос"),
    FEEL("Ощущения и тема", "Стекло, анимации, вибрация, сообщения"),
    DATA("Данные и бэкап", "Редактирование, экспорт, восстановление"),
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenFocus: () -> Unit,
    modifier: Modifier = Modifier,
    resetSignal: Int = 0,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val infoMessagesEnabled by rememberUpdatedState(LocalInfoMessagesEnabled.current)
    val voicePermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == true) {
            viewModel.updateSettings { it.copy(handsFreeVoice = true) }
        } else {
            scope.launch {
                snackbarHostState.showBriefSnackbar(
                    message = "Нужен доступ к микрофону для триггера",
                    informational = false,
                )
            }
        }
    }
    var category by remember { mutableStateOf<SettingsCategory?>(null) }
    val scrollState = rememberScrollState()
    LaunchedEffect(category) { scrollState.scrollTo(0) }
    LaunchedEffect(resetSignal) { category = null }
    BackHandler(enabled = category != null) { category = null }

    var editorOpen by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<TrackerItem?>(null) }
    var deleteTarget by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> if (uri != null) viewModel.export(uri) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) restoreUri = uri }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showBriefSnackbar(
                message = message.text,
                infoMessagesEnabled = infoMessagesEnabled,
                informational = !message.isError,
            )
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(padding)
                .padding(16.dp),
        ) {
            val active = category
            if (active == null) {
                Text("Настройки", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Выберите раздел",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                SettingsCategory.entries.forEach { entry ->
                    val interactionSource = remember { MutableInteractionSource() }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .pressFeedback(interactionSource)
                            .hapticClickable(
                                interactionSource = interactionSource,
                                role = Role.Button,
                            ) { category = entry },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    entry.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "→",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Локально на устройстве. Авто-бэкап включён.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(onClick = hapticClick { category = null }) { Text("← Категории") }
                Text(active.title, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(18.dp))

                val flags = state.settings.effectiveFlags
                when (active) {
                    SettingsCategory.SCREEN -> {
                        SectionTitle("Режим")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DisplayMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.settings.displayMode == mode,
                                    onClick = hapticClick { viewModel.setMode(mode) },
                                    label = {
                                        Text(
                                            when (mode) {
                                                DisplayMode.FULL -> "Полный"
                                                DisplayMode.MINIMAL -> "Минимум"
                                                DisplayMode.FOCUS -> "Фокус"
                                            },
                                        )
                                    },
                                )
                            }
                        }
                        if (state.settings.displayMode == DisplayMode.FOCUS) {
                            Spacer(Modifier.height(14.dp))
                            Text("Элемент в фокусе", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(8.dp))
                            val activeItems = state.items.filter { !it.archived }
                            if (activeItems.isEmpty()) {
                                Text("Добавьте хотя бы один элемент", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                activeItems.forEach { item ->
                                    FilterChip(
                                        selected = item.id == state.settings.focusItemId,
                                        onClick = hapticClick {
                                            viewModel.updateSettings { it.copy(focusItemId = item.id) }
                                            onOpenFocus()
                                        },
                                        label = { Text(item.name) },
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                Button(
                                    onClick = hapticClick { onOpenFocus() },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Открыть фокус")
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        SectionTitle("Вкладки и панели")
                        SwitchRow("Вкладка веса", flags.showWeightTab) { value ->
                            viewModel.updateFlags { it.copy(showWeightTab = value) }
                        }
                        SwitchRow("Итоговая панель", flags.showSummary) { value ->
                            viewModel.updateFlags { it.copy(showSummary = value) }
                        }
                        SwitchRow("Вкладка статистики", flags.showStatsTab) { value ->
                            viewModel.updateFlags { it.copy(showStatsTab = value) }
                        }
                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Что показывать")
                        SwitchRow("Цели", flags.showGoals) { value ->
                            viewModel.updateFlags {
                                it.copy(showGoals = value, showProgress = value, showPlan = value)
                            }
                        }
                        SwitchRow("Прогресс", flags.showProgress) { value ->
                            viewModel.updateFlags { it.copy(showProgress = value) }
                        }
                        SwitchRow("План на сегодня", flags.showPlan) { value ->
                            viewModel.updateFlags { it.copy(showPlan = value) }
                        }
                        SwitchRow("Серия", flags.showStreak) { value ->
                            viewModel.updateFlags { it.copy(showStreak = value) }
                        }
                        SwitchRow("Компактные карточки", flags.compactCards) { value ->
                            viewModel.updateFlags { it.copy(compactCards = value) }
                        }
                        SwitchRow("Только число", flags.valueOnly) { value ->
                            viewModel.updateFlags { it.copy(valueOnly = value) }
                        }
                    }

                    SettingsCategory.VOICE -> {
                        SectionTitle("Полный голосовой ввод")
                        SwitchRow("Большая кнопка сверху", state.settings.fullVoiceMode) { value ->
                            viewModel.updateSettings { it.copy(fullVoiceMode = value) }
                        }
                        Text(
                            "Скажите «Отжимания, тридцать» — запись сохранится после паузы, без подтверждающего слова.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        SectionTitle("Триггер без нажатия")
                        SwitchRow("Слушать слово-триггер", state.settings.handsFreeVoice) { value ->
                            if (!value) {
                                viewModel.updateSettings { it.copy(handsFreeVoice = false) }
                            } else if (!VoicePermissions.recognizerAvailable(context)) {
                                scope.launch {
                                    snackbarHostState.showBriefSnackbar(
                                        message = "Системный распознаватель речи недоступен",
                                        informational = false,
                                    )
                                }
                            } else if (VoicePermissions.microphoneGranted(context)) {
                                viewModel.updateSettings { it.copy(handsFreeVoice = true) }
                            } else {
                                voicePermissionsLauncher.launch(VoicePermissions.required().toTypedArray())
                            }
                        }
                        val trigger = state.settings.voiceTrigger.ifBlank { "запиши" }
                        if (state.settings.handsFreeVoice) {
                            Text(
                                "Слушает «$trigger» в фоне и сам начинает запись. " +
                                    "Аудио обрабатывает системный распознаватель, приложение его не записывает.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = state.settings.voiceTrigger,
                                onValueChange = { viewModel.updateSettings { s -> s.copy(voiceTrigger = it) } },
                                label = { Text("Слово-триггер") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Фраза: «$trigger, отжимания, тридцать» — после паузы. " +
                                "Начальное «$trigger» можно не говорить, если нажали кнопку.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        SectionTitle("В поле ввода")
                        OutlinedTextField(
                            value = state.settings.voiceCommand,
                            onValueChange = { value ->
                                viewModel.updateSettings { s -> s.copy(voiceCommand = value) }
                            },
                            label = { Text("Команда в поле ввода") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Для нижней шторки: скажите число и это слово прямо в поле — сохранится без нажатия. " +
                                "Пустое поле выключает команду.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    SettingsCategory.ITEMS -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Упражнения и привычки", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = hapticClick {
                                editorTarget = null
                                editorOpen = true
                            }) { Text("+ Добавить") }
                        }
                        state.items.forEachIndexed { index, item ->
                            Card(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                shape = MaterialTheme.shapes.small,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleLarge)
                                        val subtitle = buildString {
                                            append(item.measurement.displayName())
                                            item.equipment.describe(item.defaultWeightKg)?.let {
                                                append(" · $it")
                                            }
                                            if (item.goal.hasGoal) append(" · цель ${item.goal.target}")
                                            if (item.archived) append(" · в архиве")
                                        }
                                        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = hapticClick { viewModel.moveItem(item.id, -1) },
                                        enabled = index > 0,
                                    ) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Выше") }
                                    IconButton(
                                        onClick = hapticClick { viewModel.moveItem(item.id, 1) },
                                        enabled = index < state.items.lastIndex,
                                    ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Ниже") }
                                    IconButton(onClick = hapticClick {
                                        editorTarget = item
                                        editorOpen = true
                                    }) { Icon(Icons.Filled.Edit, contentDescription = "Изменить") }
                                    TextButton(onClick = hapticClick { viewModel.setArchived(item.id, !item.archived) }) {
                                        Text(if (item.archived) "Вернуть" else "В архив")
                                    }
                                    IconButton(onClick = hapticClick { deleteTarget = item.id }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Удалить")
                                    }
                                }
                            }
                        }
                    }

                    SettingsCategory.WORKOUT -> {
                        WorkoutSettingsSection(
                            settings = state.settings,
                            items = state.items,
                            plan = state.workoutPlan,
                            onUpdateSettings = viewModel::updateSettings,
                            onSavePlanItem = viewModel::saveWorkoutPlanItem,
                            onDeletePlanItem = viewModel::deleteWorkoutPlanItem,
                            onMovePlanItem = viewModel::moveWorkoutPlanItem,
                        )
                    }

                    SettingsCategory.FEEL -> {
                        SectionTitle("Ощущения и тема")
                        SwitchRow("Жидкое стекло", state.settings.glassDesign) { value ->
                            viewModel.updateSettings { it.copy(glassDesign = value) }
                        }
                        SwitchRow("Анимации", state.settings.animationsEnabled) { value ->
                            viewModel.updateSettings { it.copy(animationsEnabled = value) }
                        }
                        SwitchRow("Информационные сообщения", state.settings.infoMessagesEnabled) { value ->
                            viewModel.updateSettings { it.copy(infoMessagesEnabled = value) }
                        }
                        Text(
                            "Короткие сообщения о сохранении и изменениях. По умолчанию выключены; " +
                                "сообщения с «Отменить» и ошибки показываются всегда.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SwitchRow("Вибрация", state.settings.hapticsEnabled) { value ->
                            viewModel.updateSettings { it.copy(hapticsEnabled = value) }
                        }
                        SwitchRow("Тёмная тема", state.settings.darkTheme) { value ->
                            viewModel.updateSettings { it.copy(darkTheme = value) }
                        }
                    }

                    SettingsCategory.DATA -> {
                        SectionTitle("Статистика")
                        SwitchRow("Редактирование записей", flags.allowStatsEditing) { value ->
                            viewModel.updateFlags { it.copy(allowStatsEditing = value) }
                        }
                        Text(
                            "Позволяет менять и удалять записи за прошлые дни на вкладке «Статистика».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(18.dp))
                        SectionTitle("Бэкап и восстановление")
                        Button(
                            onClick = hapticClick {
                                backupExportLauncher.launch("quickworkout-backup-${LocalDate.now()}.json")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Экспорт бэкапа") }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = hapticClick { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Восстановить из файла") }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = hapticClick { exportLauncher.launch("quickworkout.csv") },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Экспорт CSV") }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = hapticClick { confirmClear = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Удалить все данные") }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Локально на устройстве. Авто-бэкап включён.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (editorOpen) {
        ItemEditorSheet(
            item = editorTarget,
            onDismiss = { editorOpen = false },
            onSave = { item ->
                viewModel.saveItem(item)
                editorOpen = false
            },
        )
    }

    deleteTarget?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить навсегда?") },
            text = { Text("История этого элемента будет удалена без возможности восстановления.") },
            confirmButton = {
                TextButton(onClick = hapticClick {
                    viewModel.delete(id)
                    deleteTarget = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = hapticClick { deleteTarget = null }) { Text("Отмена") }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить всё?") },
            text = { Text("Все упражнения, привычки и записи будут удалены.") },
            confirmButton = {
                TextButton(onClick = hapticClick {
                    viewModel.clearAll()
                    confirmClear = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = hapticClick { confirmClear = false }) { Text("Отмена") }
            },
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Восстановить бэкап?") },
            text = {
                Text(
                    "Текущие упражнения, привычки, цели, записи и настройки будут " +
                        "заменены данными из файла.",
                )
            },
            confirmButton = {
                TextButton(onClick = hapticClick {
                    viewModel.restoreBackup(uri)
                    restoreUri = null
                }) { Text("Восстановить") }
            },
            dismissButton = {
                TextButton(onClick = hapticClick { restoreUri = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SwitchRow(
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
