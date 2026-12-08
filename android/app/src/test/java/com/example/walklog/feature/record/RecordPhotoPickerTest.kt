package com.example.walklog.feature.record

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

class RecordPhotoPickerTest {

    private val seoul = TimeZone.getTimeZone("Asia/Seoul")
    private val newYork = TimeZone.getTimeZone("America/New_York")

    private fun at(zone: TimeZone, year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        GregorianCalendar(zone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private data class Shot(val name: String, val takenAt: Long)

    private val minute = 60_000L

    @Test
    fun dayRange_isMidnightToNextMidnight() {
        val start = at(seoul, 2026, 12, 8)
        assertEquals(start to at(seoul, 2026, 12, 9), photoDayRange(start, seoul))
    }

    @Test
    fun dayRange_followsDaylightSavingDay() {
        // 2026-03-08 뉴욕은 2시가 3시로 건너뛰어 하루가 23시간이다
        val start = at(newYork, 2026, 3, 8)
        val (from, to) = photoDayRange(start, newYork)
        assertEquals(start, from)
        assertEquals(23 * 60 * minute, to - from)
    }

    @Test
    fun split_keepsTenMinutesEitherSideInclusive() {
        val around = at(seoul, 2026, 12, 8, 18, 30)
        val shots = listOf(
            Shot("before-11", around - 11 * minute),
            Shot("before-10", around - 10 * minute),
            Shot("after-3", around + 3 * minute),
            Shot("after-10", around + 10 * minute),
            Shot("after-11", around + 11 * minute),
        )
        val sections = splitAroundTime(shots, around, Shot::takenAt)
        assertEquals(listOf("before-10", "after-3", "after-10"), sections.near.map { it.name })
        assertEquals(listOf("before-11", "after-11"), sections.day.map { it.name })
    }

    @Test
    fun split_ordersBothSectionsByTakenTime() {
        val around = 100 * minute
        val shots = listOf(
            Shot("late", 300 * minute),
            Shot("near-late", 105 * minute),
            Shot("early", 10 * minute),
            Shot("near-early", 95 * minute),
        )
        val sections = splitAroundTime(shots, around, Shot::takenAt)
        assertEquals(listOf("near-early", "near-late"), sections.near.map { it.name })
        assertEquals(listOf("early", "late"), sections.day.map { it.name })
    }

    @Test
    fun toggled_numbersInTapOrderAndCloseGapOnRemove() {
        val picked = emptyList<String>().toggled("a").toggled("b").toggled("c")
        assertEquals(listOf("a", "b", "c"), picked)
        assertEquals(listOf("a", "c"), picked.toggled("b"))
        assertEquals(listOf("a", "c", "b"), picked.toggled("b").toggled("b"))
    }

    @Test
    fun toggled_ignoresTapsBeyondTheLimitButStillRemoves() {
        val full = listOf("a", "b")
        assertEquals(full, full.toggled("c", limit = 2))
        assertEquals(listOf("a"), full.toggled("b", limit = 2))
        assertEquals(emptyList<String>(), emptyList<String>().toggled("a", limit = 0))
    }
}
