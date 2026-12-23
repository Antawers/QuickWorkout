package com.boycovd.quickworkout.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandTest {
    @Test
    fun detectsDefaultCommandAndAliases() {
        assertTrue(VoiceCommand.matches("30 записать", "записать"))
        assertTrue(VoiceCommand.matches("тридцать запиши", "записать"))
        assertTrue(VoiceCommand.matches("30 сохранить", "записать"))
        assertFalse(VoiceCommand.matches("30 готово", "записать"))
    }

    @Test
    fun detectsCustomCommand() {
        assertTrue(VoiceCommand.matches("30 ок", "ок"))
        assertFalse(VoiceCommand.matches("30 сохранить", "ок"))
    }

    @Test
    fun stripsCommand() {
        assertEquals("30", VoiceCommand.strip("30 записать", "записать").trim())
    }

    @Test
    fun emptyCommandIsDisabled() {
        assertFalse(VoiceCommand.matches("30 записать", ""))
    }
}
