package com.boycovd.quickworkout.ui.util

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role

/** Wraps a click callback with the app's tap haptic. */
@Composable
fun hapticClick(onClick: () -> Unit): () -> Unit {
    val haptics = LocalHaptics.current
    return {
        haptics.tap()
        onClick()
    }
}

/** Wraps a switch/value callback with a lighter toggle haptic. */
@Composable
fun hapticToggle(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val haptics = LocalHaptics.current
    return { value ->
        haptics.toggle()
        onChange(value)
    }
}

@Composable
fun Modifier.hapticClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = hapticClickable(
    interactionSource = remember { MutableInteractionSource() },
    enabled = enabled,
    role = role,
    onClick = onClick,
)

@Composable
fun Modifier.hapticClickable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    val haptics = LocalHaptics.current
    return clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
        onClick = {
            haptics.tap()
            onClick()
        },
    )
}

/** Toggleable row/control with the lighter toggle haptic. */
@Composable
fun Modifier.hapticToggleable(
    value: Boolean,
    enabled: Boolean = true,
    role: Role? = Role.Switch,
    onValueChange: (Boolean) -> Unit,
): Modifier {
    val haptics = LocalHaptics.current
    return toggleable(
        value = value,
        interactionSource = remember { MutableInteractionSource() },
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
        onValueChange = { newValue ->
            haptics.toggle()
            onValueChange(newValue)
        },
    )
}

/** Slight shrink while a card is pressed, to give immediate visual feedback. */
@Composable
fun Modifier.pressFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.98f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pressFeedbackScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
