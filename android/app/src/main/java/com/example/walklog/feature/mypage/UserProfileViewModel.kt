package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.user.UserIds
import com.example.walklog.data.user.UserRepository
import com.example.walklog.ui.navigation.WalkLogRoutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UserProfileUiState {
    data object Loading : UserProfileUiState
    data object NotFound : UserProfileUiState
    data class Error(@param:StringRes val messageRes: Int) : UserProfileUiState
    /** logsFailed 면 사용자는 있는데 로그 목록만 못 불러왔다(logs 는 빈 목록). */
    data class Ready(
        val user: User,
        val logs: List<LogItem>,
        val savedIds: Set<String>,
        val isMe: Boolean,
        val walkTime: WalkTime? = null,
        val frequent: FrequentRoutes = FrequentRoutes.Empty,
        val followers: Followers = Followers.None,
        val logsFailed: Boolean = false,
    ) : UserProfileUiState
}

/** 로그 목록 실패는 프로필 전체를 막지 않게 null 로 바꿔 흘린다. 사용자 문서 실패만 404 · 오류 판단에 쓴다. */
internal fun Flow<List<WalkLog>>.nullOnFailure(): Flow<List<WalkLog>?> =
    map<List<WalkLog>, List<WalkLog>?> { it }.catch { emit(null) }

/** 없는 사용자이거나 볼 권한이 없으면 404, 그 밖의 실패는 다시 시도를 안내하는 오류. */
internal fun userProfileFailureState(error: Throwable): UserProfileUiState = when (error) {
    is NotFoundException, is PermissionDeniedException -> UserProfileUiState.NotFound
    else -> UserProfileUiState.Error(error.toMessageRes())
}

@OptIn(ExperimentalCoroutinesApi::class)
class UserProfileViewModel(
    private val userId: String,
    private val authRepository: AuthRepository,
    userRepository: UserRepository,
    logRepository: LogRepository,
    private val saveRepository: SaveRepository,
) : ViewModel() {
    // 저장을 누르면 서버 답을 기다리지 않고 바로 표시를 바꾼다. 실패하면 되돌린다
    private val pendingSaves = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<UserProfileUiState> =
        if (!UserIds.isValid(userId)) {
            MutableStateFlow(UserProfileUiState.NotFound)
        } else {
            authRepository.currentUserId.flatMapLatest { me ->
                // 저장 표시는 곁들이는 정보라, 구독이 끊겨도(로그아웃 순간 · 토큰 만료의 권한 오류) 프로필을 404로 만들지 않는다
                val saved = if (me == null) flowOf(emptyList()) else saveRepository.observeSavedLogIds(me).catch { emit(emptyList()) }
                combine(
                    userRepository.observeUser(userId),
                    logRepository.observeLogsByUser(userId, includePrivate = false).nullOnFailure(),
                    saved,
                    pendingSaves,
                ) { user, logs, savedIds, pending ->
                    if (user == null) {
                        UserProfileUiState.NotFound
                    } else {
                        val merged = savedIds.toSet() + pending.filterValues { it }.keys - pending.filterValues { !it }.keys
                        val items = logs.orEmpty().map { it.toLogItem(me) }
                        UserProfileUiState.Ready(
                            user = user,
                            logs = items,
                            savedIds = merged,
                            isMe = user.uid == me,
                            walkTime = usualWalkTime(items.map { it.startedAt }),
                            frequent = frequentRoutes(items),
                            logsFailed = logs == null,
                        )
                    }
                }
            }
                .catch { emit(userProfileFailureState(it)) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserProfileUiState.Loading)
        }

    fun toggleSave(logId: String) {
        val ready = uiState.value as? UserProfileUiState.Ready ?: return
        val target = logId !in ready.savedIds
        viewModelScope.launch {
            val me = authRepository.currentUserId.first()
            if (me == null) {
                messageChannel.send(R.string.archive_need_sign_in)
                return@launch
            }
            pendingSaves.update { it + (logId to target) }
            saveRepository.setSaved(me, logId, target)
                .onSuccess { messageChannel.send(if (target) R.string.archive_added else R.string.archive_removed) }
                .onFailure { messageChannel.send(it.toMessageRes()) }
            pendingSaves.update { it - logId }
        }
    }

    companion object {
        val Factory = myPageViewModelFactory {
            UserProfileViewModel(
                userId = createSavedStateHandle().get<String>(WalkLogRoutes.ARG_USER_ID).orEmpty(),
                authRepository = it.authRepository,
                userRepository = it.userRepository,
                logRepository = it.logRepository,
                saveRepository = it.saveRepository,
            )
        }
    }
}
