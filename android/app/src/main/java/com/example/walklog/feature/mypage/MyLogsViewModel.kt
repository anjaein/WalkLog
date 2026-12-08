package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.recording.RecordingStopOutcome
import com.example.walklog.data.recording.WalkRecordingRepository
import com.example.walklog.data.recording.stopOutcome
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.recordingAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface MyLogsUiState {
    data object Loading : MyLogsUiState
    data object SignedOut : MyLogsUiState
    data class Error(@param:StringRes val messageRes: Int) : MyLogsUiState

    /** [recordingAction]은 로그가 없을 때 보이는 버튼이 할 일이다. */
    data class Ready(val logs: List<LogItem>, val recordingAction: RecordingAction = RecordingAction.TODAY_LOG) : MyLogsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MyLogsViewModel(
    authRepository: AuthRepository,
    logRepository: LogRepository,
    private val recordingRepository: WalkRecordingRepository,
) : ViewModel() {
    private val recordingAction = recordingRepository.state.map { it.recordingAction() }.distinctUntilChanged()

    val uiState: StateFlow<MyLogsUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(MyLogsUiState.SignedOut)
            } else {
                logRepository.observeLogsByUser(uid, includePrivate = true)
                    .combine(recordingAction) { logs, action ->
                        MyLogsUiState.Ready(logs.map { it.toLogItem(uid) }, action) as MyLogsUiState
                    }
                    .catch { emit(MyLogsUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MyLogsUiState.Loading)

    /** 기록 멈추기 확인창 둘째 줄을 고른다. */
    val stopOutcome: StateFlow<RecordingStopOutcome> = recordingRepository.state.map { it.stopOutcome() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), recordingRepository.state.value.stopOutcome())

    /** 확인창을 거친 뒤에 부른다. */
    fun stopRecording() = recordingRepository.stop()

    companion object {
        val Factory = myPageViewModelFactory {
            MyLogsViewModel(it.authRepository, it.logRepository, it.walkRecordingRepository)
        }
    }
}

// 화면을 돌릴 때(회전 등) 잠깐 구독이 끊겨도 다시 불러오지 않게 조금 기다린다
internal const val STOP_TIMEOUT_MS = 5_000L
