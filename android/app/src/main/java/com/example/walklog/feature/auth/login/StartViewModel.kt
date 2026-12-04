package com.example.walklog.feature.auth.login

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.EmailAlreadyInUseException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.SignInCancelledException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.auth.GoogleIdTokenProvider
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
import kotlinx.coroutines.launch

@Immutable
data class StartUiState(val busy: Boolean = false)

/** 온보딩 ① 시작 화면: Google 로그인. 이메일은 ② 화면이 맡는다. */
class StartViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val googleIdTokenProvider: GoogleIdTokenProvider,
    scope: CoroutineScope = mainViewModelScope(),
) : ViewModel(scope) {
    private val state = MutableStateFlow(StartUiState())
    val uiState: StateFlow<StartUiState> = state.asStateFlow()

    private val eventChannel = Channel<LoginEvent>(Channel.BUFFERED)
    val events: Flow<LoginEvent> = eventChannel.receiveAsFlow()

    fun signInWithGoogle(activityContext: Context) =
        signInWithGoogle { googleIdTokenProvider.requestIdToken(activityContext) }

    internal fun signInWithGoogle(requestIdToken: suspend () -> Result<String>) {
        if (state.value.busy) return
        state.value = StartUiState(busy = true)
        viewModelScope.launch {
            var signingIn = false
            var signedIn = false
            try {
                val token = requestIdToken().getOrThrow()
                signingIn = true
                val uid = authRepository.signInWithGoogle(token).getOrThrow()
                signedIn = true
                val next = userRepository.afterSignIn(uid)
                signingIn = false
                // ③에서 나가면(로그아웃) 이 화면으로 돌아오므로 버튼을 다시 켜 둔다
                state.value = StartUiState(busy = false)
                eventChannel.send(LoginEvent.SignedIn(next))
            } catch (e: CancellationException) {
                // 로그인 · 프로필 확인 도중 화면을 떠났으면 갈 곳을 못 정한 채 로그인만 남지 않게 푼다
                if (signingIn) authRepository.signOut()
                throw e
            } catch (e: Exception) {
                // 프로필을 못 읽었으면 갈 곳을 모르므로, 로그인만 된 채로 남기지 않고 처음부터 다시 하게 한다
                if (signedIn) authRepository.signOut()
                state.value = StartUiState(busy = false)
                googleFailureMessage(e)?.let { eventChannel.send(LoginEvent.Message(it)) }
            }
        }
    }

    companion object {
        val Factory = myPageViewModelFactory {
            StartViewModel(it.authRepository, it.userRepository, it.googleIdTokenProvider)
        }
    }
}

/** 사용자가 계정 고르기 창을 닫은 건 실패가 아니라서 null(문구 없음). */
internal fun googleFailureMessage(error: Throwable): Int? = when (error) {
    is SignInCancelledException -> null
    is InvalidCredentialsException -> R.string.onboarding_google_failed
    is EmailAlreadyInUseException -> R.string.onboarding_google_email_in_use
    else -> error.toMessageRes()
}
