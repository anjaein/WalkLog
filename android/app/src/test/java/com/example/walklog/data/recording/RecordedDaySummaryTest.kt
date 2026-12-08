package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordedDaySummaryTest {

    // 위도 0.0001도 ≈ 11m. 4초마다 11m 면 걷는 빠르기다
    private fun walk(segment: Int, startMillis: Long, count: Int, startLat: Double = 37.5) = List(count) { i ->
        RoutePoint(startLat + i * 0.0001, 127.0, startMillis + i * 4_000L, segment, accuracyMeters = 5.0)
    }

    @Test
    fun emptyDay_isNoRecord() {
        assertNull(summarizeRecordedDay(emptyList()))
    }

    @Test
    fun dayWithOnlyInaccuratePoints_isNoRecord() {
        val blurry = walk(0, 0L, 5).map { it.copy(accuracyMeters = 200.0) }
        assertNull(summarizeRecordedDay(blurry))
    }

    @Test
    fun segmentsAreSummedButGapBetweenThemIsNotWalked() {
        val first = walk(0, 0L, 16)
        // 다음 조각은 한 시간 뒤 1km 북쪽에서 시작한다. 그 사이 거리 · 시간은 더하지 않는다
        val second = walk(1, 3_600_000L, 16, startLat = 37.51)
        val summary = checkNotNull(summarizeRecordedDay(first + second))

        assertEquals(2 * 15 * 4_000L, summary.walkedMillis)
        assertTrue(summary.distanceMeters in 300.0..360.0)
    }

    @Test
    fun walkedTime_splitsIntoHoursAndMinutes() {
        assertEquals(0 to 0, walkedHoursAndMinutes(59_999L))
        assertEquals(0 to 59, walkedHoursAndMinutes(59 * 60_000L + 59_000L))
        assertEquals(1 to 0, walkedHoursAndMinutes(60 * 60_000L))
        assertEquals(2 to 5, walkedHoursAndMinutes(125 * 60_000L))
        assertEquals(0 to 0, walkedHoursAndMinutes(-1L))
    }
}
