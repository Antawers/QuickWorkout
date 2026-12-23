package com.boycovd.quickworkout.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.TrackerItem
import com.boycovd.quickworkout.ui.components.MicIcon
import com.boycovd.quickworkout.ui.components.ParticleBurst
import com.boycovd.quickworkout.ui.util.LocalHaptics
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.showBriefSnackbar

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenSettings: () -> Unit,
    snackbarHostState: SnackbarHostState,
    externalBurst: Long = 0L,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val infoMessagesEnabled by rememberUpdatedState(LocalInfoMessagesEnabled.current)
    var sheetItem by remember { mutableStateOf<TrackerItem?>(null) }
    var burst by remember { mutableLongStateOf(0L) }
    val fullVoice = rememberVoiceInput { result ->
        if (result.text.isNotBlank()) viewModel.processVoice(result.text)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DashboardEvent.OpenInput -> sheetItem = event.item
                is DashboardEvent.Message -> {
                    val action = if (event.canUndo) "Отменить" else null
                    val result = snackbarHostState.showBriefSnackbar(
                        message = event.text,
                        actionLabel = action,
                        infoMessagesEnabled = infoMessagesEnabled,
                        informational = !event.isError && action == null,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undo()
                }
            }
        }
    }

    val focusEntry = state.items.firstOrNull { it.item.id == state.settings.focusItemId }
        ?: state.items.firstOrNull()
    val burstTrigger = if (state.settings.animationsEnabled) burst + externalBurst else 0L

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        if (state.settings.displayMode == DisplayMode.FOCUS) {
            FocusScreen(
                entry = focusEntry,
                burstTrigger = burstTrigger,
                animationsEnabled = state.settings.animationsEnabled,
                onQuickAdd = { id ->
                    burst++
                    viewModel.quickAdd(id)
                },
                onOpenInput = { sheetItem = focusEntry?.item },
                onVoiceAmount = { amount ->
                    haptics.tap()
                    burst++
                    focusEntry?.item?.let { viewModel.save(it, amount) }
                },
                voiceCommand = state.settings.voiceCommand,
                onSettings = onOpenSettings,
                modifier = Modifier.padding(padding),
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 16.dp + padding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.settings.fullVoiceMode) {
                        item {
                            Button(
                                onClick = {
                                    haptics.tap()
                                    fullVoice.launch()
                                },
                                enabled = fullVoice.available,
                                modifier = Modifier.fillMaxWidth().height(76.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(MicIcon, contentDescription = null)
                                Spacer(Modifier.width(12.dp))
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(
                                        if (fullVoice.available) "Скажите: упражнение, число"
                                        else "Голосовой ввод недоступен",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        "Например: «Отжимания, тридцать» — после паузы",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    if (state.items.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                                Text("Пока пусто. Добавьте упражнение в настройках.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else if (state.settings.effectiveFlags.showSummary) {
                        item {
                            DashboardSummaryCard(
                                summary = state.summary,
                                flags = state.settings.effectiveFlags,
                                animationsEnabled = state.settings.animationsEnabled,
                            )
                        }
                    }
                    items(state.items, key = { it.item.id }) { entry ->
                        TrackerCard(
                            entry = entry,
                            flags = state.settings.effectiveFlags,
                            animationsEnabled = state.settings.animationsEnabled,
                            onClick = {
                                if (entry.item.measurement == MeasurementType.CHECK) {
                                    burst++
                                    viewModel.quickAdd(entry.item.id)
                                } else {
                                    sheetItem = entry.item
                                }
                            },
                            onQuickAdd = {
                                burst++
                                viewModel.quickAdd(entry.item.id)
                            },
                        )
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = hapticClick { onOpenSettings() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Упражнения и настройки")
                        }
                    }
                }
                ParticleBurst(burstTrigger, Modifier.fillMaxSize())
            }
        }
    }

    sheetItem?.let { item ->
        InputSheet(
            item = item,
            voiceCommand = state.settings.voiceCommand,
            onDismiss = { sheetItem = null },
            onSave = { amount ->
                viewModel.save(item, amount)
                sheetItem = null
                burst++
            },
        )
    }
}
