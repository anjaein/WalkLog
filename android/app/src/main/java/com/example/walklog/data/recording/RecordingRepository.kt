package com.example.walklog.data.recording

import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import kotlinx.coroutines.flow.StateFlow

enum class RecordingFailure { LOCATION_PERMISSION, LOCATION_UNAVAILABLE, START_FAILED, INTERRUPTED }

data class RecordingState(
    val sessionId: String? = null,
    val startedAtMillis: Long? = null,
    val isStarting: Boolean = false,
    val isRecording: Boolean = false,
    val elapsedMillis: Long = 0,
    val route: WalkRoute = cleanGpsRoute(emptyList()),
    val failure: RecordingFailure? = null,
) {
    val distanceMeters: Double get() = route.distanceMeters
}

/**
 * 앱 전체에서 같은 기록 상태를 읽는다. 홈에서는 container.recordingRepository.state를 구독한다.
 * sessionId가 있으면 저장 전인 기록이며 isRecording은 현재 수집 중인지 나타낸다.
 * startedAtMillis는 epoch 밀리초, elapsedMillis는 일시정지를 뺀 기록 시간, distanceMeters는 미터다.
 * 시작은 위치 권한을 받은 뒤 화면이 보일 때 호출한다. 화면을 나가도 기록은 계속된다.
 */
interface RecordingRepository {
    val state: StateFlow<RecordingState>

    fun start(): Result<Unit>
    fun pause()

    /** 저장 완료한 sessionId가 현재 기록과 같을 때만 비운다. */
    fun clear(sessionId: String): Boolean
}
