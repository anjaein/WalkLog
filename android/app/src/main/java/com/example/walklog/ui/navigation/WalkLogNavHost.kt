package com.example.walklog.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.walklog.R
import com.example.walklog.feature.discover.ExploreScreen
import com.example.walklog.feature.discover.SearchScreen
import com.example.walklog.feature.discover.detail.LogDetailScreen
import com.example.walklog.ui.components.NavTab
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_COURSE_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_LOG_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_PHOTO
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_POST_ID
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_STEP
import com.example.walklog.ui.navigation.WalkLogRoutes.ARG_USER_ID
import com.example.walklog.ui.theme.WalkLogTheme

// 아직 데이터가 없어서 빈 화면 사이를 오갈 때 쓰는 예시 id (프로토타입 가짜 데이터와 같다)
private const val SAMPLE_LOG_ID = "l-1118"
private const val SAMPLE_POST_ID = "f-03"
private const val SAMPLE_COURSE_ID = "f-01"

private const val FOLDER_AUTH = "feature/auth"
private const val FOLDER_MYPAGE = "feature/mypage"
private const val FOLDER_RECORD = "feature/record"
private const val FOLDER_PHOTOMAP = "feature/photomap"
private const val FOLDER_DISCOVER = "feature/discover"

/**
 * 화면 지도. 각자 화면을 만들면 해당 composable { } 안의 PlaceholderScreen을 자기 화면으로 바꾼다.
 * 화면 사이 이동은 여기 넘겨주는 람다(navController.navigate)로만 하고, 화면 안에서 navController를 직접 받지 않는다.
 */
@Composable
fun WalkLogNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = WalkLogRoutes.HOME,
) {
    val back: () -> Unit = { navController.popBackStack() }
    val motion = WalkLogTheme.motion
    val go: (String) -> Unit = { route -> navController.navigate(route) }

    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        // ── 온보딩 (feature/auth) ──────────────────────────
        composable(
            route = WalkLogRoutes.ONBOARDING,
            arguments = listOf(navArgument(ARG_STEP) { type = NavType.IntType }),
        ) { entry ->
            val step = (entry.arguments?.getInt(ARG_STEP) ?: WalkLogRoutes.ONBOARDING_FIRST_STEP)
                .coerceIn(WalkLogRoutes.ONBOARDING_FIRST_STEP, WalkLogRoutes.ONBOARDING_LAST_STEP)
            val links = when (step) {
                WalkLogRoutes.ONBOARDING_FIRST_STEP -> listOf(
                    PlaceholderLink(stringResource(R.string.link_google_login)) { go(WalkLogRoutes.onboarding(3)) },
                    PlaceholderLink(stringResource(R.string.link_email_login)) { go(WalkLogRoutes.onboarding(2)) },
                )
                WalkLogRoutes.ONBOARDING_LAST_STEP -> listOf(
                    PlaceholderLink(stringResource(R.string.link_start)) { navController.finishOnboarding() },
                )
                else -> listOf(
                    PlaceholderLink(stringResource(R.string.link_next_step)) { go(WalkLogRoutes.onboarding(step + 1)) },
                )
            }
            PlaceholderScreen(
                title = stringResource(R.string.screen_onboarding, step),
                featureFolder = FOLDER_AUTH,
                links = links,
                onBack = if (step == WalkLogRoutes.ONBOARDING_FIRST_STEP) null else back,
            )
        }

        // ── 홈 탭 (feature/mypage) ─────────────────────────
        composable(WalkLogRoutes.HOME) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_home),
                featureFolder = FOLDER_MYPAGE,
                hasNavBar = true,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_record_time)) { go(WalkLogRoutes.RECORD_TIME) },
                    PlaceholderLink(stringResource(R.string.screen_my_logs)) { go(WalkLogRoutes.MY_LOGS) },
                    PlaceholderLink(stringResource(R.string.screen_archive)) { go(WalkLogRoutes.ARCHIVE) },
                    PlaceholderLink(stringResource(R.string.screen_log)) { go(WalkLogRoutes.log(SAMPLE_LOG_ID)) },
                    PlaceholderLink(stringResource(R.string.screen_profile_edit)) { go(WalkLogRoutes.PROFILE_EDIT) },
                    PlaceholderLink(stringResource(R.string.screen_settings)) { go(WalkLogRoutes.SETTINGS) },
                ),
            )
        }
        composable(WalkLogRoutes.MY_LOGS) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_my_logs),
                featureFolder = FOLDER_MYPAGE,
                hasNavBar = true,
                onBack = back,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_log)) { go(WalkLogRoutes.log(SAMPLE_LOG_ID)) },
                    PlaceholderLink(stringResource(R.string.screen_record_time)) { go(WalkLogRoutes.RECORD_TIME) },
                ),
            )
        }
        composable(WalkLogRoutes.ARCHIVE) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_archive),
                featureFolder = FOLDER_MYPAGE,
                hasNavBar = true,
                onBack = back,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_post)) { go(WalkLogRoutes.post(SAMPLE_POST_ID)) },
                ),
            )
        }
        composable(WalkLogRoutes.SETTINGS) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_settings),
                featureFolder = FOLDER_MYPAGE,
                onBack = back,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_profile_edit)) { go(WalkLogRoutes.PROFILE_EDIT) },
                    PlaceholderLink(stringResource(R.string.link_logout)) { navController.restartOnboarding() },
                    PlaceholderLink(stringResource(R.string.link_delete_account)) { navController.restartOnboarding() },
                ),
            )
        }
        composable(WalkLogRoutes.PROFILE_EDIT) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_profile_edit),
                featureFolder = FOLDER_MYPAGE,
                onBack = back,
                links = listOf(PlaceholderLink(stringResource(R.string.link_save)) { back() }),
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
        composable(WalkLogRoutes.RECORD_TIME) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_record_time),
                featureFolder = FOLDER_RECORD,
                onBack = back,
                links = listOf(PlaceholderLink(stringResource(R.string.link_next)) { go(WalkLogRoutes.recordCourse()) }),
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
            val isEdit = editLogId != null
            PlaceholderScreen(
                title = stringResource(if (isEdit) R.string.screen_record_edit else R.string.screen_record_course),
                featureFolder = FOLDER_RECORD,
                params = listOf(ARG_LOG_ID to editLogId),
                onBack = back,
                links = if (isEdit) {
                    listOf(PlaceholderLink(stringResource(R.string.link_save)) { back() })
                } else {
                    listOf(PlaceholderLink(stringResource(R.string.link_register)) { go(WalkLogRoutes.RECORD_DONE) })
                },
            )
        }
        composable(WalkLogRoutes.RECORD_DONE) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_record_done),
                featureFolder = FOLDER_RECORD,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.link_view_log)) { navController.finishRecord(WalkLogRoutes.log(SAMPLE_LOG_ID)) },
                    PlaceholderLink(stringResource(R.string.action_close)) { navController.finishRecord(null) },
                ),
            )
        }

        // ── 지도 탭 (feature/photomap) ─────────────────────
        composable(WalkLogRoutes.MAP) {
            PlaceholderScreen(
                title = stringResource(R.string.screen_map),
                featureFolder = FOLDER_PHOTOMAP,
                hasNavBar = true,
                dark = true,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.screen_record_time)) { go(WalkLogRoutes.RECORD_TIME) },
                    PlaceholderLink(stringResource(R.string.link_follow)) { go(WalkLogRoutes.follow(SAMPLE_COURSE_ID)) },
                    PlaceholderLink(stringResource(R.string.screen_map_view)) { go(WalkLogRoutes.mapView()) },
                ),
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
            val logId = entry.arguments?.getString(ARG_LOG_ID)
            val postId = entry.arguments?.getString(ARG_POST_ID)
            PlaceholderScreen(
                title = stringResource(R.string.screen_map_view),
                featureFolder = FOLDER_PHOTOMAP,
                params = listOf(ARG_LOG_ID to logId, ARG_POST_ID to postId),
                hasNavBar = true,
                // 다른 화면에서 '지도에서 보기'로 왔을 때만 뒤로 가기가 있다
                onBack = if (logId != null || postId != null) back else null,
                links = listOf(
                    PlaceholderLink(stringResource(R.string.link_follow)) { go(WalkLogRoutes.follow(SAMPLE_COURSE_ID)) },
                    PlaceholderLink(stringResource(R.string.screen_record_time)) { go(WalkLogRoutes.RECORD_TIME) },
                ),
            )
        }
        composable(
            route = WalkLogRoutes.FOLLOW,
            arguments = listOf(navArgument(ARG_COURSE_ID) { type = NavType.StringType }),
        ) { entry ->
            PlaceholderScreen(
                title = stringResource(R.string.screen_follow),
                featureFolder = FOLDER_PHOTOMAP,
                params = listOf(ARG_COURSE_ID to entry.arguments?.getString(ARG_COURSE_ID)),
                hasNavBar = true,
                onBack = back,
                links = listOf(PlaceholderLink(stringResource(R.string.link_stop_walking)) { back() }),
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
        ) { entry ->
            PlaceholderScreen(
                title = stringResource(R.string.screen_user),
                featureFolder = FOLDER_DISCOVER,
                params = listOf(ARG_USER_ID to entry.arguments?.getString(ARG_USER_ID)),
                onBack = back,
                links = listOf(PlaceholderLink(stringResource(R.string.screen_post)) { go(WalkLogRoutes.post(SAMPLE_POST_ID)) }),
            )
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
        onFollow = { id -> navController.navigate(WalkLogRoutes.follow(id)) },
        onAuthorClick = { authorId -> navController.navigate(WalkLogRoutes.user(authorId)) },
        onEdit = { id -> navController.navigate(WalkLogRoutes.recordCourse(editLogId = id)) },
        onDeleted = { navController.popBackStack() },
        onLoginClick = { navController.navigate(WalkLogRoutes.onboarding(WalkLogRoutes.ONBOARDING_FIRST_STEP)) },
    )
}

private fun photoArgument() = navArgument(ARG_PHOTO) {
    type = NavType.IntType
    defaultValue = 0
}

/** 하단 냅바 탭 이동: 탭마다 보던 화면을 기억하고, 같은 탭을 여러 번 쌓지 않는다. */
fun NavHostController.navigateToTab(tab: NavTab) {
    navigate(tab.route()) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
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

/** 온보딩 끝: 온보딩 화면들을 지우고 홈으로. 뒤로 가기로 온보딩에 돌아가지 않는다. */
private fun NavHostController.finishOnboarding() {
    navigate(WalkLogRoutes.HOME) {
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
    }
}
