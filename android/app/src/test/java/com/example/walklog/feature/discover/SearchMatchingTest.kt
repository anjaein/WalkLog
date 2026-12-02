package com.example.walklog.feature.discover

import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMatchingTest {

    private fun log(id: String, title: String, place: String = "", createdAt: Long = 0L) = WalkLog(
        id = id,
        authorId = "author1",
        title = title,
        startedAt = 0L,
        endedAt = 0L,
        minutes = 30,
        distanceKm = 1.0,
        place = place,
        visibility = Visibility.PUBLIC,
        createdAt = createdAt,
    )

    private fun ids(logs: List<WalkLog>) = logs.map { it.id }

    @Test
    fun searchLogs_matchesTitleSubstring() {
        val logs = listOf(log("a", "망원시장 지나 강까지"), log("b", "성수 카페 골목"))
        assertEquals(listOf("a"), ids(searchLogs(logs, "망원")))
    }

    @Test
    fun searchLogs_matchesPlace() {
        val logs = listOf(log("a", "해질녘 산책", place = "망원동"), log("b", "아침 산책", place = "연남동"))
        assertEquals(listOf("a"), ids(searchLogs(logs, "망원")))
    }

    @Test
    fun searchLogs_ignoresCaseAndOuterSpaces() {
        val logs = listOf(log("a", "Seoul Forest Loop"))
        assertEquals(listOf("a"), ids(searchLogs(logs, "  seoul FOREST ")))
    }

    @Test
    fun searchLogs_everyWordMustAppearInTitleOrPlace() {
        val logs = listOf(
            log("a", "한강 노을", place = "망원동"),
            log("b", "한강 노을", place = "여의도"),
        )
        assertEquals(listOf("a"), ids(searchLogs(logs, "망원 노을")))
    }

    @Test
    fun searchLogs_blankQuery_isEmpty() {
        assertTrue(searchLogs(listOf(log("a", "망원")), "   ").isEmpty())
    }

    @Test
    fun searchLogs_noMatch_isEmpty() {
        assertTrue(searchLogs(listOf(log("a", "망원 한강")), "망원 벚꽃길").isEmpty())
    }

    @Test
    fun searchLogs_sortsMostRecentFirst() {
        val logs = listOf(
            log("old", "망원 골목", createdAt = 1L),
            log("new", "망원 한강", createdAt = 3L),
            log("mid", "망원 시장", createdAt = 2L),
        )
        assertEquals(listOf("new", "mid", "old"), ids(searchLogs(logs, "망원")))
    }

    @Test
    fun searchLogs_matchesDecomposedHangulTitle() {
        val decomposedTitle = "망원 산책" // '망원 산책'을 자모로 푼 것
        assertEquals(listOf("a"), ids(searchLogs(listOf(log("a", decomposedTitle)), "망원")))
    }

    @Test
    fun searchLogs_splitsWordsOnNoBreakAndFullWidthSpaces() {
        val logs = listOf(
            log("a", "한강 노을", place = "망원동"),
            log("b", "한강 노을", place = "여의도"),
        )
        assertEquals(listOf("a"), ids(searchLogs(logs, "망원\u00A0노을")))
        assertEquals(listOf("a"), ids(searchLogs(logs, "망원\u3000노을")))
    }

    @Test
    fun searchQueryToSubmit_normalizesText() {
        assertEquals("망원 한강", searchQueryToSubmit("  망원   한강 "))
    }

    @Test
    fun searchQueryToSubmit_ignoresEmptyAndBlank() {
        assertNull(searchQueryToSubmit(""))
        assertNull(searchQueryToSubmit("   "))
        assertNull(searchQueryToSubmit("\u3000"))
    }

    @Test
    fun submittedQueryAfterEdit_keepsPreviousSearchWhileTyping() {
        assertEquals("망원", submittedQueryAfterEdit("망원", "망원 한"))
        assertEquals("망원", submittedQueryAfterEdit("망원", "연"))
    }

    @Test
    fun submittedQueryAfterEdit_resetsWhenFieldEmptied() {
        assertEquals("", submittedQueryAfterEdit("망원", ""))
        assertEquals("", submittedQueryAfterEdit("망원", "  "))
    }

    @Test
    fun submittedQueryAfterEdit_doesNotSearchBeforeSubmit() {
        assertEquals("", submittedQueryAfterEdit("", "망원"))
    }
}
