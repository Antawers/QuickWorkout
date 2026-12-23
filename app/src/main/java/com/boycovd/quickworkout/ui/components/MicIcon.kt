package com.boycovd.quickworkout.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Lightweight microphone icon (material-icons-core has no Mic). */
val MicIcon: ImageVector = ImageVector.Builder(
    name = "QuickWorkoutMic",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(12f, 2f)
        curveTo(9.8f, 2f, 8f, 3.8f, 8f, 6f)
        lineTo(8f, 12f)
        curveTo(8f, 14.2f, 9.8f, 16f, 12f, 16f)
        curveTo(14.2f, 16f, 16f, 14.2f, 16f, 12f)
        lineTo(16f, 6f)
        curveTo(16f, 3.8f, 14.2f, 2f, 12f, 2f)
        close()
    }
    path(fill = SolidColor(Color.Black)) {
        moveTo(11f, 16f)
        lineTo(13f, 16f)
        lineTo(13f, 20f)
        lineTo(11f, 20f)
        close()
        moveTo(8f, 20f)
        lineTo(16f, 20f)
        lineTo(16f, 22f)
        lineTo(8f, 22f)
        close()
    }
}.build()
