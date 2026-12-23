package com.boycovd.quickworkout.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.domain.VoiceCommand
import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.ui.components.Odometer
import com.boycovd.quickworkout.ui.components.ParticleBurst
import com.boycovd.quickworkout.ui.theme.MutedText
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import com.boycovd.quickworkout.ui.theme.SurfaceElevated
import com.boycovd.quickworkout.ui.util.hapticClick
import com.boycovd.quickworkout.ui.util.hapticClickable
import com.boycovd.quickworkout.ui.util.pressFeedback

@Composable
fun FocusScreen(
    entry: DashboardItem?,
    burstTrigger: Long,
    animationsEnabled: Boolean = true,
    onQuickAdd: (Long) -> Unit,
    onOpenInput: () -> Unit,
    onVoiceAmount: (Int) -> Unit,
    voiceCommand: String,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastVoiceNumber by remember { mutableStateOf<Int?>(null) }
    val voice = rememberVoiceInput { result ->
        val hasCommand = voiceCommand.isNotBlank() && VoiceCommand.matches(result.text, voiceCommand)
        val amount = if (hasCommand) (result.number ?: lastVoiceNumber) else result.number
        if (amount != null && amount > 0) {
            lastVoiceNumber = amount
            onVoiceAmount(amount)
        }
    }
    Box(modifier.fillMaxSize().padding(24.dp)) {
        if (entry == null) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Нет элементов", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("Добавьте упражнение или привычку в настройках", color = MutedText)
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = hapticClick { onSettings() }) { Text("Открыть настройки") }
            }
        } else {
            val item = entry.item
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.name.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                item.equipment.describe(item.defaultWeightKg)?.let { equipmentLabel ->
                    Spacer(Modifier.height(4.dp))
                    Text(equipmentLabel, color = MutedText)
                }
                Spacer(Modifier.height(12.dp))
                Odometer(
                    value = entry.todayTotal,
                    unit = item.unitLabel,
                    style = MaterialTheme.typography.displayLarge,
                    color = NeonCyan,
                    animated = animationsEnabled,
                )
                Text("сегодня", color = MutedText)
                Spacer(Modifier.height(40.dp))

                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(220.dp)
                        .pressFeedback(interactionSource)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(SurfaceElevated, MaterialTheme.colorScheme.surface)),
                        )
                        .hapticClickable(interactionSource = interactionSource) { onQuickAdd(item.id) },
                ) {
                    ParticleBurst(burstTrigger, Modifier.matchParentSize())
                    val label = when {
                        item.measurement == MeasurementType.CHECK && entry.completedToday -> "✓ Готово"
                        item.quickAddAmount != null -> "+${item.quickAddAmount}"
                        else -> "+1"
                    }
                    Text(label, style = MaterialTheme.typography.displayMedium, color = NeonMint)
                }

                Spacer(Modifier.height(16.dp))
                if (item.measurement != MeasurementType.CHECK) {
                    TextButton(onClick = hapticClick { onOpenInput() }) { Text("Ввести число") }
                    TextButton(onClick = hapticClick { voice.launch() }, enabled = voice.available) {
                        Text(
                            if (voice.available) "Голосовой ввод" else "Голосовой ввод недоступен",
                            color = if (voice.available) NeonCyan else MutedText,
                        )
                    }
                    if (voiceCommand.isNotBlank()) {
                        Text(
                            "Число и «$voiceCommand» — без нажатия",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                        )
                    }
                }
            }
        }

        IconButton(onClick = hapticClick { onSettings() }, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Filled.Settings, contentDescription = "Настройки")
        }
    }
}
