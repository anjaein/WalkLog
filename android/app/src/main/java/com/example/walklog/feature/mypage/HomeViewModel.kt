package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.follow.FollowRepository
import com.example.walklog.data.follow.FollowSession
import com.example.walklog.data.follow.FollowStatus
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.domain.GeoPoint
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object SignedOut : HomeUiState
    data class Error(@param:StringRes val messageRes: Int) : HomeUiState

    /** 프로필을 아직 안 만들었으면 user 가 null 이다. logs 는 최근 순. 따라 걷는 중이면 following 이 있다. */
    data class Ready(
        val user: User?,
        val logs: List<LogItem>,
        val savedCount: Int,
        val following: HomeFollowing? = null,
    ) : HomeUiState
}

/** 오늘 위젯 자리에 보이는 따라 걷는 코스. */
data class HomeFollowing(
    val courseId: String,
    val title: String,
    val authorHandle: String?,
    val remainingMinutes: Int,
    val mine: Boolean,
    val routeSegments: List<List<GeoPoint>>,
    val coveredMeters: Double,
)

internal fun FollowSession.toHomeFollowing(): HomeFollowing? {
    val course = course
    if (status != FollowStatus.READY || course == null || !walking) return null
    return HomeFollowing(courseId, course.title, authorHandle, remainingMinutes, mine, course.routeSegments, coveredMeters)
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    logRepository: LogRepository,
    saveRepository: SaveRepository,
    followRepository: FollowRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(HomeUiState.SignedOut)
            } else {
                combine(
                    userRepository.observeUser(uid),
                    logRepository.observeLogsByUser(uid, includePrivate = true),
                    saveRepository.observeSavedLogIds(uid),
                    followRepository.session,
                ) { user, logs, saved, follow ->
                    HomeUiState.Ready(user, logs.map { it.toLogItem(uid) }, saved.size, follow?.toHomeFollowing()) as HomeUiState
                }.catch { emit(HomeUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    companion object {
        val Factory = myPageViewModelFactory {
            HomeViewModel(it.authRepository, it.userRepository, it.logRepository, it.saveRepository, it.followRepository)
        }
    }
}
