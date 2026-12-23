package com.boycovd.quickworkout.feature.weight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.core.domain.epochDayToDate
import com.boycovd.quickworkout.core.model.WeightEntry
import com.boycovd.quickworkout.ui.theme.MutedText
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import com.boycovd.quickworkout.ui.theme.SurfaceDark

@Composable
fun WeightChart(entries: List<WeightEntry>, modifier: Modifier = Modifier) {
    val sorted = entries.sortedBy { it.epochDay }
    if (sorted.isEmpty()) {
        Text(
            "Пока нет записей о весе",
            color = MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }

    val min = sorted.minOf { it.weightKg }
    val max = sorted.maxOf { it.weightKg }
    val span = (max - min).coerceAtLeast(0.5)
    val top = max + span * 0.15
    val bottom = min - span * 0.15

    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .width(52.dp)
                    .height(180.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(String.format("%.1f", top), style = MaterialTheme.typography.bodySmall, color = MutedText)
                Text(String.format("%.1f", (top + bottom) / 2), style = MaterialTheme.typography.bodySmall, color = MutedText)
                Text(String.format("%.1f", bottom), style = MaterialTheme.typography.bodySmall, color = MutedText)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .height(180.dp),
            ) {
                val left = 8f
                val right = size.width - 8f
                val topPx = 12f
                val bottomPx = size.height - 12f
                val drawableHeight = bottomPx - topPx

                for (i in 0..3) {
                    val y = topPx + drawableHeight * i / 3f
                    drawLine(
                        color = Color(0xFF2C2C2C),
                        start = Offset(left, y),
                        end = Offset(right, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val points = sorted.mapIndexed { index, entry ->
                    val x = if (sorted.size == 1) {
                        (left + right) / 2f
                    } else {
                        left + (right - left) * index.toFloat() / (sorted.size - 1).toFloat()
                    }
                    val ratio = ((entry.weightKg - bottom) / (top - bottom))
                        .coerceIn(0.0, 1.0)
                        .toFloat()
                    Offset(x, bottomPx - ratio * drawableHeight)
                }

                val area = Path().apply {
                    moveTo(points.first().x, bottomPx)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, bottomPx)
                    close()
                }
                drawPath(
                    path = area,
                    brush = Brush.verticalGradient(
                        listOf(NeonCyan.copy(alpha = 0.35f), Color.Transparent),
                    ),
                )

                val line = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path = line,
                    color = NeonCyan,
                    style = Stroke(width = 3.dp.toPx()),
                )

                points.forEach { point ->
                    drawCircle(color = NeonMint, radius = 5.dp.toPx(), center = point)
                    drawCircle(color = SurfaceDark, radius = 2.dp.toPx(), center = point)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 52.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                epochDayToDate(sorted.first().epochDay).toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
            )
            Text(
                epochDayToDate(sorted.last().epochDay).toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
            )
        }
    }
}
