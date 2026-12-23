package com.boycovd.quickworkout.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.model.DashboardSummary
import com.boycovd.quickworkout.core.model.DisplayFlags
import com.boycovd.quickworkout.ui.components.GlassCard
import com.boycovd.quickworkout.ui.components.NeonProgress
import com.boycovd.quickworkout.ui.components.Odometer
import com.boycovd.quickworkout.ui.theme.LocalGlassDesign
import com.boycovd.quickworkout.ui.theme.MutedText
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import com.boycovd.quickworkout.ui.theme.SurfaceDark
import com.boycovd.quickworkout.ui.theme.SurfaceElevated
import kotlin.math.roundToInt

@Composable
fun DashboardSummaryCard(
    summary: DashboardSummary,
    flags: DisplayFlags,
    animationsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassDesign.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (!glass) {
                        Modifier.background(Brush.linearGradient(listOf(SurfaceElevated, SurfaceDark)))
                    } else {
                        Modifier
                    },
                )
                .padding(20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Всего сегодня",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan,
                    )
                    Spacer(Modifier.height(2.dp))
                    Odometer(
                        value = summary.todayTotal,
                        unit = summary.unitLabel,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        animated = animationsEnabled,
                    )
                    Text(
                        "сумма по всем карточкам",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${summary.completedToday} из ${summary.activeItems}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonMint,
                    )
                    Text(
                        "выполнено сегодня",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText,
                    )
                }
            }

            if (flags.showStreak && summary.bestStreak > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Серия: ${summary.bestStreak} дн.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText,
                )
            }

            val goal = summary.yearGoal
            if (flags.showGoals && goal != null && goal > 0) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Цель года: ${summary.goalYearTotal} / $goal ${summary.unitLabel}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text(
                        "${(summary.progress * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonCyan,
                    )
                }
                if (flags.showProgress) {
                    Spacer(Modifier.height(10.dp))
                    NeonProgress(summary.progress, animated = animationsEnabled)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Осталось ${summary.remaining} ${summary.unitLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    if (flags.showPlan) {
                        Text(
                            "План на день: ${summary.dailyPlan}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonCyan,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
