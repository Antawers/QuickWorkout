package com.boycovd.quickworkout.ui.util

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.withTimeoutOrNull

const val INFO_SNACKBAR_MS = 1500L
const val ACTION_SNACKBAR_MS = 2600L

/**
 * Shows a toast-like snackbar and dismisses it quickly.
 * Material's default Short duration is ~4 seconds, which feels sluggish for our short messages.
 */
suspend fun SnackbarHostState.showBriefSnackbar(
    message: String,
    actionLabel: String? = null,
    durationMs: Long = if (actionLabel == null) INFO_SNACKBAR_MS else ACTION_SNACKBAR_MS,
): SnackbarResult? = withTimeoutOrNull(durationMs) {
    showSnackbar(
        message = message,
        actionLabel = actionLabel,
        duration = SnackbarDuration.Indefinite,
    )
}
