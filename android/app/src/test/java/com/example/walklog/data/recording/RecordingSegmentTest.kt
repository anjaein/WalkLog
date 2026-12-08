package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

class RecordingSegmentTest {

    private val seoul = TimeZone.getTimeZone("Asia/Seoul")

    private fun at(hour: Int, minute: Int = 0, day: Int = 8): Long = GregorianCalendar(seoul).apply {
        clear()
        set(2026, 11, day, hour, minute)
    }.timeInMillis

    private fun point(recordedAt: Long, segment: Int = 0) = RoutePoint(37.5, 127.0, recordedAt, segment, 5.0)

    @Test
    fun startSegment_firstOfTheDayIsZero() {
        val started = startSegment(at(9), emptyList(), seoul)
        assertEquals(0, started.segment)
        assertEquals(at(9), started.startedAt)
        assertEquals(at(0, day = 9), started.endsAt)
    }

    @Test
    fun startSegment_continuesAfterTheLastSegment() {
        val today = listOf(point(at(7), segment = 0), point(at(8), segment = 2), point(at(8, 30), segment = 1))
        assertEquals(3, startSegment(at(9), today, seoul).segment)
    }

    @Test
    fun decide_dropsFixesTakenBeforeTheStart() {
        val started = startSegment(at(9), emptyList(), seoul)
        assertEquals(FixDecision.Skip, started.decide(point(at(9) - 1), now = at(9, 1)))
    }

    @Test
    fun decide_keepsNewFixesInThisSegment() {
        val started = startSegment(at(9), listOf(point(at(7), segment = 4)), seoul)
        assertEquals(FixDecision.Keep(point(at(9, 1), segment = 5)), started.decide(point(at(9, 1)), now = at(9, 1)))
        assertEquals(FixDecision.Keep(point(at(9), segment = 5)), started.decide(point(at(9)), now = at(9)))
    }

    @Test
    fun decide_endsAtMidnight() {
        val started = startSegment(at(23, 50), emptyList(), seoul)
        assertEquals(FixDecision.End, started.decide(point(at(23, 59)), now = at(0, day = 9)))
    }
}
