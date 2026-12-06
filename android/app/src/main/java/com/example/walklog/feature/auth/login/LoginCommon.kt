package com.example.walklog.feature.auth.login

import androidx.annotation.StringRes
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first

/** 로그인 · 가입 칸 입력 규칙. 화면에서 먼저 걸러 Firebase 에 묻기 전에 알려 준다. */
object AuthFormRules {
    // 프로토타입(onboarding.js)과 같은 느슨한 형식 검사. 정확한 판단은 Firebase 가 한다(InvalidEmailException)
    private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")
    const val PASSWORD_MIN_LENGTH = 8

    fun isEmailValid(email: String): Boolean = EMAIL.matches(email.trim())

    /** 가입할 때만 쓴다. 로그인은 예전에 다른 규칙으로 만든 계정도 있어서 비어 있지만 않으면 된다. */
    fun isNewPasswordValid(password: String): Boolean =
        password.length >= PASSWORD_MIN_LENGTH && password.any { it.isDigit() }
}

/** 로그인 · 가입이 끝난 뒤 갈 곳. */
enum class AfterSignIn {
    // 프로필이 이미 있음: 정확한 위치가 있으면 온보딩을 끝내고, 없으면 ④ 위치부터
    DONE,

    // 처음 들어온 계정: ③ 프로필 만들기부터
    PROFILE,
}

/** 프로필 문서가 있으면 [AfterSignIn.DONE], 없으면 [AfterSignIn.PROFILE]. 읽기 실패는 그대로 던진다. */
internal suspend fun UserRepository.afterSignIn(uid: String): AfterSignIn =
    if (observeUser(uid).first() != null) AfterSignIn.DONE else AfterSignIn.PROFILE

sealed interface LoginEvent {
    data class SignedIn(val next: AfterSignIn) : LoginEvent
    data class Message(@param:StringRes val messageRes: Int) : LoginEvent
}

// 테스트는 Dispatchers.Main 이 없어서 바로 실행되는 scope 를 넘긴다. 앱에서는 viewModelScope 와 같은 구성이다
internal fun mainViewModelScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
