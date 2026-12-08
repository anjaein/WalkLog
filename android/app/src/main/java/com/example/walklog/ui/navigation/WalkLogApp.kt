package com.example.walklog.ui.navigation

import androidx.activity.compose.LocalActivity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.view.WindowCompat
import com.example.walklog.data.AppContainer
import com.example.walklog.feature.auth.login.AppStart
import com.example.walklog.feature.record.LocalTodayLogRevealOrigin
import com.example.walklog.feature.record.TodayLogRevealOrigin
import com.example.walklog.ui.components.LocalNavBarVisibility
import com.example.walklog.ui.components.NavBarVisibility
import com.example.walklog.ui.components.WalkLogNavBar
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 앱 전체 틀: 화면(NavHost) 위에 하단 냅바를 띄운다.
 * 냅바는 화면 스크롤 밖에 있어서 화면을 넘겨도 제자리에 있다.
 */
@Composable
fun WalkLogApp(container: AppContainer, start: AppStart) {
    val navController = rememberNavController()
    val startDestination = if (start == AppStart.HOME) WalkLogRoutes.HOME else WalkLogRoutes.ONBOARDING
    val startOnboardingStep = startOnboardingStepFor(start)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val tab = navTabFor(route)
    // 기록 중에는 지도 탭 첫 화면도 어두운 다이얼 대신 밝은 지도를 보여 준다
    val recordingState by container.walkRecordingRepository.state.collectAsStateWithLifecycle()
    // 기록 점이 들어올 때마다 앱 전체를 다시 그리지 않게, 기록 중 여부가 바뀔 때만 읽는다
    val recording by remember { derivedStateOf { recordingState.recording } }
    val dark = route == WalkLogRoutes.MAP && !recording
    val navBarVisibility = remember { NavBarVisibility() }
    val window = LocalActivity.current?.window
    SideEffect {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (dark) WalkLogTheme.colors.mapBackground else WalkLogTheme.colors.background),
    ) {
        CompositionLocalProvider(
            LocalTodayLogRevealOrigin provides remember { TodayLogRevealOrigin() },
            LocalNavBarVisibility provides navBarVisibility,
        ) {
            WalkLogNavHost(
                navController = navController,
                container = container,
                modifier = Modifier.fillMaxSize(),
                startDestination = startDestination,
                startOnboardingStep = startOnboardingStep,
            )
        }
        if (tab != null) {
            // 화면이 냅바 위까지 덮는 판을 여는 동안 내린다. 판이 열리고 닫히는 빠르기에 맞춘다
            val motion = WalkLogTheme.motion
            AnimatedVisibility(
                visible = !navBarVisibility.hidden,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = WalkLogTheme.sizes.navBarBottom),
                enter = fadeIn(tween(motion.overlayExit, easing = motion.easeOut)),
                exit = fadeOut(tween(motion.duration, easing = motion.easeOut)),
            ) {
                WalkLogNavBar(
                    selected = tab,
                    onSelect = { navController.navigateToTab(it) },
                    light = usesLightNavBar(route) && !recording,
                )
            }
        }
    }
}

/**
 * 온보딩으로 시작할 때 시작 화면이 될 단계. 프로필 없는 계정은 ③, 프로필은 있지만 정확한 위치 없이 온보딩을 덜 끝낸 계정은 ④,
 * 정확한 위치는 있지만 항상 허용 없이 덜 끝낸 계정은 ⑤.
 * 그 앞 단계를 아래에 깔면 ①→③ 전환이 보이는데, 없어도 ③ 나가기는 ①을 새로 열고 끝내기는 홈으로 간다.
 */
internal fun startOnboardingStepFor(start: AppStart): Int = when (start) {
    AppStart.PROFILE -> WalkLogRoutes.ONBOARDING_PROFILE_STEP
    AppStart.LOCATION -> WalkLogRoutes.ONBOARDING_LOCATION_STEP
    AppStart.ALWAYS_ALLOW -> WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP
    AppStart.ONBOARDING, AppStart.HOME -> WalkLogRoutes.ONBOARDING_FIRST_STEP
}
