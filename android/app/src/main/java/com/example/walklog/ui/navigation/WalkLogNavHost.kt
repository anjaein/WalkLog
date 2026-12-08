package com.example.walklog.ui.navigation

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.walklog.MainActivity
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.feature.auth.login.AfterSignIn
import com.example.walklog.feature.auth.login.EmailLoginRoute
import com.example.walklog.feature.auth.login.SignUpRoute
import com.example.walklog.feature.auth.login.StartRoute
import com.example.walklog.feature.auth.permission.AlwaysAllowRoute
import com.example.walklog.feature.auth.permission.LocationPermissionRoute
import com.example.walklog.feature.auth.permission.OtherPermissionsRoute
import com.example.walklog.feature.auth.permission.ReadyRoute
import com.example.walklog.feature.auth.profile.ProfileSetupRoute
import com.example.walklog.feature.auth.terms.TermsDocument
import com.example.walklog.feature.auth.terms.TermsScreen
import com.example.walklog.feature.discover.ExploreScreen
import com.example.walklog.feature.discover.SearchScreen
import com.example.walklog.feature.discover.detail.LogDetailScreen
import com.example.walklog.feature.mypage.ArchiveRoute
import com.example.walklog.feature.mypage.HomeRoute
import com.example.walklog.feature.mypage.MyLogsRoute
import com.example.walklog.feature.mypage.ProfileEditRoute
import com.example.walklog.feature.mypage.SettingsRoute
import com.example.walklog.feature.mypage.UserProfileRoute
import com.example.walklog.feature.photomap.FollowScreen
import com.example.walklog.feature.photomap.FollowViewModel
import com.example.walklog.feature.photomap.MapCourse
import com.example.walklog.feature.photomap.MapScreen
import com.example.walklog.feature.photomap.MapViewModel
import com.example.walklog.feature.record.RecordCourseScreen
import com.example.walklog.feature.record.RecordDoneScreen
import com.example.walklog.feature.record.RecordTimeScreen
import com.example.walklog.feature.record.RecordViewModel
import com.example.walklog.feature.record.TodayLogScreen
import com.example.walklog.feature.record.TodayLogViewModel
import com.example.walklog.ui.components.NavTab
import com.example.walklog.ui.components.NotFoundScreen
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogToastState
import com.example.walklog.ui.components.rememberWalkLogToastState
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_COURSE_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_LOG_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_PHOTO
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_POST_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_STEP
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_USER_ID
import com.example.walklog.ui.theme.WalkLogTheme

// 아직 만들지 않은 화면 사이를 오갈 때 쓰는 예시 id. 에뮬레이터 가짜 데이터(firebase/SEED.md)의 석두 로그 · 망원 고양이 것이다
private const val SAMPLE_LOG_ID = "seed-l-1118"
private const val SAMPLE_POST_ID = "seed-f-03"

private const val FOLDER_RECORD = "feature/record"
private const val FOLDER_DISCOVER = "feature/discover"

/**
 * 화면 지도. 각자 화면을 만들면 해당 composable { } 안의 PlaceholderScreen을 자기 화면으로 바꾼다.
 * 화면 사이 이동은 여기 넘겨주는 람다(navController.navigate)로만 하고, 화면 안에서 navController를 직접 받지 않는다.
 */
@Composable
fun WalkLogNavHost(
    navController: NavHostController,
    container: AppContainer,
    modifier: Modifier = Modifier,
    startDestination: String = WalkLogRoutes.HOME,
    startOnboardingStep: Int = WalkLogRoutes.ONBOARDING_FIRST_STEP,
    // 화면을 옮긴 뒤에도 남아야 하는 토스트(따라 걷기 도착)는 앱 틀에 띄운다
    appToast: WalkLogToastState = rememberWalkLogToastState(),
) {
    val back: () -> Unit = { navController.popBackStack() }
    val motion = WalkLogTheme.motion
    val go: (String) -> Unit = { route -> navController.navigate(route) }
    // 기록 버튼을 빠르게 두 번 눌러도 오늘의 로그가 두 겹 쌓이지 않게 한다
    val openTodayLog: () -> Unit = { navController.navigate(WalkLogRoutes.TODAY_LOG) { launchSingleTop = true } }
    val onboarding = remember(navController) { navController.asOnboardingBackStack() }
    val hasPreciseLocation = { container.permissionRepository.locationAccess() == LocationAccess.PRECISE }
    val markOnboardingFinished: () -> Unit = {
        container.authRepository.currentUserIdNow()?.let(container.onboardingRepository::markFinished)
    }
    val signedIn: OnboardingBackStack.(AfterSignIn) -> Unit = { next ->
        afterSignIn(next, hasPreciseLocation(), container.permissionRepository.hasBackgroundLocation(), markOnboardingFinished)
    }
    val viewLog: (MapCourse) -> Unit = { course ->
        val isMine = course.log.authorId == container.authRepository.currentUserIdNow()
        go(if (isMine) WalkLogRoutes.log(course.log.id) else WalkLogRoutes.post(course.log.id))
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { if (isTabSwitch()) EnterTransition.None else DefaultNavTransitions.enterTransition(this) },
        exitTransition = { if (isTabSwitch()) ExitTransition.None else DefaultNavTransitions.exitTransition(this) },
        predictivePopEnterTransition = { edge ->
            if (isTabSwitch()) EnterTransition.None else DefaultNavTransitions.predictivePopEnterTransition(this, edge)
        },
        predictivePopExitTransition = { edge ->
            if (isTabSwitch()) ExitTransition.None else DefaultNavTransitions.predictivePopExitTransition(this, edge)
        },
    ) {
        // ── 온보딩 (feature/auth) ──────────────────────────
        composable(
            route = WalkLogRoutes.ONBOARDING,
            arguments = listOf(
                navArgument(ARG_STEP) {
                    type = NavType.IntType
                    // 앱을 온보딩부터 열면 단계 없이 시작 화면(startDestination)으로 들어온다. 보통 1단계, 프로필 없는 계정은 ③
                    defaultValue = startOnboardingStep
                },
            ),
            // ② 이메일 로그인 ↔ 가입은 같은 화면의 다른 모드처럼 보이게 전환 없이 바로 바꾼다
            exitTransition = {
                if (targetState.destination.route == WalkLogRoutes.SIGN_UP) ExitTransition.None else null
            },
            popEnterTransition = {
                if (initialState.destination.route == WalkLogRoutes.SIGN_UP) EnterTransition.None else null
            },
        ) { entry ->
            val step = (entry.arguments?.getInt(ARG_STEP) ?: WalkLogRoutes.ONBOARDING_FIRST_STEP)
                .coerceIn(WalkLogRoutes.ONBOARDING_FIRST_STEP, WalkLogRoutes.ONBOARDING_LAST_STEP)
            val move: (OnboardingBackStack.() -> Unit) -> Unit = { action -> onboarding.fromTop(entry.id, action) }
            val onBack: () -> Unit = { move { pop() } }
            val onSignedIn: (AfterSignIn) -> Unit = { next -> move { signedIn(next) } }
            when (step) {
                WalkLogRoutes.ONBOARDING_FIRST_STEP -> StartRoute(
                    onEmail = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_EMAIL_STEP) } },
                    onSignedIn = onSignedIn,
                    onOpenTerms = { move { openTermsDocument(WalkLogRoutes.TERMS) } },
                    onOpenPrivacy = { move { openTermsDocument(WalkLogRoutes.PRIVACY) } },
                )
                WalkLogRoutes.ONBOARDING_EMAIL_STEP -> EmailLoginRoute(
                    onBack = onBack,
                    onSignUp = { move { openSignUp() } },
                    onSignedIn = onSignedIn,
                )
                // ③은 로그인한 뒤라, 뒤로 가면 로그인 화면이 아니라 로그아웃하고 처음으로 간다(ProfileSetupRoute 안의 BackHandler)
                WalkLogRoutes.ONBOARDING_PROFILE_STEP -> ProfileSetupRoute(
                    onDone = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_LOCATION_STEP) } },
                    onExit = { move { exitOnboardingProfile() } },
                )
                // ④~⑦의 뒤로 가기는 늘 이전 단계로 간다. 아래에 그 단계가 없으면(앱을 이 단계부터 열었거나 기존 계정 로그인) 지금 화면을 그 단계로 바꾼다
                WalkLogRoutes.ONBOARDING_LOCATION_STEP -> LocationPermissionRoute(
                    permissions = container.permissionRepository,
                    onBack = { move { backToStep(WalkLogRoutes.ONBOARDING_PROFILE_STEP) } },
                    onNext = { askAlways ->
                        move {
                            openOnboardingStep(
                                if (askAlways) WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP else WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP,
                            )
                        }
                    },
                )
                // ④에서 정확한 위치를 받지 못했으면 위치 권한 없이도 온다
                WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP -> AlwaysAllowRoute(
                    permissions = container.permissionRepository,
                    onBack = { move { backToStep(WalkLogRoutes.ONBOARDING_LOCATION_STEP) } },
                    onNext = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP) } },
                )
                // ⑥ 아래는 ⑤일 수도(9 이하도 ④에서 거절하면 ⑤를 거친다), ④일 수도(⑤를 건너뜀) 있다
                WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP -> OtherPermissionsRoute(
                    permissions = container.permissionRepository,
                    onBack = { move { backFromOtherPermissions(hasAlwaysStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) } },
                    onNext = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_LAST_STEP) } },
                )
                else -> ReadyRoute(
                    onBack = { move { backToStep(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP) } },
                    onStart = { move { finishOnboarding(markOnboardingFinished) } },
                )
            }
        }
        composable(
            route = WalkLogRoutes.SIGN_UP,
            enterTransition = {
                if (initialState.destination.route == WalkLogRoutes.ONBOARDING) EnterTransition.None else null
            },
            popExitTransition = {
                if (targetState.destination.route == WalkLogRoutes.ONBOARDING) ExitTransition.None else null
            },
        ) { entry ->
            SignUpRoute(
                onBack = { onboarding.fromTop(entry.id) { pop() } },
                onSignedIn = { next -> onboarding.fromTop(entry.id) { signedIn(next) } },
            )
        }
        // 뒤로 버튼을 빠르게 두 번 눌러도 약관 화면만 빠지게, 맨 앞일 때만 뺀다(시작 화면 · 설정 어디서 열었든)
        composable(WalkLogRoutes.TERMS) { entry ->
            TermsScreen(TermsDocument.TERMS_OF_SERVICE, onBack = { onboarding.fromTop(entry.id) { pop() } })
        }
        composable(WalkLogRoutes.PRIVACY) { entry ->
            TermsScreen(TermsDocument.PRIVACY_POLICY, onBack = { onboarding.fromTop(entry.id) { pop() } })
        }

        // ── 홈 탭 (feature/mypage) ─────────────────────────
        composable(WalkLogRoutes.HOME) {
            HomeRoute(
                onOpenProfileEdit = { go(WalkLogRoutes.PROFILE_EDIT) },
                onOpenSettings = { go(WalkLogRoutes.SETTINGS) },
                onOpenMap = { navController.navigateToTab(NavTab.MAP) },
                onOpenMyLogs = { go(WalkLogRoutes.MY_LOGS) },
                onOpenArchive = { go(WalkLogRoutes.ARCHIVE) },
                onOpenLog = { go(WalkLogRoutes.log(it)) },
                onSignIn = { navController.restartOnboarding() },
                onOpenFollow = { navController.openFollow(it) },
            )
        }
        composable(WalkLogRoutes.MY_LOGS) {
            MyLogsRoute(
                onBack = back,
                onOpenLog = { go(WalkLogRoutes.log(it)) },
                onOpenTodayLog = openTodayLog,
                onSignIn = { navController.restartOnboarding() },
            )
        }
        composable(WalkLogRoutes.ARCHIVE) {
            ArchiveRoute(
                onBack = back,
                onOpenPost = { go(WalkLogRoutes.post(it)) },
                onSignIn = { navController.restartOnboarding() },
            )
        }
        composable(WalkLogRoutes.SETTINGS) {
            SettingsRoute(
                onBack = back,
                onOpenProfileEdit = { go(WalkLogRoutes.PROFILE_EDIT) },
                onSignedOut = { navController.restartOnboarding() },
                onSignIn = { navController.restartOnboarding() },
                onOpenTerms = { go(WalkLogRoutes.TERMS) },
                onOpenPrivacy = { go(WalkLogRoutes.PRIVACY) },
            )
        }
        composable(WalkLogRoutes.PROFILE_EDIT) {
            ProfileEditRoute(
                onBack = back,
                onSaved = back,
                onSignIn = { navController.restartOnboarding() },
            )
        }

        // ── 로그 상세 · 로그 남기기 (feature/record) ────────────
        composable(
            route = WalkLogRoutes.LOG,
            arguments = listOf(navArgument(ARG_LOG_ID) { type = NavType.StringType }, photoArgument()),
        ) { entry ->
            LogDetailDestination(
                navController = navController,
                logId = entry.arguments?.getString(ARG_LOG_ID).orEmpty(),
                photo = entry.arguments?.getInt(ARG_PHOTO) ?: 0,
            )
        }
        composable(
            route = WalkLogRoutes.RECORD_TIME,
            arguments = listOf(
                navArgument(WalkLogRoutes.ARG_DAY) {
                    type = NavType.StringType
                    defaultValue = WalkLogRoutes.RECORD_DAY_TODAY
                },
            ),
        ) { entry ->
            val yesterday = entry.arguments?.getString(WalkLogRoutes.ARG_DAY) == WalkLogRoutes.RECORD_DAY_YESTERDAY
            RecordTimeScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) { RecordViewModel(container, yesterday = yesterday) },
                onBack = back,
                onNext = { go(WalkLogRoutes.recordCourse()) },
            )
        }
        composable(
            route = WalkLogRoutes.RECORD_COURSE,
            arguments = listOf(
                navArgument(ARG_LOG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val editLogId = entry.arguments?.getString(ARG_LOG_ID)
            val owner = remember(entry) {
                if (editLogId != null) entry
                else runCatching { navController.getBackStackEntry(WalkLogRoutes.RECORD_TIME) }.getOrNull() ?: entry
            }
            RecordCourseScreen(
                viewModel = viewModel(viewModelStoreOwner = owner) { RecordViewModel(container, editLogId) },
                editing = editLogId != null,
                onBack = back,
                onSaved = { id ->
                    if (editLogId != null) back()
                    else go(WalkLogRoutes.recordDone(id))
                },
            )
        }
        composable(
            route = WalkLogRoutes.RECORD_DONE,
            arguments = listOf(navArgument(ARG_LOG_ID) { type = NavType.StringType }),
        ) { entry ->
            val logId = entry.arguments?.getString(ARG_LOG_ID)
            val owner = remember(entry) {
                runCatching { navController.getBackStackEntry(WalkLogRoutes.RECORD_TIME) }.getOrNull()
            }
            RecordDoneScreen(
                viewModel = owner?.let { viewModel(viewModelStoreOwner = it) { RecordViewModel(container) } },
                onClose = { navController.finishRecord(null) },
                onViewLog = logId?.let { id -> { navController.finishRecord(WalkLogRoutes.log(id)) } },
            )
        }
        // 오늘의 로그는 화면 안에서 토마토 원이 퍼지며 열리므로 기본 전환(페이드)을 겹치지 않는다
        composable(WalkLogRoutes.TODAY_LOG, enterTransition = { EnterTransition.None }) { entry ->
            TodayLogScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) { TodayLogViewModel(container.walkRecordingRepository, container.permissionRepository) },
                onClose = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
                onRegister = { yesterday -> go(WalkLogRoutes.recordTime(yesterday)) },
                onStarted = { navController.leaveTodayLogToMap(entry.id) },
            )
        }

        // ── 지도 탭 (feature/photomap) ─────────────────────
        composable(WalkLogRoutes.MAP) { entry ->
            MapScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) { MapViewModel(container, null) },
                showMap = false, fixedLog = false, onBack = null,
                onToggleMap = { if (it) go(WalkLogRoutes.mapView()) },
                onOpenTodayLog = openTodayLog,
                onFollow = { navController.openFollow(it) },
                onViewLog = viewLog,
            )
        }
        composable(
            route = WalkLogRoutes.MAP_VIEW,
            arguments = listOf(
                navArgument(ARG_LOG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(ARG_POST_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            val logId = entry.arguments?.getString(ARG_LOG_ID) ?: entry.arguments?.getString(ARG_POST_ID)
            val owner = remember(entry) {
                if (logId != null) entry
                else runCatching { navController.getBackStackEntry(WalkLogRoutes.MAP) }.getOrNull() ?: entry
            }
            MapScreen(
                viewModel = viewModel(viewModelStoreOwner = owner) { MapViewModel(container, logId) },
                showMap = true, fixedLog = logId != null, onBack = if (logId != null) back else null,
                onToggleMap = {
                    if (!it && !navController.popBackStack(WalkLogRoutes.MAP, inclusive = false)) go(WalkLogRoutes.MAP)
                },
                onOpenTodayLog = openTodayLog,
                onFollow = { navController.openFollow(it) },
                onViewLog = viewLog,
            )
        }
        composable(
            route = WalkLogRoutes.FOLLOW,
            arguments = listOf(navArgument(ARG_COURSE_ID) { type = NavType.StringType }),
        ) { entry ->
            val finished = stringResource(R.string.walk_follow_finished)
            val isTop = { navController.currentBackStackEntry?.id == entry.id }
            FollowScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) {
                    FollowViewModel(container.followRepository, checkNotNull(entry.arguments?.getString(ARG_COURSE_ID)))
                },
                onExit = { if (isTop()) navController.leaveFollowToMap() },
                onArrived = {
                    if (isTop()) {
                        appToast.show(finished, WalkLogIcons.Check)
                        navController.leaveFollowToMap()
                    }
                },
                onLeave = { if (isTop()) navController.leaveFollowToMap() },
            )
        }

        // ── 탐색 탭 (feature/discover) ─────────────────────
        // 검색은 탐색 헤더의 검색 버튼에서 검색창이 펴지는 것처럼 보여야 해서, 둘 사이에서는 기본 전환(페이드)을 쓰지 않는다.
        // 여는 · 닫는 움직임은 SearchScreen 이 그리고, 여기서는 밑에 깔린 탐색 화면만 흐리게 했다가 다시 보인다
        composable(
            route = WalkLogRoutes.EXPLORE,
            exitTransition = {
                if (targetState.destination.route == WalkLogRoutes.SEARCH) fadeOut(tween(motion.duration, easing = motion.easeOut)) else null
            },
            popEnterTransition = {
                if (initialState.destination.route == WalkLogRoutes.SEARCH) fadeIn(tween(motion.durationFast, easing = motion.easeOut)) else null
            },
        ) {
            ExploreScreen(
                // 검색 버튼을 빠르게 두 번 눌러도 검색 화면이 두 겹 쌓이지 않게 한다
                onSearchClick = { navController.navigate(WalkLogRoutes.SEARCH) { launchSingleTop = true } },
                onLogClick = { logId -> go(WalkLogRoutes.post(logId)) },
            )
        }
        composable(
            route = WalkLogRoutes.SEARCH,
            enterTransition = {
                if (initialState.destination.route == WalkLogRoutes.EXPLORE) EnterTransition.None else null
            },
            // 다 접힌 검색 버튼 원을 탐색 화면이 다 나타날 때까지 위에 남겨 둔다
            popExitTransition = {
                if (targetState.destination.route == WalkLogRoutes.EXPLORE) ExitTransition.KeepUntilTransitionsFinished else null
            },
        ) { entry ->
            SearchScreen(
                // 검색이 맨 앞 화면일 때만 닫는다. 이미 다른 화면이 올라왔거나 빠진 뒤라면 그 화면을 대신 빼지 않는다.
                // RESUMED 로 거르면 닫는 순간 일시정지가 끼었을 때 닫기가 버려져 빈 화면에 갇힌다
                onClose = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
                onLogClick = { logId -> go(WalkLogRoutes.post(logId)) },
            )
        }
        composable(
            route = WalkLogRoutes.POST,
            arguments = listOf(navArgument(ARG_POST_ID) { type = NavType.StringType }, photoArgument()),
        ) { entry ->
            LogDetailDestination(
                navController = navController,
                logId = entry.arguments?.getString(ARG_POST_ID).orEmpty(),
                photo = entry.arguments?.getInt(ARG_PHOTO) ?: 0,
            )
        }
        composable(
            route = WalkLogRoutes.USER,
            arguments = listOf(navArgument(ARG_USER_ID) { type = NavType.StringType }),
        ) {
            UserProfileRoute(
                onBack = back,
                onOpenPost = { go(WalkLogRoutes.post(it)) },
                onEditProfile = { go(WalkLogRoutes.PROFILE_EDIT) },
                onGoHome = { navController.leaveNotFoundToHome() },
            )
        }

        composable(WalkLogRoutes.NOT_FOUND) {
            NotFoundScreen(onGoHome = { navController.leaveNotFoundToHome() })
        }
    }
    OpenMapFromNotification(navController, isRecording = { container.walkRecordingRepository.state.value.recording })
}

/** 기록 중 알림을 누르고 들어오면 지도 탭을 연다. */
@Composable
private fun OpenMapFromNotification(navController: NavHostController, isRecording: () -> Boolean) {
    val activity = LocalActivity.current as? MainActivity ?: return
    val requested by activity.openMapRequest.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (!requested) return@LaunchedEffect
        navController.openMapFromNotification(isRecording())
        activity.consumeOpenMapRequest()
    }
}

/**
 * 홈이 아래에 없으면 아직 온보딩 중이라 그대로 둔다. 지도 탭에 쌓여 있던 화면(따라 걷기 · 로그 지도)은 비운다.
 * 기록 중이면 지도 탭 첫 화면이 기록 화면이라 거기서 멈춘다. 지도 화면을 위에 또 쌓으면 기록 화면이 두 겹이 된다.
 * 기록이 그새 끝났으면 지도 화면을 연다.
 */
private fun NavHostController.openMapFromNotification(recording: Boolean) {
    if (runCatching { getBackStackEntry(WalkLogRoutes.HOME) }.isFailure) return
    navigateToTab(NavTab.MAP)
    if (recording) {
        popBackStack(WalkLogRoutes.MAP, inclusive = false)
        return
    }
    navigate(WalkLogRoutes.mapView()) {
        popUpTo(WalkLogRoutes.MAP)
        launchSingleTop = true
    }
}

/**
 * 로그 상세(내 로그 · 남의 로그 공통). 내 로그인지는 화면이 작성자로 가리므로, 지도 · 따라 걷기 주소도 그 결과로 고른다.
 * 삭제 뒤에는 상세만 빼서 열기 전 화면(내 로그 · 탐색 등)으로 돌아간다. 다른 탭 화면으로 옮기면 그 탭의 기억된 화면이 엉킨다.
 * 로그인 없이 좋아요 · 저장을 누르면 화면이 묻고, 로그인을 고르면 온보딩 첫 단계로 간다.
 */
@Composable
private fun LogDetailDestination(navController: NavHostController, logId: String, photo: Int) {
    LogDetailScreen(
        logId = logId,
        initialPhotoIndex = photo,
        onBack = { navController.popBackStack() },
        onViewOnMap = { id, isMine ->
            navController.navigate(if (isMine) WalkLogRoutes.mapView(logId = id) else WalkLogRoutes.mapView(postId = id))
        },
        onFollow = { id -> navController.openFollow(id) },
        onAuthorClick = { authorId -> navController.navigate(WalkLogRoutes.user(authorId)) },
        onEdit = { id -> navController.navigate(WalkLogRoutes.recordCourse(editLogId = id)) },
        onDeleted = { navController.popBackStack() },
        onLoginClick = { navController.navigate(WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)) },
        onGoHome = { navController.leaveNotFoundToHome() },
    )
}

private fun photoArgument() = navArgument(ARG_PHOTO) {
    type = NavType.IntType
    defaultValue = 0
}

/**
 * 냅바가 보이는 화면끼리 다른 탭으로 옮기는 이동(냅바 탭 누르기, 다른 탭으로 돌아가는 뒤로 가기).
 * 프로토타입처럼 탭 전환은 페이드 없이 즉시 바뀌고, 같은 탭 안 이동이나 상세 · 설정 같은 화면은 기본 전환을 그대로 쓴다.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = navTabFor(initialState.destination.route) ?: return false
    val to = navTabFor(targetState.destination.route) ?: return false
    return from != to
}

/**
 * 하단 냅바 탭 이동: 탭마다 보던 화면을 기억하고, 같은 탭을 여러 번 쌓지 않는다.
 * 로그인 안 한 채로 시작하면 그래프의 시작 화면이 온보딩이라, 시작 화면 대신 홈까지 비운다.
 * 따라 걷는 중의 지도 탭은 [openFollow]로 연다(WalkLogApp).
 */
fun NavHostController.navigateToTab(tab: NavTab) {
    // 따라 걷기는 탭에 기억하지 않는다. 기억하면 다른 코스로 바꾸거나 그만 걸은 뒤에도 옛 따라 걷기가 되살아난다.
    // 걷는 동안 지도 탭을 다시 누르면 앱 범위 세션으로 새로 열어 이어 간다
    if (currentBackStackEntry?.destination?.route == WalkLogRoutes.FOLLOW) popBackStack()
    navigate(tab.route()) {
        popUpTo(WalkLogRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * 따라 걷는 동안 지도 탭은 따라 걷기 화면 하나다. 지금 탭의 화면들은 탭 이동처럼 기억해 두고, 홈 바로 위에 따라 걷기를 연다.
 * 그래서 뒤로 가기는 지도 탭 첫 화면에서처럼 홈으로 가고(따라 걷기는 이어진다), 다이얼이 아래에서 드러나지 않는다.
 * 냅바 지도 탭 · 홈 위젯 · 다이얼 · 로그 상세의 '따라 걷기'가 모두 여기로 온다.
 */
internal fun NavHostController.openFollow(courseId: String) {
    val top = currentBackStackEntry
    if (top?.destination?.route == WalkLogRoutes.FOLLOW) {
        if (top.arguments?.getString(ARG_COURSE_ID) == courseId) return
        popBackStack()
    }
    navigate(WalkLogRoutes.follow(courseId)) {
        popUpTo(WalkLogRoutes.HOME) { saveState = true }
        launchSingleTop = true
    }
}

/**
 * 그만 걷기 · 도착: 따라 걷기를 빼고 지도 탭 첫 화면(다이얼)으로. 따라 걷기 전에 보던 지도 탭 화면들을 되살린 뒤 첫 화면만 남겨,
 * 다이얼은 보던 코스에 그대로 있다. 따라 걷기는 홈 바로 위에 있어서 그냥 빼면 홈으로 가 버린다.
 */
private fun NavHostController.leaveFollowToMap() {
    popBackStack()
    navigate(WalkLogRoutes.MAP) {
        popUpTo(WalkLogRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    popBackStack(WalkLogRoutes.MAP, inclusive = false)
}

/**
 * 404(없는 로그 · 사용자 화면 자리, 404 주소)의 '홈으로 가기'. 404 화면을 먼저 빼고 탭을 옮긴다.
 * 그대로 옮기면 탭 이동이 404까지 그 탭의 기억된 화면으로 저장해서, 탭을 다시 누를 때 404가 되살아난다.
 */
private fun NavHostController.leaveNotFoundToHome() {
    if (previousBackStackEntry != null) popBackStack()
    navigateToTab(NavTab.HOME)
}

/**
 * 오늘의 로그에서 기록을 시작한 뒤: 오늘의 로그를 빼고 지도 탭 첫 화면(기록 화면)으로 간다.
 * 지도 화면(mapView)은 기록 중이면 기록 화면을 또 그리므로, 그 위에서 열었거나 탭을 옮기며 되살아나도 지도 탭 첫 화면까지 뺀다.
 * 이미 다른 화면이 올라왔거나 빠졌으면(빠르게 두 번 누름) 아무것도 하지 않는다.
 */
private fun NavHostController.leaveTodayLogToMap(entryId: String) {
    if (currentBackStackEntry?.id != entryId) return
    popBackStack()
    navigateToTab(NavTab.MAP)
    popBackStack(WalkLogRoutes.MAP, inclusive = false)
}

/** 로그아웃 · 계정 삭제: 지나온 화면을 모두 지우고 온보딩 첫 단계로. */
private fun NavHostController.restartOnboarding() {
    navigate(WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)) {
        popUpTo(graph.id) { inclusive = true }
    }
    // 탭 이동이 기억해 둔 화면(과 그 ViewModel)은 그래프를 다 빼도 남아서, 다음 계정이 탭을 누르면 앞 계정 화면이 되살아난다.
    // clearBackStack 은 기억된 화면을 쌓았다가 빼는 방식이라, 화면이 모두 빠져 온보딩만 남은 뒤에 지운다
    graph.forEach { clearBackStack(it.id) }
}

/**
 * 로그 등록 끝: 오늘의 로그(토마토)와 로그 남기기 화면들(시간 · 코스 · 완료)을 지운다. 프로토타입 record.js 등록 완료와 같다.
 * 닫으면 지도 탭으로 간다. logRoute가 있으면 내 로그 위에 그 로그를 열어서, 뒤로 가면 끝난 흐름 대신 내 로그로 간다.
 * 이미 완료 화면을 떠났으면(빠르게 두 번 누름) 아무것도 하지 않는다.
 */
private fun NavHostController.finishRecord(logRoute: String?) {
    if (currentDestination?.route != WalkLogRoutes.RECORD_DONE) return
    if (!popBackStack(WalkLogRoutes.TODAY_LOG, inclusive = true)) popBackStack(WalkLogRoutes.RECORD_TIME, inclusive = true)
    if (logRoute == null) {
        navigateToTab(NavTab.MAP)
        return
    }
    navigateToTab(NavTab.HOME)
    navigate(WalkLogRoutes.MY_LOGS) {
        popUpTo(WalkLogRoutes.HOME)
        launchSingleTop = true
    }
    navigate(logRoute)
}
