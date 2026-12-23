package com.boycovd.quickworkout.feature.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boycovd.quickworkout.core.model.StatPoint
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import com.boycovd.quickworkout.ui.util.LocalHaptics
import kotlin.math.roundToInt

private val ValueTextStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun BarChart(
    points: List<StatPoint>,
    modifier: Modifier = Modifier,
    color: Color = NeonCyan,
    onPointClick: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val valueColor = MaterialTheme.colorScheme.onSurface
    val zeroColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisStyle = MaterialTheme.typography.bodySmall
    val currentOnClick by rememberUpdatedState(onPointClick)
    val currentHaptics by rememberUpdatedState(LocalHaptics.current)
    val tapModifier = if (onPointClick != null) {
        Modifier.pointerInput(points) {
            detectTapGestures { offset ->
                if (points.isNotEmpty() && size.width > 0) {
                    val slot = size.width.toFloat() / points.size
                    val index = (offset.x / slot).toInt().coerceIn(0, points.lastIndex)
                    currentHaptics.tap()
                    currentOnClick?.invoke(index)
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.fillMaxWidth().height(216.dp).then(tapModifier)) {
        if (points.isEmpty()) return@Canvas
        val axisHeight = measurer.measure("0", axisStyle).size.height.toFloat()
        val topPadding = 26.dp.toPx()
        val bottomPadding = axisHeight + 12.dp.toPx()
        val areaHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val max = points.maxOf { it.value }.coerceAtLeast(1)
        val slot = size.width / points.size
        val barWidth = (slot * 0.58f).coerceAtMost(52.dp.toPx())
        val axisTop = size.height - axisHeight - 2.dp.toPx()

        points.forEachIndexed { index, point ->
            val left = index * slot + (slot - barWidth) / 2f
            val centerX = left + barWidth / 2f
            val barHeight = (point.value.toFloat() / max) * areaHeight
            val barTop = size.height - bottomPadding - barHeight
            if (point.value > 0) {
                drawRoundRect(
                    color = if (index == points.lastIndex) NeonMint else color,
                    topLeft = Offset(left, barTop),
                    size = Size(barWidth, barHeight.coerceAtLeast(3.dp.toPx())),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )
            } else {
                drawRoundRect(
                    color = color.copy(alpha = 0.18f),
                    topLeft = Offset(left, size.height - bottomPadding - 3.dp.toPx()),
                    size = Size(barWidth, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }

            val valueLabel = measurer.measure(point.value.toString(), ValueTextStyle)
            val labelTop = if (point.value > 0) {
                (barTop - valueLabel.size.height - 5.dp.toPx()).coerceAtLeast(0f)
            } else {
                (size.height - bottomPadding - 3.dp.toPx() - valueLabel.size.height - 5.dp.toPx())
                    .coerceAtLeast(0f)
            }
            val labelX = (centerX - valueLabel.size.width / 2f)
                .coerceIn(0f, (size.width - valueLabel.size.width).coerceAtLeast(0f))
            drawText(
                valueLabel,
                color = if (point.value > 0) valueColor else zeroColor,
                topLeft = Offset(labelX, labelTop),
            )

            val axisLabel = measurer.measure(point.label, axisStyle)
            val axisX = (centerX - axisLabel.size.width / 2f)
                .coerceIn(0f, (size.width - axisLabel.size.width).coerceAtLeast(0f))
            drawText(
                axisLabel,
                color = axisColor,
                topLeft = Offset(axisX, axisTop),
            )
        }
    }
}

@Composable
fun PointChart(
    points: List<StatPoint>,
    modifier: Modifier = Modifier,
    color: Color = NeonCyan,
    onPointClick: ((Int) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer()
    val valueColor = MaterialTheme.colorScheme.onSurface
    val zeroColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisStyle = MaterialTheme.typography.bodySmall
    val currentOnClick by rememberUpdatedState(onPointClick)
    val currentHaptics by rememberUpdatedState(LocalHaptics.current)
    val tapModifier = if (onPointClick != null) {
        Modifier.pointerInput(points) {
            detectTapGestures { offset ->
                if (points.isNotEmpty() && size.width > 0) {
                    val inset = 20.dp.toPx()
                    val usableWidth = (size.width - inset * 2f).coerceAtLeast(1f)
                    val step = if (points.size > 1) usableWidth / (points.size - 1) else 0f
                    val index = if (points.size == 1 || step == 0f) {
                        0
                    } else {
                        ((offset.x - inset) / step).roundToInt().coerceIn(0, points.lastIndex)
                    }
                    currentHaptics.tap()
                    currentOnClick?.invoke(index)
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.fillMaxWidth().height(216.dp).then(tapModifier)) {
        if (points.isEmpty()) return@Canvas
        val axisHeight = measurer.measure("0", axisStyle).size.height.toFloat()
        val max = points.maxOf { it.value }.coerceAtLeast(1)
        val topPadding = 26.dp.toPx()
        val bottomPadding = axisHeight + 12.dp.toPx()
        val inset = 20.dp.toPx()
        val usableWidth = (size.width - inset * 2f).coerceAtLeast(1f)
        val step = if (points.size > 1) usableWidth / (points.size - 1) else 0f
        val plotHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val coords = points.mapIndexed { index, point ->
            val x = if (points.size == 1) size.width / 2f else inset + index * step
            val y = topPadding + (1f - point.value.toFloat() / max) * plotHeight
            Offset(x, y)
        }
        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color = color.copy(alpha = 0.9f), style = Stroke(width = 3.dp.toPx()))
        val axisTop = size.height - axisHeight - 2.dp.toPx()
        coords.forEachIndexed { index, point ->
            drawCircle(color = NeonMint, radius = 6.dp.toPx(), center = point)
            val valueLabel = measurer.measure(points[index].value.toString(), ValueTextStyle)
            val textX = (point.x - valueLabel.size.width / 2f)
                .coerceIn(0f, (size.width - valueLabel.size.width).coerceAtLeast(0f))
            val textY = (point.y - valueLabel.size.height - 8.dp.toPx()).coerceAtLeast(0f)
            drawText(
                valueLabel,
                color = if (points[index].value > 0) valueColor else zeroColor,
                topLeft = Offset(textX, textY),
            )

            val axisLabel = measurer.measure(points[index].label, axisStyle)
            val axisX = (point.x - axisLabel.size.width / 2f)
                .coerceIn(0f, (size.width - axisLabel.size.width).coerceAtLeast(0f))
            drawText(
                axisLabel,
                color = axisColor,
                topLeft = Offset(axisX, axisTop),
            )
        }
    }
}
