package com.giant8east.photomanager.data.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryRulesTest {

    @Test
    fun addHistoryItem_ignoresBlankAndDeduplicatesToTop() {
        val initial = listOf("C103", "Tifa", "Aerith")
        assertEquals(initial, SearchHistoryRules.add(initial, "   "))
        assertEquals(
            listOf("Tifa", "C103", "Aerith"),
            SearchHistoryRules.add(initial, "  Tifa  ")
        )
    }

    @Test
    fun addHistoryItem_truncatesToMaxSize() {
        val initial = (1..100).map { "item$it" }
        val updated = SearchHistoryRules.add(initial, "newest", maxSize = 100)
        assertEquals(100, updated.size)
        assertEquals("newest", updated.first())
        assertEquals("item99", updated.last())
    }

    @Test
    fun removeHistoryItem_removesExactEntry() {
        val initial = listOf("C103", "Tifa", "Aerith")
        assertEquals(listOf("C103", "Aerith"), SearchHistoryRules.remove(initial, "Tifa"))
    }

    @Test
    fun filterHistoryItems_returnsAllWhenBlankAndPrefersPrefixWithoutExactMatch() {
        val history = listOf("tifa", "my tifa art", "Tifa Collection", "C103")
        assertEquals(history, SearchHistoryRules.filter(history, ""))
        assertEquals(history, SearchHistoryRules.filter(history, "   "))
        assertEquals(
            listOf("Tifa Collection", "my tifa art"),
            SearchHistoryRules.filter(history, "tifa")
        )
    }
}
