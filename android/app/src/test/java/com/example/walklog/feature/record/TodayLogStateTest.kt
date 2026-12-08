package com.example.walklog.feature.record

import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.recording.DayRecording
import com.example.walklog.data.recording.RecordedPhoto
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.feature.mypage.toHomeToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayLogStateTest {

    // 위도 0.0001도 ≈ 11m. 4초마다 11m 면 걷는 빠르기다
    private fun walk(segment: Int, startMillis: Long, count: Int, startLat: Double = 37.5) = List(count) { i ->
        RoutePoint(startLat + i * 0.0001, 127.0, startMillis + i * 4_000L, segment, accuracyMeters = 5.0)
    }

    private fun day(points: List<RoutePoint>) = DayRecording(dayStartMillis = 0L, points = points, photos = emptyList())

    @Test
    fun recording_stops() {
        val state = RecordingState(recording = true, today = day(walk(0, 0L, 5)), yesterday = day(walk(0, 0L, 5)))
        assertEquals(RecordingAction.STOP, state.recordingAction())
        assertEquals(RecordingAction.STOP, RecordingState(recording = true).recordingAction())
    }

    @Test
    fun notRecording_alwaysOpensTodayLog_evenWithoutAnyRecord() {
        assertEquals(RecordingAction.TODAY_LOG, RecordingState().recordingAction())
        assertEquals(RecordingAction.TODAY_LOG, RecordingState(today = day(walk(0, 0L, 5))).recordingAction())
        assertEquals(RecordingAction.TODAY_LOG, RecordingState(yesterday = day(walk(0, 0L, 5))).recordingAction())
    }

    @Test
    fun onlyInaccuratePoints_stillOpensTodayLog() {
        val blurry = day(walk(0, 0L, 5).map { it.copy(accuracyMeters = 200.0) })
        assertFalse(blurry.hasWalk)
        assertEquals(RecordingAction.TODAY_LOG, RecordingState(today = blurry, yesterday = blurry).recordingAction())
    }

    // android.net.Uri 는 JVM 테스트에서 만들 수 없다. 규칙은 사진 수만 보므로 빈 칸으로 채운다
    @Suppress("UNCHECKED_CAST")
    private fun photos(count: Int) = arrayOfNulls<RecordedPhoto>(count).asList() as List<RecordedPhoto>

    @Test
    fun photosOnly_todayLogShowsNoRoute() {
        val photoOnly = DayRecording(dayStartMillis = 0L, points = emptyList(), photos = photos(1))
        assertNull(RecordingState(today = photoOnly).toTodayLogUiState().today)
    }

    @Test
    fun todayLog_sumsSegmentsWithoutTheGapBetweenThem() {
        // 다음 조각은 한 시간 뒤 1km 북쪽에서 시작한다. 그 사이 거리 · 시간은 더하지 않는다
        val today = day(walk(0, 0L, 16) + walk(1, 3_600_000L, 16, startLat = 37.51))
        val state = RecordingState(today = today).toTodayLogUiState()

        val walked = checkNotNull(state.today)
        assertEquals(2, walked.route.segments.size)
        assertEquals(2 * 15 * 4_000L, walked.walkedMillis)
        assertTrue(walked.distanceMeters in 300.0..360.0)
        assertNull(state.yesterday)
    }

    @Test
    fun todayLog_dayWithOnlyInaccuratePointsIsNoRecord() {
        val blurry = day(walk(0, 0L, 5).map { it.copy(accuracyMeters = 200.0) })
        assertNull(RecordingState(today = blurry).toTodayLogUiState().today)
    }

    @Test
    fun homeToday_placeOnlyWhileRecording() {
        val today = day(walk(0, 0L, 16) + walk(1, 3_600_000L, 16, startLat = 37.51))

        val idle = RecordingState(today = today, placeName = "망원동").toHomeToday()
        assertFalse(idle.recording)
        assertNull(idle.placeName)
        assertEquals(2, idle.minutes)
        assertEquals(2, idle.route?.segments?.size)

        val walking = RecordingState(recording = true, today = today, placeName = "망원동").toHomeToday()
        assertTrue(walking.recording)
        assertEquals("망원동", walking.placeName)
        assertEquals(2, walking.minutes)
        assertEquals(0, walking.photoCount)
    }

    @Test
    fun homeToday_noRecordHasNoRouteAndBlankPlaceIsHidden() {
        val empty = RecordingState().toHomeToday()
        assertNull(empty.route)
        assertEquals(0, empty.minutes)
        assertEquals(0, empty.photoCount)

        val walking = RecordingState(recording = true, placeName = " ").toHomeToday()
        assertNull(walking.placeName)
        assertNull(walking.route)
        assertEquals(0, walking.minutes)
    }
}
