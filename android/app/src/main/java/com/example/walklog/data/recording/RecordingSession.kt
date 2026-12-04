package com.example.walklog.data.recording

import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class RecordingSession(
    private val newId: () -> String,
    private val wallTime: () -> Long,
    private val monotonicTime: () -> Long,
) {
    private val mutableState = MutableStateFlow(RecordingState())
    val state = mutableState.asStateFlow()
    private var completedSegments = emptyList<List<RoutePoint>>()
    private val fixes = mutableListOf<RoutePoint>()
    private var runStartedAt = 0L
    private var runStartedElapsed = 0L
    private var recordedElapsed = 0L

    fun restore(snapshot: RecordingState) {
        if (state.value.sessionId != null) return
        completedSegments = snapshot.route.segments
        recordedElapsed = snapshot.elapsedMillis
        mutableState.value = snapshot.copy(isStarting = false, isRecording = false)
    }

    fun requestStart() {
        mutableState.value = state.value.copy(isStarting = true, failure = null)
    }

    fun start() {
        val previous = state.value
        if (previous.isRecording) return
        runStartedAt = wallTime()
        runStartedElapsed = monotonicTime()
        completedSegments = previous.route.segments
        fixes.clear()
        mutableState.value = previous.copy(
            sessionId = previous.sessionId ?: newId(),
            startedAtMillis = previous.startedAtMillis ?: runStartedAt,
            isStarting = false, isRecording = true, failure = null,
        )
    }

    fun append(point: RoutePoint) {
        if (!state.value.isRecording || point.timestampMillis < runStartedAt) return
        fixes.add(point)
        mutableState.value = state.value.copy(route = WalkRoute(completedSegments + cleanGpsRoute(fixes).segments))
        tick()
    }

    fun tick() {
        if (!state.value.isRecording) return
        mutableState.value = state.value.copy(
            elapsedMillis = recordedElapsed + (monotonicTime() - runStartedElapsed).coerceAtLeast(0),
        )
    }

    fun pause(failure: RecordingFailure? = null) {
        tick()
        recordedElapsed = state.value.elapsedMillis
        mutableState.value = state.value.copy(isStarting = false, isRecording = false, failure = failure)
    }

    fun clear(sessionId: String): Boolean {
        if (state.value.sessionId != sessionId) return false
        fixes.clear()
        completedSegments = emptyList()
        recordedElapsed = 0
        mutableState.value = RecordingState()
        return true
    }
}
