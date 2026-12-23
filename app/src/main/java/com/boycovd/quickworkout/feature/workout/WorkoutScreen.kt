package com.boycovd.quickworkout.feature.workout

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boycovd.quickworkout.core.domain.WorkoutVoiceParser
import com.boycovd.quickworkout.core.domain.calculator.WorkoutSummary
import com.boycovd.quickworkout.core.domain.calculator.formatDuration
import com.boycovd.quickworkout.core.model.Equipment
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.WorkoutPhase
import com.boycovd.quickworkout.core.model.WorkoutPlanEntry
import com.boycovd.quickworkout.core.model.WorkoutSession
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.core.model.elapsedWorkSeconds
import com.boycovd.quickworkout.core.model.formatWeightKg
import com.boycovd.quickworkout.core.model.remainingSeconds
import com.boycovd.quickworkout.feature.dashboard.VoiceInput
import com.boycovd.quickworkout.feature.dashboard.rememberVoiceInput
import com.boycovd.quickworkout.ui.components.AppSnackbarHost
import com.boycovd.quickworkout.ui.components.MicIcon
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import com.boycovd.quickworkout.ui.util.LocalHaptics
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.showBriefSnackbar
import kotlinx.coroutines.flow.collect
import java.util.Locale

@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val snackbarHostState = remember { SnackbarHostState() }
    val infoMessagesEnabled by rememberUpdatedState(LocalInfoMessagesEnabled.current)
    var weightDialogOpen by rememberSaveable { mutableStateOf(false) }
    var finishConfirm by rememberSaveable { mutableStateOf(false) }

    // Screen stays on only while a workout is actively running.
    val keepScreenOn = state.isActive
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WorkoutEvent.Message -> snackbarHostState.showBriefSnackbar(
                    message = event.text,
                    infoMessagesEnabled = infoMessagesEnabled,
                    informational = !event.isError,
                )
            }
        }
    }

    val context = LocalContext.current
    val cuePlayer = remember { WorkoutCuePlayer(context) }
    DisposableEffect(cuePlayer) {
        onDispose { cuePlayer.release() }
    }
    val currentSettings by rememberUpdatedState(state.settings)
    LaunchedEffect(cuePlayer) {
        viewModel.cues.collect { cue ->
            val s = currentSettings
            cuePlayer.play(
                cue = cue,
                sound = s.workoutSoundEnabled,
                vibration = s.workoutVibrationEnabled,
            )
        }
    }

    val currentState by rememberUpdatedState(state)
    val voice = rememberVoiceInput { result ->
        if (result.text.isBlank()) return@rememberVoiceInput
        val command = WorkoutVoiceParser.parse(result.text)
        val timed = currentState.session?.currentEntry?.isTimed == true
        when {
            command.isCommand -> viewModel.completeByVoice(command.amount)
            !timed && result.number != null -> viewModel.completeByVoice(result.number)
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { AppSnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            val session = state.session
            when {
                session == null -> WorkoutPreview(
                    state = state,
                    onStart = {
                        haptics.tap()
                        viewModel.startWorkout()
                    },
                    onOpenSettings = {
                        haptics.tap()
                        onOpenSettings()
                    },
                    onMove = { id, dir -> viewModel.movePlanItem(id, dir) },
                )

                session.phase == WorkoutPhase.FINISHED -> WorkoutSummaryContent(
                    summary = state.summary,
                    session = session,
                    onDone = {
                        haptics.tap()
                        viewModel.resetWorkout()
                    },
                    onUndo = {
                        haptics.tap()
                        viewModel.undoLast()
                    },
                    onOpenSettings = {
                        haptics.tap()
                        onOpenSettings()
                    },
                )

                else -> WorkoutActiveContent(
                    state = state,
                    session = session,
                    voice = voice,
                    viewModel = viewModel,
                    onFinishRequest = { finishConfirm = true },
                    onWeightDialog = { weightDialogOpen = true },
                )
            }
        }
    }

    val weightItem = state.session?.currentItem?.takeIf { it.equipment != Equipment.NONE }
    val running = state.session?.isRunning == true
    LaunchedEffect(weightItem?.id, running) {
        if (weightItem == null || !running) weightDialogOpen = false
    }
    LaunchedEffect(running) {
        if (!running) finishConfirm = false
    }

    if (weightDialogOpen && weightItem != null && running) {
        val currentWeight = state.session?.currentWeightKg
        WorkoutWeightDialog(
            itemName = weightItem.name,
            currentWeight = currentWeight,
            onDismiss = { weightDialogOpen = false },
            onSave = { kg ->
                viewModel.changeWeight(kg)
                weightDialogOpen = false
            },
        )
    }

    if (finishConfirm && running) {
        AlertDialog(
            onDismissRequest = { finishConfirm = false },
            title = { Text("Завершить тренировку?") },
            text = {
                Text(
                    "Уже выполненные подходы сохранятся в истории. " +
                        "Оставшиеся подходы и упражнения будут пропущены.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        finishConfirm = false
                        viewModel.finishEarly()
                    },
                ) { Text("Завершить") }
            },
            dismissButton = {
                TextButton(onClick = { finishConfirm = false }) { Text("Продолжить") }
            },
        )
    }
}

@Composable
private fun WorkoutPreview(
    state: WorkoutUiState,
    onStart: () -> Unit,
    onOpenSettings: () -> Unit,
    onMove: (Long, Int) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Моя тренировка", style = MaterialTheme.typography.headlineLarge)
            TextButton(onClick = onOpenSettings) { Text("Изменить") }
        }
        val totalSets = state.plan.sumOf { it.plan.sets }
        if (state.plan.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("План пока пуст", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Добавьте упражнения в разделе «Настройки → Тренировка»: " +
                            "укажите подходы и цель в повторениях или секундах.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Настроить тренировку") }
                }
            }
            return@Column
        }

        Spacer(Modifier.height(4.dp))
        Text(
            "${state.plan.size} упр. · $totalSets подх. · отдых ${state.settings.workoutRestSeconds} сек",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(14.dp))

        state.plan.forEachIndexed { index, entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonCyan,
                        modifier = Modifier.width(28.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(entry.item.name, style = MaterialTheme.typography.titleLarge)
                        val subtitle = buildString {
                            append(entry.prescription)
                            entry.equipmentLabel?.let { append(" · $it") }
                        }
                        Text(
                            subtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { onMove(entry.plan.id, -1) },
                            enabled = index > 0,
                        ) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Выше")
                        }
                        IconButton(
                            onClick = { onMove(entry.plan.id, 1) },
                            enabled = index < state.plan.lastIndex,
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Ниже")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text("Начать тренировку", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Во время тренировки экран не выключается, а выполненные подходы " +
                "сразу сохраняются в общую историю.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WorkoutActiveContent(
    state: WorkoutUiState,
    session: WorkoutSession,
    voice: VoiceInput,
    viewModel: WorkoutViewModel,
    onFinishRequest: () -> Unit,
    onWeightDialog: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val entry = session.currentEntry ?: return
    val phase = session.phase
    val nowMono = state.nowMono
    val remaining = session.remainingSeconds(nowMono)
    val elapsed = session.elapsedWorkSeconds(nowMono)

    var lastCompleted by remember { mutableStateOf(session.completed.size) }
    var showAdded by remember { mutableStateOf(false) }
    LaunchedEffect(session.completed.size) {
        if (session.completed.size > lastCompleted) {
            showAdded = true
            kotlinx.coroutines.delay(600)
            showAdded = false
        }
        lastCompleted = session.completed.size
    }
    val addedScale by animateFloatAsState(targetValue = if (showAdded) 1f else 0.7f, label = "addedScale")
    val addedAlpha by animateFloatAsState(targetValue = if (showAdded) 1f else 0f, label = "addedAlpha")

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Header: progress and early finish.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                val phaseLabel = when (phase) {
                    WorkoutPhase.PREPARE -> "Подготовка"
                    WorkoutPhase.WORK -> "Выполнение"
                    WorkoutPhase.REST -> "Отдых"
                    else -> ""
                }
                Text(
                    phaseLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonCyan,
                )
                Text(
                    "Упражнение ${session.exerciseIndex + 1} из ${session.plan.size} · " +
                        "подход ${session.currentSetNumber} из ${session.currentSetsTotal}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = {
                    haptics.tap()
                    onFinishRequest()
                },
            ) { Text("Завершить", color = MaterialTheme.colorScheme.error) }
        }
        val totalSets = session.totalSets.coerceAtLeast(1)
        LinearProgressIndicator(
            progress = { session.completed.size.toFloat() / totalSets },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✓ Подход записан",
                color = NeonMint,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.graphicsLayer {
                    alpha = addedAlpha
                    scaleX = addedScale
                    scaleY = addedScale
                },
            )
        }
        Spacer(Modifier.height(4.dp))

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            when (phase) {
                WorkoutPhase.PREPARE -> PreparePhase(
                    session = session,
                    entry = entry,
                    remaining = remaining ?: 0,
                    state = state,
                    onWeightDialog = onWeightDialog,
                    viewModel = viewModel,
                )

                WorkoutPhase.REST -> RestPhase(
                    session = session,
                    entry = entry,
                    remaining = remaining ?: 0,
                    viewModel = viewModel,
                )

                WorkoutPhase.WORK -> if (entry.isTimed) {
                    TimedWorkPhase(
                        state = state,
                        session = session,
                        entry = entry,
                        remaining = remaining ?: 0,
                        elapsed = elapsed,
                        voice = voice,
                        viewModel = viewModel,
                        onWeightDialog = onWeightDialog,
                        phase = phase,
                    )
                } else {
                    RepsWorkPhase(
                        state = state,
                        session = session,
                        entry = entry,
                        voice = voice,
                        viewModel = viewModel,
                        onWeightDialog = onWeightDialog,
                        phase = phase,
                    )
                }

                else -> Unit
            }
        }

        // Footer with undo/skip actions, always visible.
        if (session.canUndo) {
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    viewModel.undoLast()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) { Text("Отменить последний подход") }
        }
        if (phase == WorkoutPhase.WORK || phase == WorkoutPhase.PREPARE) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        haptics.tap()
                        viewModel.skipSet()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Пропустить подход") }
                TextButton(
                    onClick = {
                        haptics.tap()
                        viewModel.skipExercise()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Пропустить упражнение") }
            }
        } else if (phase == WorkoutPhase.REST) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        haptics.tap()
                        viewModel.skipRest()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Пропустить отдых") }
                TextButton(
                    onClick = {
                        haptics.tap()
                        viewModel.skipExercise()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Пропустить упражнение") }
            }
        }
    }
}

@Composable
private fun ExerciseHeading(
    entry: WorkoutPlanEntry,
    session: WorkoutSession,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            entry.item.name,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        val subtitle = buildString {
            append("Подход ${session.currentSetNumber} из ${entry.plan.sets} · ")
            if (entry.isTimed) {
                append("${entry.plan.target} сек")
                if (session.workExtraSeconds > 0 && session.phase == WorkoutPhase.WORK) {
                    append(" (+${session.workExtraSeconds} сек)")
                }
            } else {
                append("цель ${entry.plan.target} ${entry.item.unitLabel}")
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PreparePhase(
    session: WorkoutSession,
    entry: WorkoutPlanEntry,
    remaining: Int,
    state: WorkoutUiState,
    onWeightDialog: () -> Unit,
    viewModel: WorkoutViewModel,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Приготовьтесь", style = MaterialTheme.typography.titleLarge, color = NeonCyan)
        Spacer(Modifier.height(8.dp))
        ExerciseHeading(entry, session)
        Spacer(Modifier.height(10.dp))
        Text(
            remaining.coerceAtLeast(0).toString(),
            fontSize = 92.sp,
            fontWeight = FontWeight.Bold,
            color = NeonCyan,
        )
        Text(
            "Сейчас начнётся подход на время",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        if (entry.item.equipment != Equipment.NONE) {
            WeightSection(
                state = state,
                session = session,
                entry = entry,
                onSelect = viewModel::changeWeight,
                onOther = onWeightDialog,
            )
        }
        LastResultHint(state, entry)
    }
}

@Composable
private fun RepsWorkPhase(
    state: WorkoutUiState,
    session: WorkoutSession,
    entry: WorkoutPlanEntry,
    voice: VoiceInput,
    viewModel: WorkoutViewModel,
    onWeightDialog: () -> Unit,
    phase: WorkoutPhase,
) {
    val haptics = LocalHaptics.current
    var amountText by rememberSaveable(session.exerciseIndex, session.setIndex) {
        mutableStateOf("")
    }
    val parsed = amountText.toIntOrNull()?.takeIf { it > 0 }
    val isCheck = entry.item.measurement == MeasurementType.CHECK

    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ExerciseHeading(entry, session)
        Spacer(Modifier.height(14.dp))
        if (isCheck) {
            Text(
                "Отметьте выполнение подхода",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            OutlinedTextField(
                value = amountText,
                onValueChange = { value ->
                    if (value.length <= 4 && value.all(Char::isDigit)) amountText = value
                },
                label = { Text("Повторений") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        val doneInteraction = remember { MutableInteractionSource() }
        val donePressed by doneInteraction.collectIsPressedAsState()
        val doneScale by animateFloatAsState(targetValue = if (donePressed) 0.96f else 1f, label = "donePress")
        Button(
            onClick = {
                haptics.tap()
                if (isCheck) {
                    viewModel.completeSet(1)
                } else {
                    parsed?.let {
                        viewModel.completeSet(it)
                        amountText = ""
                    }
                }
            },
            enabled = isCheck || parsed != null,
            interactionSource = doneInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .graphicsLayer {
                    scaleX = doneScale
                    scaleY = doneScale
                },
            shape = MaterialTheme.shapes.medium,
        ) { Text("Готово", style = MaterialTheme.typography.titleLarge) }

        Spacer(Modifier.height(8.dp))
        VoiceButton(
            voice = voice,
            label = if (state.settings.workoutVoiceEnabled) {
                "Сказать «готово ${entry.plan.target}»"
            } else {
                "Голосовой ввод"
            },
            paused = phase == WorkoutPhase.REST,
            onBeforeLaunch = { amountText = "" },
        )

        Spacer(Modifier.height(12.dp))
        if (entry.item.equipment != Equipment.NONE) {
            WeightSection(
                state = state,
                session = session,
                entry = entry,
                onSelect = viewModel::changeWeight,
                onOther = onWeightDialog,
            )
            Spacer(Modifier.height(8.dp))
        }
        LastResultHint(state, entry)
    }
}

@Composable
private fun TimedWorkPhase(
    state: WorkoutUiState,
    session: WorkoutSession,
    entry: WorkoutPlanEntry,
    remaining: Int,
    elapsed: Int,
    voice: VoiceInput,
    viewModel: WorkoutViewModel,
    onWeightDialog: () -> Unit,
    phase: WorkoutPhase,
) {
    val haptics = LocalHaptics.current
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ExerciseHeading(entry, session)
        Spacer(Modifier.height(10.dp))
        Text(
            formatClock(remaining),
            fontSize = 76.sp,
            fontWeight = FontWeight.Bold,
            color = if (remaining <= 3) NeonMint else NeonCyan,
        )
        Text(
            "Прошло $elapsed сек · цель ${session.plannedWorkSeconds} сек",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    viewModel.adjustTime(-15)
                },
                modifier = Modifier.weight(1f),
                enabled = session.workExtraSeconds > 0,
            ) { Text("−15 сек") }
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    viewModel.adjustTime(15)
                },
                modifier = Modifier.weight(1f),
            ) { Text("+15 сек") }
        }
        Spacer(Modifier.height(8.dp))
        val doneInteraction = remember { MutableInteractionSource() }
        val donePressed by doneInteraction.collectIsPressedAsState()
        val doneScale by animateFloatAsState(targetValue = if (donePressed) 0.96f else 1f, label = "donePressTimed")
        Button(
            onClick = {
                haptics.tap()
                viewModel.completeSet(null)
            },
            interactionSource = doneInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .graphicsLayer {
                    scaleX = doneScale
                    scaleY = doneScale
                },
            shape = MaterialTheme.shapes.medium,
        ) { Text("Готово досрочно", style = MaterialTheme.typography.titleLarge) }
        Spacer(Modifier.height(8.dp))
        VoiceButton(
            voice = voice,
            label = if (state.settings.workoutVoiceEnabled) {
                "Сказать «готово» — завершить подход"
            } else {
                "Голосовой ввод"
            },
            paused = phase == WorkoutPhase.REST,
        )
        Spacer(Modifier.height(12.dp))
        if (entry.item.equipment != Equipment.NONE) {
            WeightSection(
                state = state,
                session = session,
                entry = entry,
                onSelect = viewModel::changeWeight,
                onOther = onWeightDialog,
            )
            Spacer(Modifier.height(8.dp))
        }
        LastResultHint(state, entry)
    }
}

@Composable
private fun RestPhase(
    session: WorkoutSession,
    entry: WorkoutPlanEntry,
    remaining: Int,
    viewModel: WorkoutViewModel,
) {
    val haptics = LocalHaptics.current
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Отдых", style = MaterialTheme.typography.titleLarge, color = NeonCyan)
        Spacer(Modifier.height(8.dp))
        Text(
            formatClock(remaining),
            fontSize = 84.sp,
            fontWeight = FontWeight.Bold,
            color = NeonCyan,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Дальше: ${entry.item.name}",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        val nextText = buildString {
            append("Подход ${session.currentSetNumber} из ${entry.plan.sets} · ")
            if (entry.isTimed) {
                append("${entry.plan.target} сек")
            } else {
                append("${entry.plan.target} ${entry.item.unitLabel}")
            }
            entry.equipmentLabel?.let { append(" · $it") }
        }
        Text(
            nextText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    viewModel.adjustTime(-15)
                },
                modifier = Modifier.weight(1f),
            ) { Text("−15 сек") }
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    viewModel.adjustTime(15)
                },
                modifier = Modifier.weight(1f),
            ) { Text("+15 сек") }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                haptics.tap()
                viewModel.skipRest()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Пропустить отдых") }
    }
}

@Composable
private fun VoiceButton(
    voice: VoiceInput,
    label: String,
    paused: Boolean = false,
    onBeforeLaunch: () -> Unit = {},
) {
    val haptics = LocalHaptics.current
    val enabled = voice.available && !paused
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "voicePress")
    Button(
        onClick = {
            haptics.tap()
            onBeforeLaunch()
            voice.launch()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = NeonCyan,
            contentColor = androidx.compose.ui.graphics.Color(0xFF121212),
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Icon(MicIcon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(if (enabled) label else "Голосовой ввод приостановлен")
    }
}

@Composable
private fun WeightSection(
    state: WorkoutUiState,
    session: WorkoutSession,
    entry: WorkoutPlanEntry,
    onSelect: (Double?) -> Unit,
    onOther: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val item = entry.item
    val current = session.currentWeightKg
    val presets = remember(item.id, item.defaultWeightKg, state.hints.weights, current) {
        buildList {
            addAll(listOf(12.0, 16.0, 24.0, 32.0))
            item.defaultWeightKg?.let(::add)
            addAll(state.hints.weights)
            current?.let(::add)
        }.filter { it > 0.0 }.distinct().sorted()
    }
    Column(Modifier.fillMaxWidth()) {
        val title = buildString {
            append(item.equipment.title)
            if (current != null) append(" · ${formatWeightKg(current)} кг")
            else append(" · вес не указан")
        }
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            presets.forEach { kg ->
                val selected = current != null && kotlin.math.abs(current - kg) < 0.001
                FilterChip(
                    selected = selected,
                    onClick = {
                        haptics.tap()
                        onSelect(kg)
                    },
                    label = { Text("${formatWeightKg(kg)} кг") },
                )
            }
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    onOther()
                },
            ) { Text("Другое…") }
        }
    }
}

@Composable
private fun LastResultHint(state: WorkoutUiState, entry: WorkoutPlanEntry) {
    val last = state.hints.entries.firstOrNull() ?: return
    val equipment = last.equipment.describe(last.weightKg)?.let { " · $it" }.orEmpty()
    Spacer(Modifier.height(10.dp))
    Text(
        "В прошлый раз: ${last.amount} ${entry.item.unitLabel}$equipment",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WorkoutSummaryContent(
    summary: WorkoutSummary?,
    session: WorkoutSession,
    onDone: () -> Unit,
    onUndo: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (summary == null) return
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Тренировка завершена",
            style = MaterialTheme.typography.headlineLarge,
            color = NeonMint,
        )
        Spacer(Modifier.height(12.dp))

        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    formatDuration(summary.durationMillis),
                    style = MaterialTheme.typography.displayMedium,
                    color = NeonCyan,
                )
                Text("Длительность", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("Подходов: ${summary.setsCompleted} из ${session.totalSets}")
                if (summary.totalReps > 0) {
                    Text("Повторений: ${summary.totalReps}")
                }
                if (summary.totalSeconds > 0) {
                    Text("Время подходов: ${summary.totalSeconds} сек")
                }
                if (summary.hasVolume) {
                    Text("Объём: ${formatWeightKg(summary.totalVolumeKg)} кг")
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        if (summary.exercises.isEmpty()) {
            Text(
                "Ни одного подхода не сохранено.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("Результаты", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            summary.exercises.forEach { exercise ->
                Card(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(exercise.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${exercise.setsCompleted} из ${exercise.plannedSets} подходов",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(6.dp))
                        exercise.sets.forEach { set ->
                            val equipment = set.equipment.describe(set.weightKg)
                                ?.let { " · $it" }.orEmpty()
                            Text(
                                "Подход ${set.setNumber}: ${set.amount} ${set.unitLabel}$equipment",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        exercise.volumeKg?.let { volume ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Объём: ${formatWeightKg(volume)} кг",
                                color = NeonCyan,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        val completedIndexes = session.completed.map { it.planIndex }.toSet()
        val skipped = session.plan.filterIndexed { index, _ -> index !in completedIndexes }
        if (skipped.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Пропущено", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            skipped.forEach { entry ->
                Text(
                    "· ${entry.item.name} (${entry.prescription})",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        if (session.canUndo) {
            OutlinedButton(
                onClick = onUndo,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Отменить последний подход") }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("К тренировке", style = MaterialTheme.typography.titleLarge) }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Настройки тренировки") }
    }
}

@Composable
private fun WorkoutWeightDialog(
    itemName: String,
    currentWeight: Double?,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(currentWeight?.let(::formatWeightKg).orEmpty()) }
    val normalized = text.replace(',', '.').trim()
    val parsed = normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    val valid = normalized.isEmpty() || parsed != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Вес: $itemName") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value ->
                        if (value.length <= 7 && value.all { it.isDigit() || it == ',' || it == '.' }) {
                            text = value
                        }
                    },
                    label = { Text("Вес, кг") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = { Text("Оставьте пустым, чтобы не указывать вес") },
                    isError = !valid,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(if (normalized.isEmpty()) null else parsed) },
                enabled = valid,
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

private fun formatClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
}
