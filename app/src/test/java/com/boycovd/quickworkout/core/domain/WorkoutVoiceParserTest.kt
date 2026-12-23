package com.boycovd.quickworkout.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutVoiceParserTest {
    @Test
    fun recognizesReadyVariantsWithNumber() {
        assertEquals(WorkoutVoiceResult(true, 12), WorkoutVoiceParser.parse("готово 12"))
        assertEquals(WorkoutVoiceResult(true, 12), WorkoutVoiceParser.parse("Готова, двенадцать"))
        assertEquals(WorkoutVoiceResult(true, 15), WorkoutVoiceParser.parse("готовы 15 раз"))
        assertEquals(WorkoutVoiceResult(true, 8), WorkoutVoiceParser.parse("я готов восемь"))
    }

    @Test
    fun recognizesReadyWithoutNumber() {
        assertEquals(WorkoutVoiceResult(true, null), WorkoutVoiceParser.parse("готово"))
        assertEquals(WorkoutVoiceResult(true, null), WorkoutVoiceParser.parse("Готова!"))
    }

    @Test
    fun ignoresPhrasesWithoutReadyWord() {
        assertFalse(WorkoutVoiceParser.parse("двенадцать").isCommand)
        assertFalse(WorkoutVoiceParser.parse("").isCommand)
        assertFalse(WorkoutVoiceParser.parse("ещё подход").isCommand)
        assertNull(WorkoutVoiceParser.parse("двенадцать").amount)
    }

    @Test
    fun plainNumberIsNotACommand() {
        val result = WorkoutVoiceParser.parse("пятнадцать")
        assertFalse(result.isCommand)
        assertTrue(result.amount == null)
    }
}
