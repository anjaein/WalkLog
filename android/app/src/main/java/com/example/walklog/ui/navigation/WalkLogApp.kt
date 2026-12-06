package com.example.walklog.ui.navigation

import androidx.activity.compose.LocalActivity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.example.walklog.R
import com.example.walklog.ui.theme.WalkRecordDimensions
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.view.WindowCompat
import com.example.walklog.feature.auth.login.AppStart
import com.example.walklog.data.AppContainer
import com.example.walklog.ui.components.WalkLogNavBar
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 앱 전체 틀: 화면(NavHost) 위에 하단 냅바를 띄운다.
 * 냅바는 화면 스크롤 밖에 있어서 화면을 넘겨도 제자리에 있다.
 */
@Composable
fun WalkLogApp(container: AppContainer, start: AppStart = AppStart.HOME, recordingRequestId: Int = 0, followRequest: String? = null, followRequestId: Int = 0) {
    val navController = rememberNavController()
    val startDestination = if (start == AppStart.HOME) WalkLogRoutes.HOME else WalkLogRoutes.ONBOARDING
    val startOnboardingStep = startOnboardingStepFor(start)
    LaunchedEffect(recordingRequestId) {
        if (recordingRequestId > 0) navController.navigate(WalkLogRoutes.RECORD_TIME) { launchSingleTop = true }
    }
    LaunchedEffect(followRequestId) {
        followRequest?.let { navController.navigate(WalkLogRoutes.follow(it)) { launchSingleTop = true } }
    }
    val recording by container.recordingRepository.state.collectAsStateWithLifecycle()
    val following by container.courseFollowRepository.state.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val tab = navTabFor(route)
    val dark = route == WalkLogRoutes.MAP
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
        WalkLogNavHost(navController = navController, container = container, modifier = Modifier.fillMaxSize(),
            startDestination = startDestination, startOnboardingStep = startOnboardingStep)
        if (tab != null && route != WalkLogRoutes.HOME && route != WalkLogRoutes.FOLLOW &&
            (recording.isRecording || following.tracking)) {
            val returnToWalk = {
                navController.navigate(if (recording.isRecording) WalkLogRoutes.RECORD_TIME
                    else WalkLogRoutes.follow(checkNotNull(following.courseId))) { launchSingleTop = true }
            }
            Text(stringResource(if (recording.isRecording) R.string.walk_return_recording else R.string.walk_return_follow),
                Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    .padding(top = WalkRecordDimensions.headerHeight + WalkLogTheme.spacing.s8,
                        start = WalkLogTheme.spacing.s8, end = WalkLogTheme.spacing.s8)
                    .clip(WalkLogTheme.shapes.pill).background(WalkLogTheme.colors.tomato)
                    .clickable(onClick = returnToWalk).padding(WalkLogTheme.spacing.s12),
                style = WalkLogTheme.typography.labelBold, color = WalkLogTheme.colors.ink)
        }
        if (tab != null) {
            WalkLogNavBar(
                selected = tab,
                onSelect = { navController.navigateToTab(it) },
                light = usesLightNavBar(route),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = WalkLogTheme.sizes.navBarBottom),
            )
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
