package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface MyLogsUiState {
    data object Loading : MyLogsUiState
    data object SignedOut : MyLogsUiState
    data class Error(@param:StringRes val messageRes: Int) : MyLogsUiState
    data class Ready(val logs: List<LogItem>) : MyLogsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MyLogsViewModel(
    authRepository: AuthRepository,
    logRepository: LogRepository,
) : ViewModel() {
    val uiState: StateFlow<MyLogsUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(MyLogsUiState.SignedOut)
            } else {
                logRepository.observeLogsByUser(uid, includePrivate = true)
                    .map<_, MyLogsUiState> { logs -> MyLogsUiState.Ready(logs.map { it.toLogItem(uid) }) }
                    .catch { emit(MyLogsUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MyLogsUiState.Loading)

    companion object {
        val Factory = myPageViewModelFactory { MyLogsViewModel(it.authRepository, it.logRepository) }
    }
}

// 화면을 돌릴 때(회전 등) 잠깐 구독이 끊겨도 다시 불러오지 않게 조금 기다린다
internal const val STOP_TIMEOUT_MS = 5_000L
