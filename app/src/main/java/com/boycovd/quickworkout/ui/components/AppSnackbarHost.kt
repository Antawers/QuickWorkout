package com.boycovd.quickworkout.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.boycovd.quickworkout.ui.util.hapticClick

/** Snackbar host with haptic feedback on the action button. */
@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val visuals = data.visuals
        val actionLabel = visuals.actionLabel
        Snackbar(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            action = actionLabel?.let { label ->
                {
                    TextButton(onClick = hapticClick { data.performAction() }) {
                        Text(label)
                    }
                }
            },
            actionOnNewLine = visuals.withDismissAction,
            shape = SnackbarDefaults.shape,
            containerColor = SnackbarDefaults.color,
            contentColor = SnackbarDefaults.contentColor,
            actionContentColor = SnackbarDefaults.actionColor,
            dismissActionContentColor = SnackbarDefaults.dismissActionContentColor,
        ) {
            Text(visuals.message)
        }
    }
}
