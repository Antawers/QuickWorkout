package com.boycovd.quickworkout.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.snapFlingBehavior
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boycovd.quickworkout.core.domain.epochDayToDate
import com.boycovd.quickworkout.core.model.CalendarDay
import com.boycovd.quickworkout.core.model.StatChartPage
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.StatsRange
import com.boycovd.quickworkout.core.model.TrackerEntry
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.ui.components.AppSnackbarHost
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.SurfaceElevated
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.hapticClickable
import com.boycovd.quickworkout.ui.util.showBriefSnackbar
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val EntryTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun parseEntryTime(value: String): LocalTime? {
    val text = value.trim()
    if (text.matches(Regex("\\d{4}"))) {
        return runCatching {
            LocalTime.of(text.substring(0, 2).toInt(), text.substring(2).toInt())
        }.getOrNull()
    }
    return runCatching { LocalTime.parse(text, EntryTimeFormatter) }.getOrNull()
}

private data class EntryEditTarget(
    val entry: TrackerEntry?,
    val day: CalendarDay,
    val itemId: Long,
)

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedEpochDay by remember { mutableStateOf<Int?>(null) }
    var editTarget by remember { mutableStateOf<EntryEditTarget?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val infoMessagesEnabled by rememberUpdatedState(LocalInfoMessagesEnabled.current)
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }
    val todayKey = remember { LocalDate.now().toEpochDay().toInt() }
    val selectedDay = selectedEpochDay?.let { day ->
        state.data?.let { data ->
            data.historyCalendar.firstOrNull { it.epochDay == day }
                ?: data.calendar.firstOrNull { it.epochDay == day }
        }
    }
    val canEdit = state.allowStatsEditing

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showBriefSnackbar(
                message = message,
                infoMessagesEnabled = infoMessagesEnabled,
            )
        }
    }

    LaunchedEffect(canEdit) {
        if (!canEdit) editTarget = null
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        val scrollState = rememberScrollState()
        LaunchedEffect(selectedEpochDay) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(padding)
                .padding(16.dp),
        ) {
            Text("Статистика", style = MaterialTheme.typography.headlineLarge)

            // Поиск упражнения
            var searchText by remember { mutableStateOf("") }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = { Text("Поиск упражнения") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                )
                IconButton(onClick = { searchText = "" }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Очистить поиск")
                }
            }
            Spacer(Modifier.height(8.dp))

            if (state.items.isEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("Добавьте упражнение или привычку, чтобы увидеть статистику")
                return@Column
            }

            Spacer(Modifier.height(16.dp))
            var filteredItems = state.items.filter { item ->
                item.name.toLowerCase().contains(searchText.toLowerCase())
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredItems, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == state.selectedItemId,
                        onClick = hapticClick { viewModel.selectItem(item.id); selectedEpochDay = null },
                        label = { Text(item.name) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsRange.entries.forEach { range ->
                    FilterChip(
                        selected = range == state.range,
                        onClick = hapticClick {
                            viewModel.selectRange(range)
                            selectedEpochDay = null
                        },
                        label = {
                            Text(
                                when (range) {
                                    StatsRange.WEEK -> "Неделя"
                                    StatsRange.MONTH -> "Месяц"
                                    StatsRange.YEAR -> "Год"
                                },
                            )
                        },
                    )
                }
            }

            val data = state.data
            if (data == null) {
                Spacer(Modifier.height(32.dp))
                Text("Нет данных по этому элементу")
                return@Column
            }

            Spacer(Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("${data.total} ${data.item.unitLabel}", style = MaterialTheme.typography.displayMedium, color = NeonCyan)
                    Spacer(Modifier.height(6.dp))
                    Text("В среднем: ${data.average} ${data.item.unitLabel}")
                    val trend = if (data.trendPercent > 0) "+${data.trendPercent}%" else "${data.trendPercent}%"
                    Text("Тренд: $trend к прошлому периоду")
                    Text("Серия: ${data.currentStreak} дн. · лучшая: ${data.bestStreak} дн.")
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("График", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            key(state.range, data.item.id) {
                StatsChart(
                    pages = data.chartPages.ifEmpty {
                        listOf(StatChartPage("", data.points))
                    },
                    range = state.range,
                    onSelectDay = { day -> selectedEpochDay = day },
                )
            }

            Spacer(Modifier.height(24.dp))
            Text("Календарь · 35 дней", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val maxDay = data.calendar.maxOfOrNull { it.total }?.coerceAtLeast(1) ?: 1
            data.calendar.chunked(7).forEach { week ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    week.forEach { day ->
                        val alpha = if (day.total == 0) 0f else 0.25f + (day.total.toFloat() / maxDay) * 0.65f
                        val isToday = day.epochDay == todayKey
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.9f else 1f,
                            label = "dayPressScale",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (day.total == 0) SurfaceElevated else NeonCyan.copy(alpha = alpha))
                                .then(
                                    if (isToday) {
                                        Modifier.border(1.5.dp, NeonCyan, RoundedCornerShape(10.dp))
                                    } else {
                                        Modifier
                                    },
                                )
                                .hapticClickable(interactionSource = interactionSource) {
                                    selectedEpochDay = day.epochDay
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = pressScale
                                        scaleY = pressScale
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = epochDayToDate(day.epochDay).dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (day.total > 0) Color(0xFF00262B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            selectedDay?.let { day ->
                Spacer(Modifier.height(14.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "${epochDayToDate(day.epochDay)} · ${day.total} ${data.item.unitLabel}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (day.entries.isEmpty()) {
                            Text(
                                "Записей нет",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        day.entries.forEach { entry ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val equipmentLabel = entry.equipment.describe(entry.weightKg)
                                    ?.let { " · $it" }.orEmpty()
                                Text(
                                    "${timeFormatter.format(Instant.ofEpochMilli(entry.performedAt))} · " +
                                        "+${entry.amount} ${data.item.unitLabel}$equipmentLabel",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (canEdit) {
                                    IconButton(
                                        onClick = hapticClick {
                                            editTarget = EntryEditTarget(entry, day, data.item.id)
                                        },
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Изменить запись")
                                    }
                                    IconButton(onClick = hapticClick { viewModel.deleteEntry(entry.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Удалить запись")
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        if (canEdit) {
                            TextButton(
                                onClick = hapticClick {
                                    editTarget = EntryEditTarget(null, day, data.item.id)
                                },
                            ) {
                                Text("Добавить запись за этот день")
                            }
                        } else {
                            Text(
                                "Чтобы менять записи, включите редактирование в настройках",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (canEdit) editTarget?.let { target ->
        EntryEditDialog(
            target = target,
            unit = state.data?.item?.unitLabel.orEmpty(),
            initialTime = target.entry?.let {
                timeFormatter.format(Instant.ofEpochMilli(it.performedAt))
            } ?: "12:00",
            onDismiss = { editTarget = null },
            onSave = { amount, time ->
                val performedAt = epochDayToDate(target.day.epochDay)
                    .atTime(time)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                viewModel.saveEntry(
                    TrackerEntry(
                        id = target.entry?.id ?: 0L,
                        itemId = target.itemId,
                        amount = amount,
                        performedAt = performedAt,
                        epochDay = target.day.epochDay,
                        equipment = target.entry?.equipment ?: Equipment.NONE,
                        weightKg = target.entry?.weightKg,
                    ),
                )
                editTarget = null
            },
            onDelete = target.entry?.let { entry ->
                {
                    viewModel.deleteEntry(entry.id)
                    editTarget = null
                }
            },
        )
    }
}

@Composable
private fun StatsChart(
    pages: List<StatChartPage>,
    range: StatsRange,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(
        initialPage = pages.lastIndex,
        pageCount = { pages.size },
    )
    val currentPage = pages.getOrNull(pagerState.currentPage) ?: pages.last()

    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = currentPage.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (pages.size > 1) {
                Text(
                    text = "Листайте · ${pagerState.currentPage + 1}/${pages.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = 12.dp,
        ) { pageIndex ->
            val page = pages[pageIndex]
            val onPointClick: (Int) -> Unit = { index ->
                page.points.getOrNull(index)?.epochDay?.let(onSelectDay)
            }
            if (range == StatsRange.MONTH) {
                PointChart(points = page.points, onPointClick = onPointClick)
            } else {
                BarChart(points = page.points, onPointClick = onPointClick)
            }
        }
    }
}

@Composable
private fun EntryEditDialog(
    target: EntryEditTarget,
    unit: String,
    initialTime: String,
    onDismiss: () -> Unit,
    onSave: (Int, LocalTime) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var amount by remember(target) {
        mutableStateOf(target.entry?.amount?.toString().orEmpty())
    }
    var time by remember(target) { mutableStateOf(initialTime) }
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(target) { runCatching { amountFocus.requestFocus() } }

    val parsedAmount = amount.toIntOrNull()
    val parsedTime = parseEntryTime(time)
    val canSave = parsedAmount != null && parsedAmount > 0 && parsedTime != null
    val amountLabel = if (unit.isBlank()) "Количество" else "Количество, $unit"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (target.entry == null) "Новая запись" else "Изменить запись")
        },
        text = {
            Column {
                Text(
                    "Дата: ${epochDayToDate(target.day.epochDay)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { value -> if (value.all { it.isDigit() }) amount = value },
                    label = { Text(amountLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.focusRequester(amountFocus),
                )
                if (amount.isNotEmpty() && (parsedAmount == null || parsedAmount <= 0)) {
                    Text(
                        "Введите число больше 0",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Время (ЧЧ:ММ)") },
                    singleLine = true,
                )
                if (parsedTime == null) {
                    Text(
                        "Формат ЧЧ:ММ или ЧЧММ, например 09:30",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = hapticClick { onSave(parsedAmount!!, parsedTime!!) },
                enabled = canSave,
            ) { Text("Сохранить") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = hapticClick { onDelete() }) { Text("Удалить") }
                }
                TextButton(onClick = hapticClick { onDismiss() }) { Text("Отмена") }
            }
        },
    )
}
