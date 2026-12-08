package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.data.recording.WalkRecordingRepository
import com.example.walklog.data.recording.walkedRoute
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.domain.WalkRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object SignedOut : HomeUiState
    data class Error(@param:StringRes val messageRes: Int) : HomeUiState

    /** 프로필을 아직 안 만들었으면 user 가 null 이다. logs 는 최근 순. [today]는 위 오늘 위젯이다. */
    data class Ready(
        val user: User?,
        val logs: List<LogItem>,
        val savedCount: Int,
        val today: HomeToday = HomeToday(),
    ) : HomeUiState
}

/**
 * 홈 오늘 위젯. 기록 중이면 '● 걷는 중', 아니면 '오늘' 카드다 (프로토타입 home.js todayWidget()).
 * 분은 오늘 걸은 시간을 모두 더한 값이고, 사진은 미리 넣은 오늘 사진 수다. 동 이름은 기록 중에만 안다.
 */
@Immutable
data class HomeToday(
    val recording: Boolean = false,
    val placeName: String? = null,
    val minutes: Int = 0,
    val photoCount: Int = 0,
    val route: WalkRoute? = null,
)

internal fun RecordingState.toHomeToday(): HomeToday {
    val route = today?.walkedRoute()?.takeIf { it.distanceMeters > 0.0 }
    return HomeToday(
        recording = recording,
        placeName = placeName?.takeIf { recording && it.isNotBlank() },
        minutes = ((route?.recordedMillis ?: 0L) / MILLIS_PER_MINUTE).toInt(),
        photoCount = today?.photos?.size ?: 0,
        route = route,
    )
}

private const val MILLIS_PER_MINUTE = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    logRepository: LogRepository,
    saveRepository: SaveRepository,
    recordingRepository: WalkRecordingRepository,
) : ViewModel() {
    // GPS 점이 들어올 때마다 바뀌므로, 로그 목록은 다시 만들지 않고 이 값만 갈아 끼운다
    private val today = recordingRepository.state.map { it.toHomeToday() }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<HomeUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(HomeUiState.SignedOut)
            } else {
                combine(
                    userRepository.observeUser(uid),
                    logRepository.observeLogsByUser(uid, includePrivate = true),
                    saveRepository.observeSavedLogIds(uid),
                ) { user, logs, saved ->
                    HomeUiState.Ready(user, logs.map { it.toLogItem(uid) }, saved.size)
                }.combine(today) { ready, today ->
                    ready.copy(today = today) as HomeUiState
                }.catch { emit(HomeUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    companion object {
        val Factory = myPageViewModelFactory {
            HomeViewModel(it.authRepository, it.userRepository, it.logRepository, it.saveRepository, it.walkRecordingRepository)
        }
    }
}
