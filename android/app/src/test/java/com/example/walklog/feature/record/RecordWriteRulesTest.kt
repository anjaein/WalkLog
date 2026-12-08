package com.example.walklog.feature.record

import com.example.walklog.data.model.Visibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordWriteRulesTest {

    @Test
    fun limitTo_keepsShortTextAndCutsLongText() {
        assertEquals("산책", "산책".limitTo(MAX_LOG_TITLE))
        assertEquals("가".repeat(40), "가".repeat(41).limitTo(MAX_LOG_TITLE))
        assertEquals(500, "a".repeat(800).limitTo(MAX_LOG_TEXT).length)
    }

    @Test
    fun limitTo_doesNotSplitAnEmojiInHalf() {
        val text = "a".repeat(39) + "🌸"

        assertEquals("a".repeat(39), text.limitTo(40))
        assertEquals(text, text.limitTo(41))
    }

    @Test
    fun newLogPlace_isTheStartDongOrEmpty() {
        assertEquals("망원동", logPlace(editing = false, typed = "", startDong = " 망원동 "))
        assertEquals("", logPlace(editing = false, typed = "", startDong = null))
    }

    @Test
    fun editedLogPlace_keepsWhatWasTyped() {
        assertEquals("한강공원", logPlace(editing = true, typed = " 한강공원 ", startDong = "망원동"))
        assertEquals("", logPlace(editing = true, typed = "", startDong = "망원동"))
    }

    private val loaded = RecordUiState(title = "아침 산책", text = "맑음", place = "망원동", visibility = Visibility.PUBLIC)
        .let { it.copy(editBaseline = it.logEdit()) }

    @Test
    fun newLog_canAlwaysBeSaved() {
        assertTrue(RecordUiState().hasEdits)
    }

    @Test
    fun editedLog_needsAChange() {
        assertFalse(loaded.hasEdits)
        assertFalse(loaded.copy(title = " 아침 산책 ").hasEdits)
        assertTrue(loaded.copy(title = "저녁 산책").hasEdits)
        assertTrue(loaded.copy(text = "흐림").hasEdits)
        assertTrue(loaded.copy(place = "").hasEdits)
        assertTrue(loaded.copy(visibility = Visibility.PRIVATE).hasEdits)
    }

    @Test
    fun editedLog_changingBackIsNotAChange() {
        val edited = loaded.copy(title = "저녁 산책")

        assertFalse(edited.copy(title = "아침 산책").hasEdits)
    }

    @Test
    fun photoChanges_countAsEdits() {
        // android.net.Uri 는 JVM 테스트에서 만들 수 없어서 견주는 값끼리 본다
        val photos = listOf(PhotoEdit("a.jpg", "", ""), PhotoEdit("b.jpg", "벤치", ""))
        val base = loaded.logEdit().copy(photos = photos)

        assertEquals(base, base.copy(photos = photos.toList()))
        assertTrue(base != base.copy(photos = photos.take(1)))
        assertTrue(base != base.copy(photos = photos + PhotoEdit(null, "", "")))
        assertTrue(base != base.copy(photos = listOf(photos[0], photos[1].copy(note = "쉬어 감"))))
    }
}
