package com.example.walklog.feature.record

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.data.recording.DayRecording
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.data.recording.RecordingStopOutcome
import com.example.walklog.data.recording.WalkRecordingRepository
import com.example.walklog.data.recording.stopOutcome
import com.example.walklog.data.recording.walkedRoute
import com.example.walklog.domain.WalkRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** 하루 기록을 그릴 길과 합친 거리 · 걸은 시간. 조각이 여러 개면 모두 더한다. */
@Immutable
internal class WalkedDay(val route: WalkRoute) {
    val distanceMeters: Double = route.distanceMeters
    val walkedMillis: Long = route.recordedMillis
}

internal fun DayRecording.toWalkedDay(): WalkedDay? =
    WalkedDay(walkedRoute()).takeIf { it.distanceMeters > 0.0 }

/** 기록 시작 때 정확한 위치 권한을 못 받았다. [BLOCKED]면 시스템이 더 묻지 않으므로 '설정 열기'도 보여 준다. */
internal enum class LocationDenial { DENIED, BLOCKED }

internal data class TodayLogUiState(
    val recording: Boolean = false,
    val today: WalkedDay? = null,
    val yesterday: WalkedDay? = null,
    val locationDenial: LocationDenial? = null,
    val stopOutcome: RecordingStopOutcome = RecordingStopOutcome.DROPS_NO_WALK,
)

internal fun RecordingState.toTodayLogUiState() = TodayLogUiState(
    recording = recording,
    today = today?.toWalkedDay(),
    yesterday = yesterday?.toWalkedDay(),
    stopOutcome = stopOutcome(),
)

/** 오늘의 로그(토마토 화면). 기록 시작은 기록을 지우지 않고 오늘 기록에 새 조각을 이어 붙인다. */
internal class TodayLogViewModel(
    private val recordings: WalkRecordingRepository,
    private val permissions: PermissionRepository,
) : ViewModel() {
    private val locationDenial = MutableStateFlow<LocationDenial?>(null)

    // 화면이 퍼지며 열리는 동안 빈 화면이 보이지 않게 첫 값은 바로 만든다
    val state: StateFlow<TodayLogUiState> = combine(recordings.state, locationDenial) { recording, denial ->
        recording.toTodayLogUiState().copy(locationDenial = denial)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), recordings.state.value.toTodayLogUiState())

    /** 정확한 위치 권한(그리고 13부터 알림 권한 묻기)은 화면에서 먼저 한다. 기록이 시작됐는지 돌려준다. */
    fun startRecording(): Boolean {
        locationDenial.value = null
        return recordings.start()
    }

    /** 확인창을 거친 뒤에 부른다. */
    fun stopRecording() = recordings.stop()

    fun locationAskedBefore(): Boolean = permissions.wasLocationRequested()

    fun locationAsked() = permissions.markLocationRequested()

    fun locationDenied(blocked: Boolean) {
        locationDenial.value = if (blocked) LocationDenial.BLOCKED else LocationDenial.DENIED
    }

    /** 설정에서 권한을 켜고 돌아오면 안내를 거둔다. */
    fun locationGranted() {
        locationDenial.value = null
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
