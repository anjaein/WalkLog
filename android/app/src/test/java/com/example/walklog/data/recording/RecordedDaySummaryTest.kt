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

    // android.net.Uri 는 JVM 테스트에서 만들 수 없다. 규칙은 사진이 있는지만 보므로 빈 칸으로 채운다
    @Suppress("UNCHECKED_CAST")
    private fun photos(count: Int) = arrayOfNulls<RecordedPhoto>(count).asList() as List<RecordedPhoto>

    @Test
    fun stopOutcome_choosesBodyByWalkAndPhotos() {
        assertEquals(RecordingStopOutcome.KEEPS_WALK, recordingStopOutcome(hasWalk = true, hasPhotos = true))
        assertEquals(RecordingStopOutcome.KEEPS_WALK, recordingStopOutcome(hasWalk = true, hasPhotos = false))
        assertEquals(RecordingStopOutcome.DROPS_NO_WALK_WITH_PHOTOS, recordingStopOutcome(hasWalk = false, hasPhotos = true))
        assertEquals(RecordingStopOutcome.DROPS_NO_WALK, recordingStopOutcome(hasWalk = false, hasPhotos = false))
    }

    @Test
    fun stopOutcome_noRecordYet_isNoWalk() {
        assertEquals(RecordingStopOutcome.DROPS_NO_WALK, RecordingState(recording = true).stopOutcome())
    }

    @Test
    fun stopOutcome_photosWithoutWalk_dropsPhotos() {
        val standingStill = List(5) { RoutePoint(37.5, 127.0, it * 4_000L, 0, accuracyMeters = 5.0) }
        val today = DayRecording(0L, standingStill, photos(2))
        assertEquals(RecordingStopOutcome.DROPS_NO_WALK_WITH_PHOTOS, RecordingState(recording = true, today = today).stopOutcome())
    }

    @Test
    fun stopOutcome_looksAtWholeDayNotOnlyCurrentSegment() {
        // 지금 조각은 제자리지만 앞 조각에서 걸었으면 평소대로 남는다
        val standingStill = List(5) { RoutePoint(37.51, 127.0, 3_600_000L + it * 4_000L, 1, accuracyMeters = 5.0) }
        val today = DayRecording(0L, walk(0, 0L, 16) + standingStill, photos(1))
        assertEquals(RecordingStopOutcome.KEEPS_WALK, RecordingState(recording = true, today = today).stopOutcome())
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
