package com.example.walklog.data.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

class RecordingDaysTest {

    private val seoul = TimeZone.getTimeZone("Asia/Seoul")
    private val saoPaulo = TimeZone.getTimeZone("America/Sao_Paulo")

    private fun at(zone: TimeZone, year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        GregorianCalendar(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    @Test
    fun dayKey_usesDeviceZone() {
        val lateNight = at(seoul, 2026, 12, 8, 23, 59)
        assertEquals("2026-12-08", dayKeyOf(lateNight, seoul))
        assertEquals("2026-12-09", dayKeyOf(lateNight + 60_000, seoul))
    }

    @Test
    fun previousDayKey_crossesMonthAndYear() {
        assertEquals("2026-11-30", previousDayKeyOf(at(seoul, 2026, 12, 1, 0, 30), seoul))
        assertEquals("2025-12-31", previousDayKeyOf(at(seoul, 2026, 1, 1, 12), seoul))
    }

    @Test
    fun nextDayStart_isLocalMidnight() {
        val afternoon = at(seoul, 2026, 12, 8, 15)
        assertEquals(at(seoul, 2026, 12, 9), nextDayStartAfter(afternoon, seoul))
        assertEquals(at(seoul, 2026, 12, 8), dayStartOf(afternoon, seoul))
    }

    @Test
    fun nextDayStart_exactlyAtMidnightIsTheFollowingDay() {
        val midnight = at(seoul, 2026, 12, 9)
        assertEquals(at(seoul, 2026, 12, 10), nextDayStartAfter(midnight, seoul))
    }

    @Test
    fun dayStartOfKey_roundTrips() {
        assertEquals(at(seoul, 2026, 12, 8), dayStartOfKey("2026-12-08", seoul))
        assertNull(dayStartOfKey("2026-13-40", seoul))
        assertNull(dayStartOfKey("recording", seoul))
    }

    @Test
    fun dayKeys_sortLikeDates() {
        assertTrue("2026-12-07" < "2026-12-08")
        assertTrue("2026-09-30" < "2026-10-01")
        assertTrue(isDayKey("2026-12-08"))
        assertFalse(isDayKey("2026-12-08.tmp"))
    }

    @Test
    fun dayLengthFollowsDaylightSaving() {
        // 2018-11-04 상파울루는 0시가 1시로 건너뛰었다. 그날은 23시간이다
        val noon = GregorianCalendar(saoPaulo).apply {
            clear()
            set(2018, 10, 4, 12, 0)
        }.timeInMillis
        val start = dayStartOf(noon, saoPaulo)
        val end = nextDayStartAfter(noon, saoPaulo)
        assertEquals("2018-11-04", dayKeyOf(start, saoPaulo))
        assertEquals("2018-11-05", dayKeyOf(end, saoPaulo))
        assertEquals(23 * 60 * 60_000L, end - start)
    }
}
