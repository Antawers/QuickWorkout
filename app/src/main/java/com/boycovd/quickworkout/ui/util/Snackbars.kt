package com.boycovd.quickworkout.ui.util

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.withTimeoutOrNull

const val INFO_SNACKBAR_MS = 500L
const val ACTION_SNACKBAR_MS = 2600L
const val ERROR_SNACKBAR_MS = 2600L

/** Whether informational snackbars (saved, deleted, moved, etc.) are shown. Off by default. */
val LocalInfoMessagesEnabled = staticCompositionLocalOf { false }

/**
 * Shows a toast-like snackbar and dismisses it quickly.
 * Informational messages disappear after 0.5 s and can be switched off in settings.
 * Action snackbars stay long enough to press Undo, and error messages are always shown.
 */
suspend fun SnackbarHostState.showBriefSnackbar(
    message: String,
    actionLabel: String? = null,
    infoMessagesEnabled: Boolean = false,
    informational: Boolean = actionLabel == null,
    durationMs: Long = when {
        actionLabel != null -> ACTION_SNACKBAR_MS
        informational -> INFO_SNACKBAR_MS
        else -> ERROR_SNACKBAR_MS
    },
): SnackbarResult? {
    if (informational && actionLabel == null && !infoMessagesEnabled) return null
    return withTimeoutOrNull(durationMs) {
        showSnackbar(
            message = message,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Indefinite,
        )
    }
}
