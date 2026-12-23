package com.boycovd.quickworkout.ui.util

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SnackbarsTest {
    @Test
    fun infoMessageIsHiddenWhenDisabled() = runTest {
        val host = SnackbarHostState()
        val start = testScheduler.currentTime
        assertNull(host.showBriefSnackbar("Сохранено", infoMessagesEnabled = false))
        assertEquals(0L, testScheduler.currentTime - start)
    }

    @Test
    fun infoMessageDismissesAfterHalfSecond() = runTest {
        val host = SnackbarHostState()
        assertNull(host.showBriefSnackbar("Сохранено", infoMessagesEnabled = true))
        assertEquals(INFO_SNACKBAR_MS, testScheduler.currentTime)
    }

    @Test
    fun actionMessageStaysLongEnoughForUndo() = runTest {
        val host = SnackbarHostState()
        assertNull(
            host.showBriefSnackbar(
                message = "Записано",
                actionLabel = "Отменить",
                infoMessagesEnabled = false,
            ),
        )
        assertEquals(ACTION_SNACKBAR_MS, testScheduler.currentTime)
    }

    @Test
    fun errorMessageIsShownEvenWhenInfoDisabled() = runTest {
        val host = SnackbarHostState()
        assertNull(
            host.showBriefSnackbar(
                message = "Ошибка",
                infoMessagesEnabled = false,
                informational = false,
            ),
        )
        assertEquals(ERROR_SNACKBAR_MS, testScheduler.currentTime)
    }
}
