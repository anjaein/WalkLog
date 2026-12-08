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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.view.WindowCompat
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.feature.auth.login.AppStart
import com.example.walklog.feature.record.LocalTodayLogRevealOrigin
import com.example.walklog.feature.record.TodayLogRevealOrigin
import com.example.walklog.ui.components.LocalNavBarVisibility
import com.example.walklog.ui.components.NavBarVisibility
import com.example.walklog.ui.components.NavTab
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogNavBar
import com.example.walklog.ui.components.WalkLogToastHost
import com.example.walklog.ui.components.rememberWalkLogToastState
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
    val appToast = rememberWalkLogToastState()
    val followRepository = container.followRepository
    val follow by followRepository.session.collectAsStateWithLifecycle()
    // 따라 걷기 위치는 앱이 앞에 있는 동안만 받는다. 뒤에서 이어 받으려면 포그라운드 서비스가 필요하다
    LifecycleStartEffect(followRepository) {
        followRepository.setForeground(true)
        onStopOrDispose { followRepository.setForeground(false) }
    }
    // 따라 걷기 화면 밖(홈 등)에서 도착하면 여기서 알리고 끝낸다. 화면 안이면 화면이 도착 움직임 뒤에 알린다
    val finished = stringResource(R.string.walk_follow_finished)
    val arrivedCourse = follow?.takeIf { it.arrived }?.courseId
    LaunchedEffect(arrivedCourse, route) {
        if (arrivedCourse != null && route != WalkLogRoutes.FOLLOW) {
            appToast.show(finished, WalkLogIcons.Check)
            followRepository.end(arrivedCourse)
        }
    }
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
                appToast = appToast,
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
                    onSelect = { selected ->
                        val walkingCourse = follow?.takeIf { it.walking }?.courseId
                        if (selected == NavTab.MAP && walkingCourse != null) navController.openFollow(walkingCourse)
                        else navController.navigateToTab(selected)
                    },
                    light = usesLightNavBar(route) && !recording,
                    walkingTab = if (follow?.walking == true) NavTab.MAP else null,
                )
            }
        }
        WalkLogToastHost(
            state = appToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = WalkLogTheme.sizes.run { navBarItemHeight + navBarPadding * 2 + navBarBottom } + WalkLogTheme.spacing.s12),
        )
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
