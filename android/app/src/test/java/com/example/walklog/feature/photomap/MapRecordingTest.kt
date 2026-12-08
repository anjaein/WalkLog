package com.example.walklog.feature.photomap

import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.recording.DayRecording
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.feature.record.RecordingAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapRecordingTest {
    private val second = 1_000L

    @Test
    fun recordingKeepsSegmentsApartAndEndsAtLastPoint() {
        val today = DayRecording(
            dayStartMillis = 0,
            points = walk(segment = 0, from = 0, lat = 37.55) + walk(segment = 1, from = 3_600, lat = 37.56),
            photos = emptyList(),
        )

        val state = RecordingState(recording = true, today = today).toMapRecording(addingPhotos = false, message = null)

        assertTrue(state.recording)
        assertEquals(2, state.route.segments.size)
        assertEquals(20 * second, state.walkedMillis)
        assertEquals(37.5605, state.position!!.latitude, 1e-9)
    }

    @Test
    fun notRecordingKeepsTodaySummaryButSkipsTheRoute() {
        val today = DayRecording(0, walk(segment = 0, from = 0, lat = 37.55), emptyList())

        val state = RecordingState(recording = false, today = today).toMapRecording(addingPhotos = false, message = null)

        assertFalse(state.recording)
        assertEquals(RecordingAction.TODAY_LOG, state.action)
        assertTrue(state.walkedToday)
        assertEquals(10 * second, state.walkedMillis)
        assertTrue(state.route.segments.isEmpty())
        assertNull(state.position)
    }

    @Test
    fun photosAloneCountAsWalkedToday() {
        assertTrue(walkedToday(distanceMeters = 0.0, photoCount = 1))
        assertFalse(walkedToday(distanceMeters = 0.0, photoCount = 0))
    }

    @Test
    fun noRouteAndNoPhotosIsEmpty() {
        // 정확도가 나쁜 점은 모두 걸러져 남는 길이 없다
        val blurry = walk(segment = 0, from = 0, lat = 37.55).map { it.copy(accuracyMeters = 200.0) }

        assertFalse(RecordingState().toMapRecording(addingPhotos = false, message = null).walkedToday)
        assertFalse(
            RecordingState(today = DayRecording(0, blurry, emptyList())).toMapRecording(addingPhotos = false, message = null).walkedToday,
        )
    }

    // 10초 동안 1초마다 약 5.5m 북쪽으로 걷는다
    private fun walk(segment: Int, from: Long, lat: Double) = (0..10).map { step ->
        RoutePoint(lat + step * 0.00005, 126.9, (from + step) * second, segment, accuracyMeters = 5.0)
    }
}
