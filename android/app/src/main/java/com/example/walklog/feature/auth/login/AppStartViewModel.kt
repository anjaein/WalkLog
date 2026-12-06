package com.example.walklog.feature.auth.login

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.onboarding.OnboardingRepository
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.feature.mypage.myPageViewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 앱을 열 때 첫 화면. */
enum class AppStart {
    // 로그인 안 함: 온보딩 1단계
    ONBOARDING,

    // 로그인했지만 프로필이 없음(가입 뒤 ③에서 앱을 껐거나 로그인 직후 떠남): ③ 프로필 만들기
    PROFILE,

    // 온보딩을 끝내지 않았고 정확한 위치도 없음(④에서 앱을 껐거나 떠남, 프로필 확인을 못 한 경우 포함): ④ 위치
    LOCATION,

    // 온보딩을 끝내지 않았고 정확한 위치는 있지만 항상 허용이 없음(⑤에서 앱을 껐거나 떠남): ⑤ 항상 허용. 9 이하는 오지 않는다
    ALWAYS_ALLOW,

    HOME,
}

/**
 * 로그인 여부, 프로필 확인 결과([afterSignIn]), 이 기기에서 온보딩을 끝냈는지, 정확한 위치 · 항상 허용이 있는지로 첫 화면을 고른다.
 * 프로필 확인을 못 했으면(null) 위치 단계(④ · ⑤)만 확인한다. 온보딩을 끝낸 뒤 설정에서 위치나 항상 허용을 끈 경우는 홈이다.
 * [hasBackgroundLocation]은 9 이하면 true 다(앱 사용 중 허용이 곧 항상 허용).
 */
internal fun appStartFor(
    signedIn: Boolean,
    afterSignIn: AfterSignIn?,
    onboardingFinished: Boolean,
    hasPreciseLocation: Boolean,
    hasBackgroundLocation: Boolean,
): AppStart = when {
    !signedIn -> AppStart.ONBOARDING
    afterSignIn == AfterSignIn.PROFILE -> AppStart.PROFILE
    onboardingFinished -> AppStart.HOME
    // 프로필을 못 읽었어도(null) 위치 단계는 막는다. 프로필 없는 계정이면 ④ · ⑤ 다음 단계들을 거쳐 홈에 들어가게 된다
    !hasPreciseLocation -> AppStart.LOCATION
    !hasBackgroundLocation -> AppStart.ALWAYS_ALLOW
    else -> AppStart.HOME
}

/** 로그인돼 있으면 프로필 문서를 읽어 본다. [timeoutMs] 안에 못 읽거나 읽기가 실패하면 프로필 확인 없이(null) [appStartFor]로 고른다. */
internal suspend fun resolveAppStart(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    onboardingRepository: OnboardingRepository,
    permissionRepository: PermissionRepository,
    timeoutMs: Long,
): AppStart {
    val uid = authRepository.currentUserIdNow() ?: return AppStart.ONBOARDING
    val next = withTimeoutOrNull(timeoutMs) {
        try {
            userRepository.afterSignIn(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    return appStartFor(
        signedIn = true,
        afterSignIn = next,
        onboardingFinished = onboardingRepository.isFinished(uid),
        hasPreciseLocation = permissionRepository.locationAccess() == LocationAccess.PRECISE,
        hasBackgroundLocation = permissionRepository.hasBackgroundLocation(),
    )
}

/**
 * 첫 화면을 정한다. 정하는 동안 [start]는 null 이고, MainActivity 가 그동안 스플래시를 둔다.
 * 정한 값은 [SavedStateHandle]에 두어 회전 · 프로세스 재시작으로 다시 만들어져도 바뀌지 않는다.
 */
class AppStartViewModel(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    onboardingRepository: OnboardingRepository,
    permissionRepository: PermissionRepository,
    private val savedStateHandle: SavedStateHandle,
    scope: CoroutineScope = mainViewModelScope(),
    timeoutMs: Long = START_CHECK_TIMEOUT_MS,
) : ViewModel(scope) {
    val start: StateFlow<AppStart?> = savedStateHandle.getStateFlow(KEY_START, null)

    init {
        if (start.value == null) {
            viewModelScope.launch {
                savedStateHandle[KEY_START] =
                    resolveAppStart(authRepository, userRepository, onboardingRepository, permissionRepository, timeoutMs)
            }
        }
    }

    companion object {
        // 스플래시를 이보다 오래 붙잡지 않는다
        const val START_CHECK_TIMEOUT_MS = 3_000L
        private const val KEY_START = "start"

        val Factory = myPageViewModelFactory {
            AppStartViewModel(
                it.authRepository,
                it.userRepository,
                it.onboardingRepository,
                it.permissionRepository,
                createSavedStateHandle(),
            )
        }
    }
}
