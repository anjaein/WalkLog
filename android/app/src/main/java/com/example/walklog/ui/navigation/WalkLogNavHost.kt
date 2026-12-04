package com.example.walklog.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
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
import com.example.walklog.feature.discover.ExploreScreen
import com.example.walklog.feature.discover.SearchScreen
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
import com.example.walklog.ui.components.NavTab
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
private const val SAMPLE_COURSE_ID = "seed-f-01"
private const val SAMPLE_USER_ID = "IJ20unpzc7dBoOdlSg43VgLkK0R6"

private const val FOLDER_MYPAGE = "feature/mypage"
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
) {
    val back: () -> Unit = { navController.popBackStack() }
    val motion = WalkLogTheme.motion
    val go: (String) -> Unit = { route -> navController.navigate(route) }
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

    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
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
                // 정확한 위치를 받아야 다음으로 간다. 뒤로 가기는 앱을 뒤로 보낼 뿐 ③으로도, 앱 안으로도 가지 않는다(LocationPermissionRoute)
                WalkLogRoutes.ONBOARDING_LOCATION_STEP -> LocationPermissionRoute(
                    permissions = container.permissionRepository,
                    onNext = { askAlways ->
                        move {
                            openOnboardingStep(
                                if (askAlways) WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP else WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP,
                            )
                        }
                    },
                )
                // 정확한 위치와 항상 허용을 받아야 다음으로 가고, 정확한 위치가 없어지면 ④로 돌아간다.
                // 앱을 ⑤부터 열면 아래에 ④가 없어서, 그때 뒤로 가기는 ④처럼 앱만 뒤로 보낸다(AlwaysAllowRoute)
                WalkLogRoutes.ONBOARDING_ALWAYS_ALLOW_STEP -> {
                    // 처음 그릴 때는 ⑤가 맨 앞이라 hasPrevious 가 곧 ⑤ 아래다. ⑥에서 뒤로 가기 미리보기로 다시 그릴 때는 맨 앞이 ⑥이라 저장해 둔 값을 쓴다
                    val canGoBack = rememberSaveable { onboarding.hasPrevious }
                    AlwaysAllowRoute(
                        permissions = container.permissionRepository,
                        onBack = if (canGoBack) onBack else null,
                        onNeedsLocation = { move { backToLocationStep() } },
                        onNext = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP) } },
                    )
                }
                WalkLogRoutes.ONBOARDING_PERMISSIONS_STEP -> OtherPermissionsRoute(
                    permissions = container.permissionRepository,
                    onBack = onBack,
                    onNext = { move { openOnboardingStep(WalkLogRoutes.ONBOARDING_LAST_STEP) } },
                )
                else -> ReadyRoute(onStart = { move { finishOnboarding(markOnboardingFinished) } })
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

        // ── 홈 탭 (feature/mypage) ─────────────────────────
        composable(WalkLogRoutes.HOME) {
            HomeRoute(
                onOpenProfileEdit = { go(WalkLogRoutes.PROFILE_EDIT) },
                onOpenSettings = { go(WalkLogRoutes.SETTINGS) },
                onRecord = { go(WalkLogRoutes.RECORD_TIME) },
                onOpenMyLogs = { go(WalkLogRoutes.MY_LOGS) },
                onOpenArchive = { go(WalkLogRoutes.ARCHIVE) },
                onOpenLog = { go(WalkLogRoutes.log(it)) },
                onSignIn = { navController.restartOnboarding() },
            )
        }
        composable(WalkLogRoutes.MY_LOGS) {
            MyLogsRoute(
                onBack = back,
                onOpenLog = { go(WalkLogRoutes.log(it)) },
                onRecord = { go(WalkLogRoutes.RECORD_TIME) },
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
            val logId = entry.arguments?.getString(ARG_LOG_ID)
            PlaceholderScreen(
                title = stringResource(R.string.screen_log),
                featureFolder = FOLDER_RECORD,
                params = listOf(ARG_LOG_ID to logId, ARG_PHOTO to entry.arguments?.getInt(ARG_PHOTO)?.toString()),
                onBack = back,
                // QA: 공유 버튼은 메뉴(햄버거) 안이 아니라 밖에 바로 보이게 둔다. 공유 동작은 화면 담당이 연결
                onShare = {},
                links = listOf(
                    PlaceholderLink(stringResource(R.string.link_view_on_map)) { go(WalkLogRoutes.mapView(logId = logId)) },
                    PlaceholderLink(stringResource(R.string.screen_record_edit)) { go(WalkLogRoutes.recordCourse(editLogId = logId)) },
                ),
            )
        }
        composable(WalkLogRoutes.RECORD_TIME) { entry ->
            RecordTimeScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) { RecordViewModel(container) },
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

        // ── 지도 탭 (feature/photomap) ─────────────────────
        composable(WalkLogRoutes.MAP) { entry ->
            MapScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) { MapViewModel(container, null) },
                showMap = false, fixedLog = false, onBack = null,
                onToggleMap = { if (it) go(WalkLogRoutes.mapView()) },
                onStartRecord = { go(WalkLogRoutes.RECORD_TIME) },
                onFollow = { go(WalkLogRoutes.follow(it)) },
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
                onStartRecord = { go(WalkLogRoutes.RECORD_TIME) },
                onFollow = { go(WalkLogRoutes.follow(it)) },
                onViewLog = viewLog,
            )
        }
        composable(
            route = WalkLogRoutes.FOLLOW,
            arguments = listOf(navArgument(ARG_COURSE_ID) { type = NavType.StringType }),
        ) { entry ->
            FollowScreen(
                viewModel = viewModel(viewModelStoreOwner = entry) {
                    FollowViewModel(container, checkNotNull(entry.arguments?.getString(ARG_COURSE_ID)))
                },
                onBack = back,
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
            val postId = entry.arguments?.getString(ARG_POST_ID)
            PlaceholderScreen(
                title = stringResource(R.string.screen_post),
                featureFolder = FOLDER_DISCOVER,
                params = listOf(ARG_POST_ID to postId, ARG_PHOTO to entry.arguments?.getInt(ARG_PHOTO)?.toString()),
                onBack = back,
                // QA: 남의 로그에도 공유 버튼을 둔다
                onShare = {},
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_user)) { go(WalkLogRoutes.user(SAMPLE_USER_ID)) },
                    PlaceholderLink(stringResource(R.string.link_view_on_map)) { go(WalkLogRoutes.mapView(postId = postId)) },
                    PlaceholderLink(stringResource(R.string.link_follow)) { go(WalkLogRoutes.follow(postId ?: SAMPLE_COURSE_ID)) },
                ),
            )
        }
        composable(
            route = WalkLogRoutes.USER,
            arguments = listOf(navArgument(ARG_USER_ID) { type = NavType.StringType }),
        ) {
            UserProfileRoute(onBack = back, onOpenPost = { go(WalkLogRoutes.post(it)) })
        }

        composable(WalkLogRoutes.NOT_FOUND) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_not_found),
                featureFolder = FOLDER_MYPAGE,
                links = listOf(PlaceholderLink(stringResource(R.string.link_go_home)) { navController.navigateToTab(NavTab.HOME) }),
            )
        }
    }
}

private fun photoArgument() = navArgument(ARG_PHOTO) {
    type = NavType.IntType
    defaultValue = 0
}

/**
 * 하단 냅바 탭 이동: 탭마다 보던 화면을 기억하고, 같은 탭을 여러 번 쌓지 않는다.
 * 로그인 안 한 채로 시작하면 그래프의 시작 화면이 온보딩이라, 시작 화면 대신 홈까지 비운다.
 */
fun NavHostController.navigateToTab(tab: NavTab) {
    navigate(tab.route()) {
        popUpTo(WalkLogRoutes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 로그아웃 · 계정 삭제: 지나온 화면을 모두 지우고 온보딩 첫 단계로. */
private fun NavHostController.restartOnboarding() {
    navigate(WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)) {
        popUpTo(graph.id) { inclusive = true }
    }
}

/**
 * 로그 등록 끝: 로그 남기기 화면들(시간 · 코스 · 완료)을 지운다.
 * logRoute가 있으면 그 로그로 가고, 뒤로 가면 로그 남기기를 시작하기 전 화면으로 돌아간다.
 */
private fun NavHostController.finishRecord(logRoute: String?) {
    if (logRoute == null) {
        popBackStack(WalkLogRoutes.RECORD_TIME, inclusive = true)
        return
    }
    navigate(logRoute) {
        popUpTo(WalkLogRoutes.RECORD_TIME) { inclusive = true }
        launchSingleTop = true
    }
}
