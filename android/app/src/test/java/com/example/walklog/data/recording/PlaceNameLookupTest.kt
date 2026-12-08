package com.example.walklog.data.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceNameLookupTest {

    @Test
    fun prefersStructuredField() {
        assertEquals("망원동", pickDongName(listOf("망원동", "마포구", "서울특별시", "123-4"), emptyList()))
        assertEquals("망원1동", pickDongName(listOf("월드컵로", "망원1동", null, null), emptyList()))
    }

    @Test
    fun fallsBackToAddressLineToken() {
        val line = "대한민국 서울특별시 마포구 망원동 123-4"
        assertEquals("망원동", pickDongName(listOf("123-4", "마포구", "서울특별시", null), listOf(line)))
        assertEquals("을지로1가", pickDongName(emptyList(), listOf("대한민국 서울특별시 중구 을지로1가 50")))
        assertEquals("봉평면", pickDongName(emptyList(), listOf("대한민국 강원특별자치도 평창군 봉평면 창동리 1")))
    }

    @Test
    fun roadAddressWithoutDong_isNull() {
        assertNull(pickDongName(listOf("월드컵로", "마포구", "서울특별시", "123"), listOf("대한민국 서울특별시 마포구 월드컵로 123")))
    }

    @Test
    fun buildingNumbersAreNotDong() {
        assertFalse(isDongName("101동"))
        assertFalse(isDongName("동"))
        assertEquals("상암동", pickDongName(emptyList(), listOf("서울특별시 마포구 101동, 상암동")))
    }

    @Test
    fun romanizedDongFromEnglishDevice() {
        assertTrue(isDongName("Mangwon-dong"))
        assertTrue(isDongName("Euljiro1-ga"))
        assertEquals("Mangwon-dong", pickDongName(listOf(null, "Mapo-gu", "Seoul", null), listOf("123-4 Mangwon-dong, Mapo-gu, Seoul, South Korea")))
    }

    @Test
    fun refreshRules() {
        assertTrue(shouldRefreshPlaceName(lastLookupAt = null, now = 0L, movedMeters = null))
        assertFalse(shouldRefreshPlaceName(lastLookupAt = 0L, now = PLACE_REFRESH_INTERVAL_MS - 1, movedMeters = 10.0))
        assertTrue(shouldRefreshPlaceName(lastLookupAt = 0L, now = PLACE_REFRESH_INTERVAL_MS, movedMeters = 10.0))
        assertTrue(shouldRefreshPlaceName(lastLookupAt = 0L, now = 1_000L, movedMeters = PLACE_REFRESH_DISTANCE_METERS))
    }
}
