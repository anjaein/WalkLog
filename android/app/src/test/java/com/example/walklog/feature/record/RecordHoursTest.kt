package com.example.walklog.feature.record

import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.cleanGpsRoute
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordHoursTest {
    private val seoul = TimeZone.getTimeZone("Asia/Seoul")
    // 2026-12-08 00:00 KST
    private val dayStart = 1_796_655_600_000L
    private val hour = 3_600_000L

    @Test
    fun hourBoundsAreWallClockHoursOfTheDay() {
        val bounds = hourBounds(dayStart, seoul)

        assertEquals(DAY_HOURS + 1, bounds.size)
        assertEquals(dayStart, bounds[0])
        assertEquals(dayStart + 18 * hour, bounds[18])
        assertEquals(dayStart + 24 * hour, bounds[24])
    }

    @Test
    fun hourBoundsFollowDaylightSavingShift() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        // 2026-03-08 00:00 EST. 2시에 시계가 3시로 넘어가서 하루가 23시간이다
        val springForward = 1_772_946_000_000L

        val bounds = hourBounds(springForward, newYork)

        assertEquals(springForward + 23 * hour, bounds[24])
        assertEquals(springForward + 17 * hour, bounds[18])
    }

    @Test
    fun walkedHoursMarksHoursWithPoints() {
        val bounds = hourBounds(dayStart, seoul)
        val times = listOf(8 * hour + 5, 12 * hour, 13 * hour + 59 * 60_000, 18 * hour + 31 * 60_000, 19 * hour + 18 * 60_000)
            .map { dayStart + it }

        assertEquals(setOf(8, 12, 13, 18, 19), walkedHours(times, bounds))
        assertEquals(emptySet<Int>(), walkedHours(listOf(dayStart - 1, dayStart + 24 * hour), bounds))
    }

    @Test
    fun defaultHoursIsLastContinuousBlock() {
        assertEquals(HourRange(18, 20), defaultHours(setOf(8, 12, 13, 18, 19)))
        assertEquals(HourRange(12, 14), defaultHours(setOf(8, 12, 13)))
        assertEquals(HourRange(23, 24), defaultHours(setOf(23)))
        assertEquals(EMPTY_DAY_HOURS, defaultHours(emptySet()))
    }

    @Test
    fun startPastEndPushesEndForward() {
        assertEquals(HourRange(20, 21), HourRange(18, 20).withStart(20))
        assertEquals(HourRange(19, 20), HourRange(18, 20).withStart(19))
        assertEquals(HourRange(23, 24), HourRange(18, 20).withStart(30))
    }

    @Test
    fun endBeforeStartPullsStartBack() {
        assertEquals(HourRange(17, 18), HourRange(18, 20).withEnd(18))
        assertEquals(HourRange(18, 22), HourRange(18, 20).withEnd(22))
        assertEquals(HourRange(0, 1), HourRange(18, 20).withEnd(0))
    }

    @Test
    fun photosOutsideRangeAreDropped() {
        assertTrue(takenInRange(100, 100, 200))
        assertTrue(takenInRange(200, 100, 200))
        assertFalse(takenInRange(99, 100, 200))
        assertFalse(takenInRange(201, 100, 200))
        assertTrue(takenInRange(null, 100, 200))
    }

    @Test
    fun nextNeedsWalkInChosenHours() {
        val bounds = hourBounds(dayStart, seoul)
        // 18:10부터 4초마다 11m 씩 걸은 길
        val walkStart = dayStart + 18 * hour + 10 * 60_000
        val day = cleanGpsRoute(List(30) { i -> RoutePoint(GeoPoint(37.5 + i * 0.0001, 127.0), walkStart + i * 4_000L, 5.0) })

        assertTrue(day.cutToHours(HourRange(18, 19), bounds).hasWalk())
        assertTrue(day.cutToHours(HourRange(17, 20), bounds).hasWalk())
        assertFalse(day.cutToHours(HourRange(8, 9), bounds).hasWalk())
        assertFalse(day.cutToHours(HourRange(19, 20), bounds).hasWalk())
        assertFalse(cleanGpsRoute(emptyList()).cutToHours(EMPTY_DAY_HOURS, bounds).hasWalk())
    }
}
