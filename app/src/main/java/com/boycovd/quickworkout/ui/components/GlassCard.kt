package com.boycovd.quickworkout.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.ui.theme.LocalGlassDesign
import com.boycovd.quickworkout.ui.theme.NeonCyan
import com.boycovd.quickworkout.ui.util.hapticClickable
import com.boycovd.quickworkout.ui.util.pressFeedback

/**
 * Card that switches into a layered, translucent "liquid glass" look when the
 * user enables it. The standard solid surface is used otherwise.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlassDesign.current
    val clickable = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        modifier
            .pressFeedback(interactionSource)
            .hapticClickable(interactionSource = interactionSource, onClick = onClick)
    } else {
        modifier
    }

    if (!glass) {
        Card(
            modifier = clickable,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            content()
        }
        return
    }

    Box(
        clickable
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = NeonCyan.copy(alpha = 0.05f),
                spotColor = NeonCyan.copy(alpha = 0.14f),
            )
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.035f),
                        NeonCyan.copy(alpha = 0.04f),
                    ),
                ),
                shape = shape,
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.08f),
                        NeonCyan.copy(alpha = 0.16f),
                    ),
                ),
                shape = shape,
            )
            .clip(shape),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.38f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            NeonCyan.copy(alpha = 0.20f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        content()
    }
}
