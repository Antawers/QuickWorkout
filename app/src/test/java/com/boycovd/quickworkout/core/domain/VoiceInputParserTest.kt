package com.boycovd.quickworkout.core.domain

import com.boycovd.quickworkout.core.model.TrackerItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceInputParserTest {
    private val items = listOf(
        TrackerItem(id = 1L, name = "Отжимания"),
        TrackerItem(id = 2L, name = "Подтягивания"),
    )

    @Test
    fun parsesTriggerNameAndAmount() {
        val result = VoiceInputParser.parse("запиши отжимания тридцать", items)
        assertTrue(result.ok)
        assertEquals(1L, result.item?.id)
        assertEquals(30, result.amount)
    }

    @Test
    fun parsesWithoutOptionalTrigger() {
        val result = VoiceInputParser.parse("отжимания 30", items)
        assertTrue(result.ok)
        assertEquals(1L, result.item?.id)
        assertEquals(30, result.amount)
    }

    @Test
    fun parsesReversedOrder() {
        val result = VoiceInputParser.parse("25 подтягивания", items)
        assertTrue(result.ok)
        assertEquals(2L, result.item?.id)
        assertEquals(25, result.amount)
    }

    @Test
    fun parsesCustomTrigger() {
        val result = VoiceInputParser.parse("сохранить отжимания сорок", items, trigger = "сохранить")
        assertTrue(result.ok)
        assertEquals(1L, result.item?.id)
        assertEquals(40, result.amount)
    }

    @Test
    fun parsesSingularPrefix() {
        val result = VoiceInputParser.parse("отжимание двадцать пять", items)
        assertTrue(result.ok)
        assertEquals(1L, result.item?.id)
        assertEquals(25, result.amount)
    }

    @Test
    fun ignoresExtraSpokenWords() {
        val result = VoiceInputParser.parse("отжимания тридцать ок", items)
        assertTrue(result.ok)
        assertEquals(30, result.amount)
    }

    @Test
    fun rejectsUnknownItemOrNumber() {
        assertFalse(VoiceInputParser.parse("приседания тридцать", items).ok)
        assertFalse(VoiceInputParser.parse("отжимания", items).ok)
        assertFalse(VoiceInputParser.parse("запиши", items).ok)
        assertFalse(VoiceInputParser.parse("", items).ok)
    }

    @Test
    fun triggerDetectionIgnoresSubstrings() {
        assertTrue(VoiceInputParser.hasTrigger("запиши отжимания 30", "запиши"))
        assertTrue(VoiceInputParser.hasTrigger("записать отжимания 30", "запиши"))
        assertFalse(VoiceInputParser.hasTrigger("отжимания 30", "запиши"))
        assertFalse(VoiceInputParser.hasTrigger("записываю отжимания 30", "запиши"))
    }
}
