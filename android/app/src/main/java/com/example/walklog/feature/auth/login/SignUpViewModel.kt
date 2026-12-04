package com.example.walklog.feature.auth.login

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.EmailAlreadyInUseException
import com.example.walklog.data.InvalidEmailException
import com.example.walklog.data.WeakPasswordException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.feature.mypage.myPageViewModelFactory
import com.example.walklog.feature.mypage.toMessageRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SignUpUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    @param:StringRes val emailError: Int? = null,
    @param:StringRes val formError: Int? = null,
    val busy: Boolean = false,
) {
    val passwordValid: Boolean get() = AuthFormRules.isNewPasswordValid(password)
    val canSubmit: Boolean get() = email.isNotBlank() && passwordValid && emailError == null && !busy
}

/** 이메일 가입. 성공하면 새 계정이라 언제나 ③ 프로필 만들기로 간다. */
class SignUpViewModel(
    private val authRepository: AuthRepository,
    scope: CoroutineScope = mainViewModelScope(),
) : ViewModel(scope) {
    private val state = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = state.asStateFlow()

    private val eventChannel = Channel<LoginEvent>(Channel.BUFFERED)
    val events: Flow<LoginEvent> = eventChannel.receiveAsFlow()

    fun onEmailChange(value: String) = state.update { it.copy(email = value, emailError = null, formError = null) }

    fun onPasswordChange(value: String) = state.update { it.copy(password = value, formError = null) }

    fun onTogglePasswordVisible() = state.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun submit() {
        val current = state.value
        if (!current.canSubmit) return
        if (!AuthFormRules.isEmailValid(current.email)) {
            state.update { it.copy(emailError = R.string.onboarding_email_invalid) }
            return
        }
        state.update { it.copy(busy = true, formError = null) }
        viewModelScope.launch {
            authRepository.signUpWithEmail(current.email.trim(), current.password)
                .onSuccess { eventChannel.send(LoginEvent.SignedIn(AfterSignIn.PROFILE)) }
                .onFailure { error ->
                    state.update {
                        when (error) {
                            is EmailAlreadyInUseException -> it.copy(busy = false, emailError = R.string.onboarding_email_in_use)
                            is InvalidEmailException -> it.copy(busy = false, emailError = R.string.onboarding_email_invalid)
                            is WeakPasswordException -> it.copy(busy = false, formError = R.string.onboarding_password_weak)
                            else -> it.copy(busy = false, formError = error.toMessageRes())
                        }
                    }
                }
        }
    }

    companion object {
        val Factory = myPageViewModelFactory { SignUpViewModel(it.authRepository) }
    }
}
