package com.boycovd.quickworkout.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceNumberParserTest {
    @Test
    fun parsesDigits() {
        assertEquals(25, VoiceNumberParser.parse("25"))
        assertEquals(25, VoiceNumberParser.parse("25 раз"))
        assertEquals(100, VoiceNumberParser.parse("сто"))
    }

    @Test
    fun parsesRussianWords() {
        assertEquals(25, VoiceNumberParser.parse("двадцать пять"))
        assertEquals(15, VoiceNumberParser.parse("пятнадцать"))
        assertEquals(342, VoiceNumberParser.parse("триста сорок два"))
    }

    @Test
    fun ignoresExtraWords() {
        assertEquals(30, VoiceNumberParser.parse("тридцать отжиманий"))
        assertEquals(7, VoiceNumberParser.parse("семь раз"))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(VoiceNumberParser.parse("привет"))
        assertNull(VoiceNumberParser.parse("ноль"))
        assertNull(VoiceNumberParser.parse(""))
    }
}
