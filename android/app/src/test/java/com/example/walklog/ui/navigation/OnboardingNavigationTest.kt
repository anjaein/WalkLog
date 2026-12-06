package com.example.walklog.ui.navigation

import com.example.walklog.feature.auth.login.AfterSignIn
import com.example.walklog.feature.auth.login.AppStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingNavigationTest {
    private var finishedCount = 0
    private val markFinished: () -> Unit = { finishedCount++ }

    private val start = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)
    private val email = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_EMAIL_STEP)
    private val profile = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_PROFILE_STEP)
    private val location = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_LOCATION_STEP)
    private val always = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP)
    private val permissions = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP)
    private val ready = WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_LAST_STEP)
    private val post = WalkLogRoutes.post("p1")

    @Test
    fun stepsStackUpAndDoubleTapIsIgnored() {
        val stack = FakeBackStack(start)
        val first = stack.topId!!

        stack.fromTop(first) { openOnboardingStep(WalkLogRoutes.ONBOARDING_EMAIL_STEP) }
        stack.fromTop(first) { openOnboardingStep(WalkLogRoutes.ONBOARDING_EMAIL_STEP) }

        assertEquals(listOf(start, email), stack.routes)
    }

    @Test
    fun signUpOpensOnce() {
        val stack = FakeBackStack(start, email)
        val login = stack.topId!!

        stack.fromTop(login) { openSignUp() }
        stack.fromTop(login) { openSignUp() }

        assertEquals(listOf(start, email, WalkLogRoutes.SIGN_UP), stack.routes)
    }

    @Test
    fun signUpIsSingleTopEvenWithoutGuard() {
        val stack = FakeBackStack(start, email)
        stack.openSignUp()
        stack.openSignUp()
        assertEquals(listOf(start, email, WalkLogRoutes.SIGN_UP), stack.routes)
    }

    @Test
    fun newAccountGoesToProfileStep() {
        val stack = FakeBackStack(start, email, WalkLogRoutes.SIGN_UP)
        stack.afterSignIn(AfterSignIn.PROFILE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(listOf(start, email, WalkLogRoutes.SIGN_UP, profile), stack.routes)
    }

    @Test
    fun existingProfileReturnsToScreenUnderOnboarding() {
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, email)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME, post), stack.routes)
    }

    @Test
    fun existingProfileAtAppStartGoesHome() {
        val stack = FakeBackStack(start, email)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME), stack.routes)
    }

    @Test
    fun readyReturnsToScreenUnderOnboardingOnlyOnce() {
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, email, profile, location, permissions, ready)
        val readyId = stack.topId!!

        stack.fromTop(readyId) { finishOnboarding(markFinished) }
        // 빨리 두 번 누른 두 번째: 1단계가 없어 홈으로 비우면 돌아온 로그 상세까지 지워진다
        stack.fromTop(readyId) { finishOnboarding(markFinished) }

        assertEquals(listOf(WalkLogRoutes.HOME, post), stack.routes)
    }

    @Test
    fun readyAtAppStartGoesHome() {
        val stack = FakeBackStack(start, email, profile, location, permissions, ready)
        stack.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME), stack.routes)
    }

    @Test
    fun existingProfileWithoutPreciseLocationGoesToLocationStep() {
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, email)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = false, hasBackgroundLocation = false, onFinished = markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME, post, start, email, location), stack.routes)
        assertEquals(0, finishedCount)

        // ④ → ⑤ → ⑥ → ⑦ 시작하기로 끝내면 그때 남기고 로그 상세로 돌아간다
        stack.openOnboardingStep(WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP)
        stack.openOnboardingStep(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP)
        stack.openOnboardingStep(WalkLogRoutes.ONBOARDING_LAST_STEP)
        stack.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME, post), stack.routes)
        assertEquals(1, finishedCount)
    }

    @Test
    fun existingProfileWithoutAlwaysGoesToAlwaysStepOverLocationStep() {
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, email)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = true, hasBackgroundLocation = false, onFinished = markFinished)
        // ⑤ 아래에 ④를 깔아 뒤로 가기가 로그인 화면으로 가지 않는다
        assertEquals(listOf(WalkLogRoutes.HOME, post, start, email, location, always), stack.routes)
        assertTrue(stack.hasPrevious)
        assertEquals(0, finishedCount)

        stack.pop()
        assertEquals(location, stack.routes.last())
    }

    @Test
    fun appStartedAtAlwaysStep() {
        // ⑤에서 앱을 껐다 다시 열면 ⑤ 하나로 시작한다
        val stack = FakeBackStack(always)
        assertFalse(stack.hasPrevious)

        stack.openOnboardingStep(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP)
        stack.openOnboardingStep(WalkLogRoutes.ONBOARDING_LAST_STEP)
        stack.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME), stack.routes)
        assertEquals(1, finishedCount)
    }

    @Test
    fun newAccountDoesNotMarkFinishedEvenWithPreciseLocation() {
        val stack = FakeBackStack(start, email, WalkLogRoutes.SIGN_UP)
        stack.afterSignIn(AfterSignIn.PROFILE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(0, finishedCount)
    }

    @Test
    fun finishMarksFinishedOncePerTap() {
        val stack = FakeBackStack(start, email)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(1, finishedCount)

        val ready = FakeBackStack(profile, location, always, permissions, this.ready)
        val readyId = ready.topId!!
        ready.fromTop(readyId) { finishOnboarding(markFinished) }
        ready.fromTop(readyId) { finishOnboarding(markFinished) }
        assertEquals(2, finishedCount)
    }

    @Test
    fun appStartedAtLocationStep() {
        // 프로필은 있지만 ④에서 앱을 껐던 계정: ④가 시작 화면이고 아래에 아무것도 없다
        val stack = FakeBackStack(location, always, permissions, ready)
        stack.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME), stack.routes)
        assertEquals(1, finishedCount)
    }

    @Test
    fun startStepByAppStart() {
        assertEquals(WalkLogRoutes.ONBOARDING_FIRST_STEP, startOnboardingStepFor(AppStart.ONBOARDING))
        assertEquals(WalkLogRoutes.ONBOARDING_PROFILE_STEP, startOnboardingStepFor(AppStart.PROFILE))
        assertEquals(WalkLogRoutes.ONBOARDING_LOCATION_STEP, startOnboardingStepFor(AppStart.LOCATION))
        assertEquals(WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP, startOnboardingStepFor(AppStart.ALWAYS_ALLOW))
        assertEquals(WalkLogRoutes.ONBOARDING_FIRST_STEP, startOnboardingStepFor(AppStart.HOME))
    }

    @Test
    fun finishClearsFirstStepOpenedTwice() {
        // 로그 상세가 launchSingleTop 없이 1단계를 두 번 열었을 때: 위쪽 1단계에서 멈추면 로그인한 채 온보딩에 남는다
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, start, email, profile, location, ready)
        stack.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME, post), stack.routes)
    }

    @Test
    fun finishFromSignUpClearsSignUpToo() {
        val stack = FakeBackStack(post, start, email, WalkLogRoutes.SIGN_UP)
        stack.afterSignIn(AfterSignIn.DONE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished)
        assertEquals(listOf(post), stack.routes)
    }

    @Test
    fun exitProfileBacksToFirstStepKeepingScreenUnder() {
        val stack = FakeBackStack(WalkLogRoutes.HOME, post, start, email, WalkLogRoutes.SIGN_UP, profile)
        stack.exitOnboardingProfile()
        assertEquals(listOf(WalkLogRoutes.HOME, post, start), stack.routes)
    }

    @Test
    fun appStartedAtProfileStep() {
        // 프로필 없는 계정으로 앱을 열면 ③이 시작 화면이고 아래에 1단계가 없다
        val exit = FakeBackStack(profile)
        exit.exitOnboardingProfile()
        assertEquals(listOf(start), exit.routes)

        val finish = FakeBackStack(profile, location, permissions, ready)
        finish.finishOnboarding(markFinished)
        assertEquals(listOf(WalkLogRoutes.HOME), finish.routes)
    }

    @Test
    fun backPopsWhenPreviousStepIsUnder() {
        val stack = FakeBackStack(start, email, profile, location)
        stack.backToStep(WalkLogRoutes.ONBOARDING_PROFILE_STEP)
        assertEquals(listOf(start, email, profile), stack.routes)
    }

    @Test
    fun backReplacesWhenAppStartedAtThisStep() {
        // 앱을 ④부터 열었다: ③으로 바꾸고 ③이 새 맨 아래가 된다
        val stack = FakeBackStack(location)
        stack.backToStep(WalkLogRoutes.ONBOARDING_PROFILE_STEP)
        assertEquals(listOf(profile), stack.routes)

        val always = FakeBackStack(this.always)
        always.backToStep(WalkLogRoutes.ONBOARDING_LOCATION_STEP)
        assertEquals(listOf(location), always.routes)
    }

    @Test
    fun backFromLocationStepOverLoginGoesToProfile() {
        // 기존 계정 로그인으로 ② 위에 ④가 열렸다: 로그인 화면이 아니라 ③으로
        val stack = FakeBackStack(start, email, location)
        stack.backToStep(WalkLogRoutes.ONBOARDING_PROFILE_STEP)
        assertEquals(listOf(start, email, profile), stack.routes)
    }

    @Test
    fun backFromOtherPermissionsGoesToLocationWhenAlwaysWasSkipped() {
        val skipped = FakeBackStack(profile, location, permissions)
        skipped.backFromOtherPermissions(hasAlwaysStep = true)
        assertEquals(listOf(profile, location), skipped.routes)

        val normal = FakeBackStack(location, always, permissions)
        normal.backFromOtherPermissions(hasAlwaysStep = true)
        assertEquals(listOf(location, always), normal.routes)
    }

    @Test
    fun backFromOtherPermissionsPopsToAlwaysStepOnApi28AndBelow() {
        // 9 이하도 ④에서 거절하면 ⑤를 거쳐 ⑥으로 온다: ⑤를 ④로 바꾸면 [④, ④]로 꼬인다
        val refused = FakeBackStack(profile, location, always, permissions)
        refused.backFromOtherPermissions(hasAlwaysStep = false)
        assertEquals(listOf(profile, location, always), refused.routes)

        val allowed = FakeBackStack(profile, location, permissions)
        allowed.backFromOtherPermissions(hasAlwaysStep = false)
        assertEquals(listOf(profile, location), allowed.routes)

        // 앱을 ⑥부터 연 것처럼 아래에 단계가 없으면 9 이하는 ④로, 10 이상은 ⑤로 바꾼다
        val aloneOld = FakeBackStack(permissions)
        aloneOld.backFromOtherPermissions(hasAlwaysStep = false)
        assertEquals(listOf(location), aloneOld.routes)

        val aloneNew = FakeBackStack(permissions)
        aloneNew.backFromOtherPermissions(hasAlwaysStep = true)
        assertEquals(listOf(always), aloneNew.routes)
    }

    @Test
    fun lateMoveFromScreenAlreadyLeftIsIgnored() {
        val stack = FakeBackStack(start, email)
        val login = stack.topId!!
        stack.pop()

        stack.fromTop(login) { afterSignIn(AfterSignIn.PROFILE, hasPreciseLocation = true, hasBackgroundLocation = true, onFinished = markFinished) }

        assertEquals(listOf(start), stack.routes)
    }
}

/** NavController 백스택을 목록으로 흉내 낸 것. 그래프 자체 항목은 없다. */
private class FakeBackStack(vararg routes: String) : OnboardingBackStack {
    private data class Entry(val id: String, val route: String)

    private var lastId = 0
    private val entries = routes.map { Entry(newId(), it) }.toMutableList()

    val routes: List<String> get() = entries.map { it.route }

    override val topId: String? get() = entries.lastOrNull()?.id

    override val hasPrevious: Boolean get() = entries.size > 1

    override val previousStep: Int?
        get() = entries.getOrNull(entries.size - 2)?.route
            ?.takeIf { it.startsWith("onboarding/") }
            ?.removePrefix("onboarding/")
            ?.toIntOrNull()

    // NavController 처럼 단계 무늬(onboarding/{step})는 어느 단계와도 맞는다
    override fun contains(route: String): Boolean = entries.any { matches(route, it.route) }

    override fun popUpTo(route: String) {
        val index = entries.indexOfLast { matches(route, it.route) }
        while (entries.lastIndex > index) entries.removeAt(entries.lastIndex)
    }

    override fun pop() {
        entries.removeAt(entries.lastIndex)
    }

    override fun replaceAll(route: String) {
        entries.clear()
        entries += Entry(newId(), route)
    }

    override fun push(route: String, singleTop: Boolean) {
        if (singleTop && entries.lastOrNull()?.route == route) return
        entries += Entry(newId(), route)
    }

    override fun replaceTop(route: String) {
        entries.removeAt(entries.lastIndex)
        entries += Entry(newId(), route)
    }

    private fun newId(): String = "entry-${lastId++}"

    private fun matches(route: String, entryRoute: String): Boolean =
        route == entryRoute || (route == WalkLogRoutes.ONBOARDING && entryRoute.startsWith("onboarding/"))
}
