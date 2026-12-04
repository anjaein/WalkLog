package com.example.walklog.feature.auth.login

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.InvalidEmailException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.feature.mypage.myPageViewModelFactory
import com.example.walklog.feature.mypage.toMessageRes
import kotlinx.coroutines.CancellationException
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
data class EmailLoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    @param:StringRes val emailError: Int? = null,
    @param:StringRes val formError: Int? = null,
    val busy: Boolean = false,
    val sendingReset: Boolean = false,
) {
    // 예전 규칙으로 만든 계정도 들어올 수 있게 비밀번호는 비어 있지만 않으면 된다
    val canSubmit: Boolean get() = email.isNotBlank() && password.isNotEmpty() && emailError == null && !busy
}

/** 온보딩 ② 이메일 로그인. 가입은 따로 [SignUpViewModel]이 맡는다. */
class EmailLoginViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    scope: CoroutineScope = mainViewModelScope(),
) : ViewModel(scope) {
    private val state = MutableStateFlow(EmailLoginUiState())
    val uiState: StateFlow<EmailLoginUiState> = state.asStateFlow()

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
            var settled = false
            try {
                val uid = authRepository.signInWithEmail(current.email.trim(), current.password).getOrThrow()
                val next = try {
                    userRepository.afterSignIn(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // 프로필을 못 읽었으면 갈 곳을 모르므로 로그인만 된 채로 남기지 않는다
                    authRepository.signOut()
                    throw e
                }
                settled = true
                eventChannel.send(LoginEvent.SignedIn(next))
            } catch (e: CancellationException) {
                // 로그인 · 프로필 확인 도중 화면을 떠났으면 갈 곳을 못 정한 채 로그인만 남지 않게 푼다
                if (!settled) authRepository.signOut()
                throw e
            } catch (e: Exception) {
                state.update {
                    when (e) {
                        is InvalidEmailException -> it.copy(busy = false, emailError = R.string.onboarding_email_invalid)
                        is InvalidCredentialsException -> it.copy(busy = false, formError = R.string.onboarding_login_failed)
                        else -> it.copy(busy = false, formError = e.toMessageRes())
                    }
                }
            }
        }
    }

    /** 칸에 적은 이메일로 비밀번호 재설정 메일을 보낸다. 결과는 [LoginEvent.Message]로 알린다. */
    fun sendPasswordReset() {
        val current = state.value
        if (current.sendingReset || current.busy) return
        if (!AuthFormRules.isEmailValid(current.email)) {
            state.update { it.copy(emailError = R.string.onboarding_email_invalid) }
            return
        }
        state.update { it.copy(sendingReset = true) }
        viewModelScope.launch {
            val result = authRepository.sendPasswordReset(current.email.trim())
            state.update { it.copy(sendingReset = false) }
            result.onSuccess { eventChannel.send(LoginEvent.Message(R.string.onboarding_reset_sent)) }
            result.onFailure { error ->
                when (error) {
                    is InvalidEmailException -> state.update { it.copy(emailError = R.string.onboarding_email_invalid) }
                    is InvalidCredentialsException -> eventChannel.send(LoginEvent.Message(R.string.onboarding_reset_no_account))
                    else -> eventChannel.send(LoginEvent.Message(error.toMessageRes()))
                }
            }
        }
    }

    companion object {
        val Factory = myPageViewModelFactory { EmailLoginViewModel(it.authRepository, it.userRepository) }
    }
}
