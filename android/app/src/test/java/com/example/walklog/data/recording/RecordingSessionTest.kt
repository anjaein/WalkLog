package com.example.walklog.data.recording

import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RecordingSessionTest {
    @Test fun restoredRecordingResumesAsAnotherSegmentWithoutCountingProcessDowntime() {
        val original = RecordingSession({ "saved" }, { 100_000L }, { 10_000L })
        original.start()
        original.append(RoutePoint(GeoPoint(37.5, 127.0), 100_000))
        val recovered = RecordingSession({ "new" }, { 200_000L }, { 20_000L })
        recovered.restore(original.state.value.copy(elapsedMillis = 5_000))
        assertFalse(recovered.state.value.isRecording)
        recovered.start()
        recovered.append(RoutePoint(GeoPoint(37.5, 127.0001), 200_000))
        assertEquals("saved", recovered.state.value.sessionId)
        assertEquals(2, recovered.state.value.route.segments.size)
        assertEquals(5_000L, recovered.state.value.elapsedMillis)
    }
    private var wall = 100_000L
    private var elapsed = 10_000L
    private var ids = 0
    private val session = RecordingSession({ "session-${++ids}" }, { wall }, { elapsed })
    private val state get() = session.state.value

    private fun advance(millis: Long) { wall += millis; elapsed += millis }
    private fun fix(east: Double = 0.0, timestamp: Long = wall, accuracy: Double? = 5.0) =
        RoutePoint(GeoPoint(37.5, 127.0 + east / 88_217), timestamp, accuracy)

    @Test fun pendingStartDoesNotClaimToBeRecordingBeforeTheServiceStarts() {
        session.requestStart()
        assertTrue(state.isStarting)
        assertFalse(state.isRecording)
        assertNull(state.sessionId)
        session.start()
        assertTrue(state.isRecording)
        assertFalse(state.isStarting)
        assertEquals(100_000L, state.startedAtMillis)
        assertEquals("session-1", state.sessionId)
    }

    @Test fun clockAndDistanceRemainAvailableWithoutAScreenSubscriber() {
        session.start()
        session.append(fix())
        advance(4_000)
        session.append(fix(5.0))
        advance(300_000)
        session.tick()
        assertEquals(304_000L, state.elapsedMillis)
        assertTrue(state.distanceMeters > 4.9)
        assertTrue(state.isRecording)
    }

    @Test fun repeatedStartDoesNotResetTheSessionOrElapsedTime() {
        session.start()
        advance(4_000)
        session.start()
        session.tick()
        assertEquals("session-1", state.sessionId)
        assertEquals(4_000L, state.elapsedMillis)
    }

    @Test fun wallClockChangesDoNotChangeTheElapsedRecordingTime() {
        session.start()
        wall -= 3_600_000
        elapsed += 5_000
        session.tick()
        assertEquals(5_000L, state.elapsedMillis)
    }

    @Test fun pausingFreezesTimeAndRejectsLateLocations() {
        session.start()
        session.append(fix())
        advance(4_000)
        session.append(fix(5.0))
        session.pause()
        val route = state.route
        advance(60_000)
        session.tick()
        session.append(fix(10.0))
        assertEquals(4_000L, state.elapsedMillis)
        assertSame(route, state.route)
        assertFalse(state.isRecording)
    }

    @Test fun resumingKeepsTheIdAndDoesNotBridgeThePausedGap() {
        session.start()
        session.append(fix())
        advance(4_000)
        session.append(fix(5.0))
        session.pause()
        advance(60_000)
        session.start()
        session.append(fix(100.0))
        advance(4_000)
        session.append(fix(105.0))
        assertEquals("session-1", state.sessionId)
        assertEquals(2, state.route.segments.size)
        assertEquals(8_000L, state.elapsedMillis)
        assertEquals(10.0, state.distanceMeters, 0.1)
        assertNull(state.route.positionAt(130_000))
    }

    @Test fun cachedLocationFromBeforeStartIsIgnored() {
        session.start()
        session.append(fix(timestamp = wall - 1))
        assertTrue(state.route.segments.isEmpty())
    }

    @Test fun resumedRunRejectsThePreviousRunsCachedFix() {
        session.start()
        val old = fix()
        session.append(old)
        session.pause()
        advance(60_000)
        session.start()
        session.append(old)
        assertEquals(1, state.route.segments.size)
    }

    @Test fun inaccuratePointsAndGpsSpikesDoNotAddDistance() {
        session.start()
        session.append(fix())
        advance(4_000)
        session.append(fix(5.0))
        advance(4_000)
        session.append(fix(10_000.0))
        advance(4_000)
        session.append(fix(15.0, accuracy = 100.0))
        assertEquals(5.0, state.distanceMeters, 0.1)
    }

    @Test fun failurePreservesTheRouteAndCanBeResumed() {
        session.start()
        session.append(fix())
        session.pause(RecordingFailure.LOCATION_UNAVAILABLE)
        assertEquals(RecordingFailure.LOCATION_UNAVAILABLE, state.failure)
        assertFalse(state.isRecording)
        session.requestStart()
        session.start()
        assertNull(state.failure)
        assertEquals(1, state.route.segments.size)
    }

    @Test fun clearingAnOldSessionCannotEraseANewRecording() {
        session.start()
        assertFalse(session.clear("some-old-session"))
        assertTrue(state.isRecording)
        assertEquals("session-1", state.sessionId)
    }

    @Test fun savedSessionIsClearedAndTheNextWalkGetsANewId() {
        session.start()
        advance(4_000)
        session.append(fix())
        assertTrue(session.clear("session-1"))
        assertNull(state.sessionId)
        assertEquals(0L, state.elapsedMillis)
        assertTrue(state.route.segments.isEmpty())
        session.start()
        assertEquals("session-2", state.sessionId)
        assertEquals(0L, state.elapsedMillis)
    }

    @Test fun publishedRouteSnapshotsDoNotChangeWhenMoreFixesArrive() {
        session.start()
        session.append(fix())
        val snapshot = state
        advance(4_000)
        session.append(fix(5.0))
        assertEquals(1, snapshot.route.segments.single().size)
        assertEquals(2, state.route.segments.single().size)
    }
}
