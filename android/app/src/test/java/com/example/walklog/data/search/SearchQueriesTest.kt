package com.example.walklog.data.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueriesTest {

    @Test
    fun normalizeSearchQuery_trimsAndCollapsesSpaces() {
        assertEquals("망원 한강", normalizeSearchQuery("  망원   한강\n"))
    }

    @Test
    fun normalizeSearchQuery_collapsesNoBreakAndFullWidthSpaces() {
        assertEquals("망원 한강", normalizeSearchQuery("\u00A0망원\u00A0\u3000한강\u3000"))
    }

    @Test
    fun normalizeSearchQuery_onlySpecialSpaces_isEmpty() {
        assertEquals("", normalizeSearchQuery("\u3000\u00A0 "))
    }

    @Test
    fun addRecentSearch_treatsFullWidthSpaceAsSameQuery() {
        assertEquals(listOf("망원 한강"), addRecentSearch(listOf("망원 한강"), "망원\u3000한강"))
    }

    @Test
    fun normalizeSearchQuery_composesDecomposedHangul() {
        val decomposed = "망원" // '망원'을 자모로 푼 것
        assertEquals("망원", normalizeSearchQuery(decomposed))
    }

    @Test
    fun addRecentSearch_putsNewQueryFirst() {
        assertEquals(listOf("연남동", "망원"), addRecentSearch(listOf("망원"), "연남동"))
    }

    @Test
    fun addRecentSearch_movesExistingQueryToFront() {
        assertEquals(listOf("단풍", "망원", "연남동"), addRecentSearch(listOf("망원", "단풍", "연남동"), " 단풍 "))
    }

    @Test
    fun addRecentSearch_keepsAtMostMax() {
        val full = (1..MAX_RECENT_SEARCHES).map { "q$it" }
        val next = addRecentSearch(full, "new")
        assertEquals(MAX_RECENT_SEARCHES, next.size)
        assertEquals("new", next.first())
        assertEquals("q${MAX_RECENT_SEARCHES - 1}", next.last())
    }

    @Test
    fun addRecentSearch_ignoresBlank() {
        assertEquals(listOf("망원"), addRecentSearch(listOf("망원"), "   "))
    }

    @Test
    fun removeRecentSearch_removesMatchingQuery() {
        assertEquals(listOf("망원"), removeRecentSearch(listOf("망원", "단풍"), "단풍"))
    }

    @Test
    fun removeRecentSearch_missingQuery_keepsList() {
        assertEquals(listOf("망원"), removeRecentSearch(listOf("망원"), "연남동"))
    }
}
