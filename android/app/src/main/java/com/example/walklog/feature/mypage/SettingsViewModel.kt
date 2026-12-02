package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data object SignedOut : SettingsUiState
    data class Error(@param:StringRes val messageRes: Int) : SettingsUiState

    /** 로그인은 했지만 프로필을 아직 안 만들었으면 user 가 null 이다. */
    data class Ready(val user: User?) : SettingsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) : ViewModel() {
    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(SettingsUiState.SignedOut)
            } else {
                userRepository.observeUser(uid)
                    .map<_, SettingsUiState> { SettingsUiState.Ready(it) }
                    .catch { emit(SettingsUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState.Loading)

    fun setDefaultVisibility(visibility: Visibility) {
        val user = (uiState.value as? SettingsUiState.Ready)?.user ?: return
        if (user.defaultVisibility == visibility) return
        viewModelScope.launch {
            userRepository.updateProfile(user.copy(defaultVisibility = visibility))
                .onSuccess { messageChannel.send(R.string.settings_visibility_saved) }
                .onFailure { messageChannel.send(it.toMessageRes()) }
        }
    }

    fun signOut() = authRepository.signOut()

    companion object {
        val Factory = myPageViewModelFactory { SettingsViewModel(it.authRepository, it.userRepository) }
    }
}
