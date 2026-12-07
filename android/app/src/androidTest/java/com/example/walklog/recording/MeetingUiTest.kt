package com.example.walklog.recording

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.AppContainer
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.recording.RecordingRepository
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.data.recording.CourseFollowRepository
import com.example.walklog.data.recording.CourseFollowState
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.buildSharedCourse
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.feature.photomap.FollowContent
import com.example.walklog.feature.photomap.FollowUiState
import com.example.walklog.feature.photomap.MapScreen
import com.example.walklog.feature.photomap.MapViewModel
import com.example.walklog.feature.record.RecordTimeContent
import com.example.walklog.feature.record.RecordUiState
import com.example.walklog.ui.components.WalkRouteMap
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.navigation.WalkLogNavHost
import com.example.walklog.ui.navigation.WalkLogRoutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MeetingUiTest {
    @get:Rule val ui = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val began = 1_700_000_000_000L
    private val start = GeoPoint(37.55, 126.90)
    private val end = GeoPoint(37.55, 126.902)
    private val route get() = cleanGpsRoute((0..6).map { index ->
        RoutePoint(GeoPoint(start.latitude, start.longitude + index * .002 / 6), began + index * 20_000)
    })

    @Test fun freshLogShowsTimeControlsAndRecordingAction() {
        var starts = 0
        ui.setContent { WalkLogTheme {
            RecordTimeContent(RecordUiState(), {}, {}, { starts++ }, {}, { _, _ -> })
        } }
        ui.onNodeWithText("언제 걸은 걸 남길까요?").assertIsDisplayed()
        ui.onNodeWithText("시작", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("끝", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("다음").performScrollTo().assertIsNotEnabled()
        screenshot("01-fresh-time")
        ui.onNodeWithText("걷기 시작").performScrollTo().performClick()
        ui.runOnIdle { assertEquals(1, starts) }
    }

    @Test fun todayLogNavigationOpensTimeSelectionAndReturnsToMap() {
        val fake = fakeContainer()
        ui.setContent { WalkLogTheme {
            WalkLogNavHost(rememberNavController(), fake, startDestination = WalkLogRoutes.MAP)
        } }
        ui.onNodeWithText("오늘의 로그").performClick()
        ui.onNodeWithText("언제 걸은 걸 남길까요?").assertIsDisplayed()
        ui.onNodeWithText("다음").performScrollTo().assertIsNotEnabled()
        screenshot("00-today-log-navigation")
        ui.onNodeWithContentDescription("뒤로").performClick()
        ui.onNodeWithText("오늘의 로그").assertIsDisplayed()
    }

    @Test fun stoppedAndActiveRecordingKeepTheirControls() {
        val state = mutableStateOf(RecordUiState(route = route))
        var next = false
        var selected = false
        var stopped = false
        ui.setContent { WalkLogTheme {
            RecordTimeContent(state.value, {}, { next = true }, {}, { stopped = true }, { _, _ -> selected = true })
        } }
        ui.onNodeWithText("다음").performScrollTo().assertIsEnabled().performClick()
        ui.runOnIdle { assertTrue(next && selected); state.value = state.value.copy(recording = true) }
        ui.onNodeWithText("기록 멈추기").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(stopped) }
    }

    @Test fun pinchZoomKeepsPhotoPinHitTestingAtItsNewPosition() {
        var clicked = false
        var moved: GeoPoint? = null
        ui.setContent { WalkLogTheme {
            WalkRouteMap(listOf(listOf(start, end)), Modifier.fillMaxSize().testTag("zoom-map"),
                pins = listOf(WalkMapPin(0, GeoPoint(37.55, 126.901), 2)), onPinClick = { clicked = true },
                onPinDrag = { _, point -> moved = point })
        } }
        val canvas = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        canvas.performTouchInput {
            pinch(start0 = Offset(width * .4f, height * .5f), end0 = Offset(width * .25f, height * .5f),
                start1 = Offset(width * .6f, height * .5f), end1 = Offset(width * .75f, height * .5f))
        }
        val description = canvas.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertNotEquals("지도 확대 100%", description)
        screenshot("02-zoom-before-tap")
        canvas.performTouchInput { click(center) }
        ui.runOnIdle { assertTrue(clicked) }
        canvas.performTouchInput {
            down(center); advanceEventTime(800)
            moveTo(center + Offset(width * .1f, 0f)); up()
        }
        ui.runOnIdle { assertTrue(checkNotNull(moved).longitude > 126.901) }
        val zoomOut = canvas.fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == "지도 축소" }
        ui.runOnIdle { repeat(8) { assertTrue(zoomOut.action()) } }
        canvas.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "지도 확대 100%"))
        screenshot("02-zoom")
    }

    @Test fun selectedPhotoGroupOpensLargeCardsAndShowsEveryPhoto() {
        val photo = File(context.cacheDir, "meeting-photo.jpg")
        InstrumentationRegistry.getInstrumentation().context.assets.open("seed-photos/park-path.jpg").use { input ->
            photo.outputStream().use(input::copyTo)
        }
        val photos = listOf(
            LogPhoto(photo.toURI().toString(), title = "묶인 사진 하나"),
            LogPhoto(photo.toURI().toString(), title = "묶인 사진 둘"),
        )
        val course = course(listOf(
            WalkPhoto("0", began + 40_000, GeoPoint(37.55, 126.9007)),
            WalkPhoto("1", began + 43_000, GeoPoint(37.55, 126.90072)),
        ))
        ui.setContent { WalkLogTheme { FollowContent(FollowUiState(course = course, photos = photos, loading = false), {}, {}, {}, {}) } }
        val actions = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        ui.runOnIdle { assertTrue(actions.first { it.label.contains("사진 핀") }.action()) }
        ui.onNodeWithText("사진 1 / 2 · 좌우로 넘겨 보세요").performScrollTo().assertIsDisplayed()
        val first = ui.onNodeWithContentDescription("사진 1 / 2: 묶인 사진 하나")
        first.performScrollTo().assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(220f))
        screenshot("03-follow-photos")
        first.performTouchInput { swipeLeft() }
        ui.onNodeWithText("사진 2 / 2 · 좌우로 넘겨 보세요").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("사진 2 / 2: 묶인 사진 둘").assertIsDisplayed()
    }

    @Test fun followingNeverDrawsTheDeviceLocationDot() {
        val state = mutableStateOf(FollowUiState(course = course(), loading = false))
        ui.setContent { WalkLogTheme { FollowContent(state.value, {}, {}, {}, {}) } }
        val map = ui.onNodeWithContentDescription("따라 걷기 지도")
        val before = map.captureToImage().toPixelMap()
        ui.runOnIdle { state.value = state.value.copy(position = GeoPoint(37.5505, 126.901)) }
        val after = map.captureToImage().toPixelMap()
        assertEquals(before.width, after.width); assertEquals(before.height, after.height)
        for (y in 0 until before.height step 2) for (x in 0 until before.width step 2) assertEquals(before[x, y], after[x, y])
    }

    @Test fun upperMapSwipeSelectsTheNextCourse() {
        val logs = (1..2).map { index -> WalkLog(id = "meeting-$index", authorId = "qa", title = "확인 코스 $index",
            startedAt = began, endedAt = began + 120_000, minutes = 2, distanceKm = .2, place = "테스트", visibility = Visibility.PUBLIC,
            route = route.segments.flatten().map { com.example.walklog.data.model.RoutePoint(it.position.latitude, it.position.longitude, it.timestampMillis) }) }
        val fake = fakeContainer(logs)
        val models = ViewModelStore()
        lateinit var model: MapViewModel
        ui.runOnUiThread { model = MapViewModel(fake, null); models.put("map", model) }
        try {
            ui.setContent { WalkLogTheme { MapScreen(model, false, false, null, {}, {}, {}, {}) } }
            ui.waitUntil(10_000) { ui.onAllNodesWithText("확인 코스 1").fetchSemanticsNodes().isNotEmpty() }
            screenshot("04-map-dial")
            ui.onRoot().performTouchInput { swipe(Offset(width * .8f, height * .3f), Offset(width * .2f, height * .3f), 650) }
            ui.waitUntil(10_000) { model.selection.value.logId == "meeting-2" }
            ui.onNodeWithText("확인 코스 2").assertIsDisplayed()
        } finally { ui.runOnUiThread { models.clear() } }
    }

    private fun course(photos: List<WalkPhoto> = emptyList()): SharedCourse = checkNotNull(buildSharedCourse("meeting", "확인 코스", route, photos))

    private fun fakeContainer(logs: List<WalkLog> = emptyList()): AppContainer {
        val real = (context.applicationContext as WalkLogApplication).container
        return object : AppContainer by real {
            override val authRepository = object : AuthRepository by real.authRepository {
                override val currentUserId = flowOf<String?>(null)
                override fun currentUserIdNow(): String? = null
            }
            override val logRepository = object : LogRepository by real.logRepository {
                override fun observeFeed(tag: String?, sort: FeedSort, limit: Long) = flowOf(logs)
            }
            override val recordingRepository = object : RecordingRepository by real.recordingRepository {
                override val state = MutableStateFlow(RecordingState())
            }
            override val courseFollowRepository = object : CourseFollowRepository by real.courseFollowRepository {
                override val state = MutableStateFlow(CourseFollowState())
            }
        }
    }

    private fun screenshot(name: String) {
        val output = File(context.getExternalFilesDir(null), "meeting-qa").apply { mkdirs() }
        ui.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(output, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
