package com.example.walklog.ui.navigation

import androidx.navigation.NavHostController
import com.example.walklog.feature.auth.login.AfterSignIn

/**
 * 온보딩 이동이 쓰는 백스택 조작. 앱에서는 [NavHostController]를 감싸고([asOnboardingBackStack]),
 * 단위 테스트에서는 목록으로 흉내 내서 아래 이동 함수들의 판단을 확인한다.
 */
internal interface OnboardingBackStack {
    /** 맨 앞 화면의 id. 비었으면 null. */
    val topId: String?

    /** 맨 앞 화면 아래에 다른 화면이 있는지. */
    val hasPrevious: Boolean

    /** 맨 앞 화면 바로 아래가 온보딩 단계면 그 단계 번호. 가입 · 다른 화면이거나 없으면 null. */
    val previousStep: Int?

    /** [route]가 단계 무늬(onboarding/{step})면 어느 단계든 있으면 true. */
    fun contains(route: String): Boolean

    /** [route] 화면이 맨 앞이 될 때까지 그 위를 뺀다. [route]는 남긴다. */
    fun popUpTo(route: String)

    fun pop()

    /** 모두 지우고 [route] 하나만 둔다. */
    fun replaceAll(route: String)

    fun push(route: String, singleTop: Boolean)

    /** 맨 앞 화면을 빼고 그 자리에 [route]를 둔다. */
    fun replaceTop(route: String)
}

private val FIRST_STEP_ROUTE = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)

// 단계 무늬(onboarding/{step}) 그대로 물으면 단계와 상관없이 온보딩 화면이 있는지 본다
private val ONBOARDING_ROUTES = listOf(WalkLogRoutes.ONBOARDING, WalkLogRoutes.SIGN_UP)

/**
 * [fromId] 화면이 맨 앞일 때만 [move]를 한다. 버튼을 빨리 두 번 눌렀거나 이미 다른 화면으로 넘어간 뒤에 온 이동을 버린다.
 * RESUMED 로 거르지 않는 까닭은 SearchScreen onClose 와 같다(이동 직후 일시정지가 끼면 이동이 버려져 갇힌다).
 */
internal inline fun OnboardingBackStack.fromTop(fromId: String, move: OnboardingBackStack.() -> Unit) {
    if (topId == fromId) move()
}

// 단계마다 같은 화면(onboarding/{step})이라 launchSingleTop 을 주면 새로 쌓지 않고 맨 앞 단계의 인자만 바꿔 버린다.
// 두 번 쌓이는 건 fromTop 이 막는다
internal fun OnboardingBackStack.openOnboardingStep(step: Int) = push(WalkLogRoutes.onboarding(step), singleTop = false)

internal fun OnboardingBackStack.openSignUp() = push(WalkLogRoutes.SIGN_UP, singleTop = true)

/** 시작 화면에서 [WalkLogRoutes.TERMS] · [WalkLogRoutes.PRIVACY]를 연다. 뒤로 가면 시작 화면으로 돌아온다. */
internal fun OnboardingBackStack.openTermsDocument(route: String) = push(route, singleTop = true)

/**
 * 로그인 · 가입 뒤: 처음 들어온 계정이면 ③ 프로필 만들기로. 프로필이 있으면 정확한 위치와 항상 허용이 다 있을 때만 온보딩을 끝내고([onFinished]),
 * 정확한 위치가 없으면 ④ 위치부터, 항상 허용만 없으면 ⑤ 항상 허용부터 남은 단계를 거친다.
 * [hasBackgroundLocation]은 9 이하면 true 다(앱 사용 중 허용이 곧 항상 허용).
 */
internal fun OnboardingBackStack.afterSignIn(
    next: AfterSignIn,
    hasPreciseLocation: Boolean,
    hasBackgroundLocation: Boolean,
    onFinished: () -> Unit,
) = when (next) {
    AfterSignIn.DONE -> when {
        !hasPreciseLocation -> openOnboardingStep(WalkLogRoutes.ONBOARDING_LOCATION_STEP)
        !hasBackgroundLocation -> {
            // ⑤ 아래에 ④를 깔아, ⑤에서 뒤로 가면 로그인 화면이 아니라 ④로 가게 한다. ④는 정확한 위치가 있어 누르면 다시 ⑤로 온다
            openOnboardingStep(WalkLogRoutes.ONBOARDING_LOCATION_STEP)
            openOnboardingStep(WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP)
        }
        else -> finishOnboarding(onFinished)
    }
    AfterSignIn.PROFILE -> openOnboardingStep(WalkLogRoutes.ONBOARDING_PROFILE_STEP)
}

/**
 * 온보딩 끝(⑦ 시작하기, 프로필 · 정확한 위치가 다 있는 계정의 로그인): [onFinished]로 끝냈다고 남기고,
 * 온보딩 화면(가입 포함)이 백스택에 하나도 없을 때까지 뺀다.
 * 그 아래 화면이 있으면(로그 상세의 좋아요 등에서 로그인하러 왔으면) 그 화면으로 돌아가고, 없으면(앱 시작 · 로그아웃 뒤) 홈으로 새로 시작한다.
 * 1단계까지만 빼지 않는 까닭: 다른 화면이 온보딩을 두 번 쌓으면 위쪽 1단계에서 멈춰 로그인한 채 온보딩에 남는다.
 */
internal fun OnboardingBackStack.finishOnboarding(onFinished: () -> Unit) {
    onFinished()
    while (ONBOARDING_ROUTES.any(::contains)) {
        if (!hasPrevious) {
            replaceAll(WalkLogRoutes.HOME)
            return
        }
        pop()
    }
}

/**
 * ③ 프로필에서 나가기(로그아웃은 ProfileSetupViewModel 이 한다): 1단계로 돌아간다. 온보딩 아래에 깔린 화면은 그대로 둔다.
 * 앱을 ③부터 시작해서 1단계가 없으면 1단계 하나로 새로 시작한다.
 */
internal fun OnboardingBackStack.exitOnboardingProfile() {
    if (contains(FIRST_STEP_ROUTE)) popUpTo(FIRST_STEP_ROUTE) else replaceAll(FIRST_STEP_ROUTE)
}

/**
 * ④~⑦의 뒤로 가기(버튼 · 시스템 뒤로 가기): [to] 단계로 간다. 바로 아래가 [to](또는 [alsoUnder])면 빼서 돌아가고,
 * 아니면(앱을 이 단계부터 열었거나 기존 계정 로그인으로 로그인 화면 위에 열렸으면) 지금 화면을 [to] 단계로 바꾼다.
 */
internal fun OnboardingBackStack.backToStep(to: Int, alsoUnder: Int? = null) {
    val previous = previousStep
    if (previous != null && (previous == to || previous == alsoUnder)) pop() else replaceTop(WalkLogRoutes.onboarding(to))
}

/**
 * ⑥의 뒤로 가기. 바로 아래가 ④든 ⑤든 빼서 돌아간다. 9 이하도 ④에서 정확한 위치를 받지 못하면 ⑤를 거쳐 오고,
 * 10 이상도 항상 허용이 이미 있으면 ⑤를 건너뛰고 ④에서 온다.
 * 아래에 둘 다 없으면 [hasAlwaysStep](10 이상)일 때 ⑤로, 아니면 ④로 바꾼다.
 */
internal fun OnboardingBackStack.backFromOtherPermissions(hasAlwaysStep: Boolean) {
    val always = WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP
    val location = WalkLogRoutes.ONBOARDING_LOCATION_STEP
    if (hasAlwaysStep) backToStep(to = always, alsoUnder = location) else backToStep(to = location, alsoUnder = always)
}

internal fun NavHostController.asOnboardingBackStack(): OnboardingBackStack = NavOnboardingBackStack(this)

private class NavOnboardingBackStack(private val nav: NavHostController) : OnboardingBackStack {
    override val topId: String? get() = nav.currentBackStackEntry?.id

    // 그래프 자체는 빼고 센다
    override val hasPrevious: Boolean get() = nav.previousBackStackEntry != null

    override val previousStep: Int?
        get() = nav.previousBackStackEntry
            ?.takeIf { it.destination.route == WalkLogRoutes.ONBOARDING }
            ?.arguments
            ?.getInt(WalkLogRoutes.ARG_STEP)

    override fun contains(route: String): Boolean = runCatching { nav.getBackStackEntry(route) }.isSuccess

    override fun popUpTo(route: String) {
        nav.popBackStack(route, inclusive = false)
    }

    override fun pop() {
        nav.popBackStack()
    }

    override fun replaceAll(route: String) {
        nav.navigate(route) { popUpTo(nav.graph.id) { inclusive = true } }
    }

    override fun push(route: String, singleTop: Boolean) {
        nav.navigate(route) { launchSingleTop = singleTop }
    }

    override fun replaceTop(route: String) {
        val top = nav.currentBackStackEntry ?: return push(route, singleTop = false)
        nav.navigate(route) { popUpTo(top.destination.id) { inclusive = true } }
    }
}
