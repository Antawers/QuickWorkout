package com.boycovd.quickworkout.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.theme.NeonMint
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun NeonProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    animated: Boolean = true,
) {
    val animatedValue by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (animated) spring(dampingRatio = 0.65f, stiffness = 220f) else snap(),
        label = "progress",
    )
    Canvas(
        modifier
            .height(if (enabled) 10.dp else 6.dp)
            .clip(RoundedCornerShape(50)),
    ) {
        drawRect(Color(0xFF2C2C2C), size = Size(size.width, size.height))
        val width = size.width * animatedValue
        if (width > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(NeonCyan, NeonMint)),
                size = Size(width, size.height),
            )
        }
    }
}

@Composable
fun Odometer(
    value: Int,
    unit: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val animatedValue by animateFloatAsState(
        targetValue = value.toFloat(),
        animationSpec = if (animated) spring(dampingRatio = 0.7f, stiffness = 260f) else snap(),
        label = "odometer",
    )
    Text(
        text = "${animatedValue.roundToInt()} $unit",
        style = style,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun ParticleBurst(
    trigger: Long,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0L) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
    }
    Canvas(modifier) {
        val p = progress.value
        if (p <= 0f || p >= 1f) return@Canvas
        repeat(12) { index ->
            val angle = index * (2f * Math.PI.toFloat() / 12f)
            val radius = 12f + 80f * p
            drawCircle(
                color = NeonCyan.copy(alpha = 1f - p),
                radius = 4f * (1f - p) + 1f,
                center = androidx.compose.ui.geometry.Offset(
                    center.x + cos(angle) * radius,
                    center.y + sin(angle) * radius,
                ),
            )
        }
    }
}
