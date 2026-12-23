package com.boycovd.quickworkout.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.model.DashboardItem
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.core.model.GoalPeriod
import com.boycovd.quickworkout.core.model.MeasurementType
import com.boycovd.quickworkout.core.model.describe
import com.boycovd.quickworkout.ui.components.GlassCard
import com.boycovd.quickworkout.ui.components.NeonProgress
import com.boycovd.quickworkout.ui.components.Odometer
import com.boycovd.quickworkout.ui.theme.MutedText
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.util.hapticClick

@Composable
fun TrackerCard(
    entry: DashboardItem,
    flags: DisplayFlags,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = entry.item
    val showQuickAdd = !flags.valueOnly &&
        item.quickAddAmount != null &&
        item.measurement != MeasurementType.CHECK

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        onClick = onClick,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!flags.valueOnly) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (flags.showStreak && entry.streak > 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${entry.streak} дн.",
                                color = MutedText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }

                Odometer(
                    value = entry.todayTotal,
                    unit = item.unitLabel,
                    style = if (flags.compactCards) MaterialTheme.typography.headlineMedium
                    else MaterialTheme.typography.headlineLarge,
                    color = if (entry.completedToday) NeonCyan else MaterialTheme.colorScheme.onSurface,
                    animated = animationsEnabled,
                )

                if (showQuickAdd) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = hapticClick { onQuickAdd() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "+${item.quickAddAmount}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                        )
                    }
                }
            }

            if (!flags.valueOnly) {
                item.equipment.describe(item.defaultWeightKg)?.let { equipmentLabel ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = equipmentLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (flags.showGoals && item.goal.hasGoal) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (item.goal.period) {
                        GoalPeriod.YEARLY -> "Цель на год: ${item.goal.target} ${item.unitLabel} · ${entry.yearTotal}"
                        GoalPeriod.DAILY -> "Цель на день: ${item.goal.target} ${item.unitLabel}"
                        GoalPeriod.NONE -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (flags.showProgress) {
                    Spacer(Modifier.height(4.dp))
                    NeonProgress(entry.progress, animated = animationsEnabled)
                }
                if (flags.showPlan && item.goal.period == GoalPeriod.YEARLY) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "План на сегодня: ${entry.plan} ${item.unitLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!flags.valueOnly && item.measurement == MeasurementType.CHECK) {
                Spacer(Modifier.height(2.dp))
                Text(
                    if (entry.completedToday) "✓ Сделано сегодня · нажмите, чтобы снять"
                    else "Нажмите, чтобы отметить",
                    color = if (entry.completedToday) NeonCyan else MutedText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
