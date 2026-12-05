package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.language.AppLanguage
import com.example.walklog.data.language.LanguageRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data object SignedOut : SettingsUiState
    data class Error(@param:StringRes val messageRes: Int) : SettingsUiState

    /** 로그인은 했지만 프로필을 아직 안 만들었으면 user 가 null 이다. */
    data class Ready(val user: User?, val language: AppLanguage) : SettingsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val languageRepository: LanguageRepository,
) : ViewModel() {
    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = messageChannel.receiveAsFlow()
    private val selectedLanguage = MutableStateFlow(languageRepository.current())

    val uiState: StateFlow<SettingsUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(SettingsUiState.SignedOut)
            } else {
                userRepository.observeUser(uid)
                    .combine<User?, AppLanguage, SettingsUiState>(selectedLanguage) { user, language -> SettingsUiState.Ready(user, language) }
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

    // 같은 값이어도 저장소에 맡긴다. 앱이 모르는 언어가 저장돼 있으면 화면엔 SYSTEM 이지만 실제로는 비워야 하기 때문
    fun setLanguage(language: AppLanguage) {
        selectedLanguage.value = language
        languageRepository.set(language)
    }

    // ViewModel 은 액티비티가 다시 만들어져도 남아서, 휴대폰 설정에서 앱 언어를 바꾸고 돌아오면 다시 읽어야 한다
    fun refreshLanguage() {
        selectedLanguage.value = languageRepository.current()
    }

    fun signOut() = authRepository.signOut()

    companion object {
        val Factory = myPageViewModelFactory { SettingsViewModel(it.authRepository, it.userRepository, it.languageRepository) }
    }
}
