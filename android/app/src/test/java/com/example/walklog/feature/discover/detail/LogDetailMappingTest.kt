package com.example.walklog.feature.discover.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.example.walklog.data.InvalidHandleException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.UnknownDataException
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class LogDetailMappingTest {

    private val seoul = TimeZone.getTimeZone("Asia/Seoul")
    private val weekdays = listOf("월", "화", "수", "목", "금", "토", "일")

    // 2026-11-18 (수) 18:42 KST
    private val nov18Evening = 1_794_994_920_000L

    private fun log(
        authorId: String = "me",
        photos: List<LogPhoto> = emptyList(),
        route: List<RoutePoint> = emptyList(),
    ) = WalkLog(
        id = "log1",
        authorId = authorId,
        title = "연남동 골목 한 바퀴",
        startedAt = nov18Evening,
        endedAt = nov18Evening,
        minutes = 47,
        distanceKm = 2.84,
        place = "연남동",
        visibility = Visibility.PUBLIC,
        likeCount = 12,
        saveCount = 3,
        route = route,
        photos = photos,
    )

    @Test
    fun `내 로그는 작성자와 로그인한 uid 가 같을 때만이다`() {
        assertTrue(isMyLog("me", "me"))
        assertFalse(isMyLog("other", "me"))
        assertFalse(isMyLog("me", null))
        assertFalse(isMyLog("", ""))
    }

    @Test
    fun `날짜는 점으로 나누고 요일을 붙인다`() {
        val parts = logDateParts(nov18Evening, seoul)
        assertEquals(LogDateParts("2026.11.18", 2), parts)
        assertEquals("2026.11.18 · 수", formatLogDateLine(parts, weekdays, "%1\$s · %2\$s"))
    }

    @Test
    fun `날짜는 기기 시간대 기준이다`() {
        // 같은 순간이 UTC 로는 아직 18일 09:42 이고, 하와이는 17일 화요일이다
        assertEquals(LogDateParts("2026.11.17", 1), logDateParts(nov18Evening, TimeZone.getTimeZone("Pacific/Honolulu")))
    }

    @Test
    fun `일요일은 마지막 요일이고 요일 이름이 없으면 날짜만 쓴다`() {
        val sunday = logDateParts(nov18Evening + 4 * 24 * 60 * 60 * 1000L, seoul)
        assertEquals(LogDateParts("2026.11.22", 6), sunday)
        assertEquals("2026.11.22", formatLogDateLine(sunday, emptyList(), "%1\$s · %2\$s"))
    }

    @Test
    fun `사진 칸은 넷까지이고 넘친 장수만 +N 으로 센다`() {
        assertEquals(0, gridCellCount(0))
        assertEquals(3, gridCellCount(3))
        assertEquals(4, gridCellCount(9))
        assertEquals(0, extraPhotoCount(4))
        assertEquals(5, extraPhotoCount(9))
        assertEquals(3, extraPhotoCount(7))
        assertEquals(0, extraPhotoCount(0))
    }

    @Test
    fun `주소의 photo 는 1 이상이고 있는 사진일 때만 사진 보기를 연다`() {
        assertNull(initialViewerIndex(0, 5))
        assertEquals(2, initialViewerIndex(2, 5))
        assertNull(initialViewerIndex(5, 5))
        assertNull(initialViewerIndex(-1, 5))
        assertNull(initialViewerIndex(1, 0))
    }

    @Test
    fun `공유 문구는 제목 · 장소와 기록 · 한 줄 순서이고 빈 값은 뺀다`() {
        assertEquals(
            "연남동 골목 한 바퀴\n연남동 · 47분 · 2.8km\nWalkLog에서 봤어요",
            buildLogShareText("연남동 골목 한 바퀴", "연남동", "47분 · 2.8km", "WalkLog에서 봤어요", "·"),
        )
        assertEquals(
            "제목\n47분 · 2.8km",
            buildLogShareText(" 제목 ", "  ", "47분 · 2.8km", "", "·"),
        )
    }

    @Test
    fun `누른 값이 서버에 아직 없으면 수를 하나 더하거나 뺀다`() {
        assertEquals(ReactionUi(active = false, count = 128), displayReaction(false, 128, pending = null))
        assertEquals(ReactionUi(active = true, count = 129), displayReaction(false, 128, pending = true))
        assertEquals(ReactionUi(active = false, count = 127), displayReaction(true, 128, pending = false))
    }

    @Test
    fun `서버가 이미 누른 값을 받았으면 두 번 세지 않는다`() {
        assertEquals(ReactionUi(active = true, count = 129), displayReaction(true, 129, pending = true))
        assertEquals(ReactionUi(active = false, count = 0), displayReaction(true, 0, pending = false))
    }

    @Test
    fun `핀은 위치가 있는 사진 중 처음 · 가운데 · 끝을 고른다`() {
        val photos = List(7) { i -> LogPhoto(url = "u$i", lat = 37.0 + i, lng = 127.0) } +
            LogPhoto(url = "no-location")
        assertEquals(listOf(0, 3, 6), pickPinPhotoIndices(photos))
        assertEquals(listOf(0, 1), pickPinPhotoIndices(photos.take(2)))
        assertEquals(emptyList<Int>(), pickPinPhotoIndices(listOf(LogPhoto(url = "x"))))
    }

    @Test
    fun `가로로 긴 경로는 상자 너비에 맞추고 위아래 가운데에 둔다`() {
        val route = listOf(
            RoutePoint(lat = 0.0, lng = 0.0, recordedAt = 0),
            RoutePoint(lat = 0.0, lng = 0.02, recordedAt = 1),
            RoutePoint(lat = 0.005, lng = 0.04, recordedAt = 2),
        )
        val drawing = fitCourse(route, emptyList(), aspect = 2f, pinIndices = emptyList())
        val points = drawing.segments.single()
        assertEquals(0f, points.first().x, 1e-4f)
        assertEquals(1f, points.last().x, 1e-4f)
        // 세로 폭은 가로의 1/8 이라 상자 높이의 1/4 만 쓰고 가운데(0.375 ~ 0.625)에 놓인다
        assertEquals(0.625f, points.first().y, 1e-3f)
        assertEquals(0.375f, points.last().y, 1e-3f)
        assertEquals(points.first(), drawing.start)
        assertEquals(points.last(), drawing.end)
    }

    @Test
    fun `북쪽이 위로 가고 세로로 긴 경로는 높이에 맞춘다`() {
        val route = listOf(
            RoutePoint(lat = 0.0, lng = 0.0, recordedAt = 0),
            RoutePoint(lat = 0.01, lng = 0.0, recordedAt = 1),
        )
        val points = fitCourse(route, emptyList(), aspect = 2f, pinIndices = emptyList()).segments.single()
        assertEquals(1f, points[0].y, 1e-4f)
        assertEquals(0f, points[1].y, 1e-4f)
        assertEquals(0.5f, points[0].x, 1e-4f)
    }

    @Test
    fun `GPS 가 끊긴 곳에서 선을 나누고 핀도 같은 상자에 넣는다`() {
        val route = listOf(
            RoutePoint(lat = 0.0, lng = 0.0, recordedAt = 0, segment = 0),
            RoutePoint(lat = 0.0, lng = 0.01, recordedAt = 1, segment = 0),
            RoutePoint(lat = 0.0, lng = 0.02, recordedAt = 2, segment = 1),
            RoutePoint(lat = 0.0, lng = 0.03, recordedAt = 3, segment = 1),
        )
        val photos = listOf(LogPhoto(url = "p", lat = 0.0, lng = 0.04))
        val drawing = fitCourse(route, photos, aspect = 2f, pinIndices = listOf(0))
        assertEquals(2, drawing.segments.size)
        val pin = drawing.pins.single()
        assertEquals(0, pin.photoIndex)
        assertEquals(1f, pin.point.x, 1e-4f)
        assertEquals(0.75f, drawing.end!!.x, 1e-4f)
    }

    @Test
    fun `점이 하나뿐이면 가운데, 없으면 빈 그림이다`() {
        val single = fitCourse(listOf(RoutePoint(37.5, 127.0, 0)), emptyList(), 2f, emptyList())
        assertEquals(CoursePoint(0.5f, 0.5f), single.start)
        assertEquals(CourseDrawing(), fitCourse(emptyList(), emptyList(), 2f, emptyList()))
    }

    @Test
    fun `내 로그 남의 로그 모두 작성자 아이디를 붙이고 빈 주소 사진은 뺀다`() {
        val author = User(uid = "other", name = "망원", handle = "mangwon_cat", photoUrl = "a.jpg")
        val photos = listOf(LogPhoto(url = "a"), LogPhoto(url = " "), LogPhoto(url = "b"))
        val like = ReactionUi(true, 13)
        val save = ReactionUi(false, 3)

        val others = log(authorId = "other", photos = photos)
            .toLogDetailUi(isMine = false, author = author, timeZone = seoul, like = like, save = save, visibilityOverride = null)
        assertEquals("@mangwon_cat", others.authorHandle)
        assertEquals("a.jpg", others.authorPhotoUrl)
        assertEquals(listOf("a", "b"), others.photos.map { it.url })
        assertEquals("a", others.heroUrl)
        assertEquals(13, others.likeCount)
        assertEquals("2.8", others.distanceText)

        val me = User(uid = "me", name = "석두", handle = "seokdu.walks", photoUrl = " ")
        val mine = log(photos = photos)
            .toLogDetailUi(isMine = true, author = me, timeZone = seoul, like = like, save = save, visibilityOverride = Visibility.PRIVATE)
        assertEquals("@seokdu.walks", mine.authorHandle)
        assertNull(mine.authorPhotoUrl)
        assertEquals(Visibility.PRIVATE, mine.visibility)

        val loading = log(photos = photos)
            .toLogDetailUi(isMine = true, author = null, timeZone = seoul, like = like, save = save, visibilityOverride = null)
        assertNull(loading.authorHandle)
    }

    @Test
    fun dateStampUsesTwoDigitYear() {
        assertEquals("26 11 18", logDateStamp(LogDateParts("2026.11.18", 2)))
    }

    @Test
    fun photoPagesShowTakenTimeInLocalZone() {
        val pages = toPhotoPages(
            listOf(LogPhoto(url = "a", takenAt = nov18Evening), LogPhoto(url = "b")),
            seoul,
        )
        assertEquals(listOf(LogPhotoPage("a", "18:42"), LogPhotoPage("b", null)), pages)
    }

    private fun sheet(
        screenHeight: Int = 874,
        miniTitleBottom: Int = 118,
        bigTitleHeight: Int = 140,
    ) = logSheetLayout(
        screenHeight = screenHeight.dp,
        sheetPeek = 254.dp,
        minDockTop = 132.dp,
        miniTitleBottom = miniTitleBottom.dp,
        gap = 12.dp,
        topBarBottom = 52.dp,
        bigTitleHeight = bigTitleHeight.dp,
        bigTitleBottomInset = 32.dp,
    )

    @Test
    fun logSheetLayout_portraitKeepsDesignDock() {
        assertEquals(LogSheetLayout(dockTop = 132.dp, peekTop = 620.dp, collapsed = false), sheet())
    }

    @Test
    fun logSheetLayout_largeFontPushesDockBelowMiniTitle() {
        val layout = sheet(miniTitleBottom = 150)
        assertEquals(162.dp, layout.dockTop)
        assertFalse(layout.collapsed)
    }

    @Test
    fun logSheetLayout_shortScreenCollapses() {
        // 가로 화면: 처음 보이는 위가 멈추는 위보다 높아 움직일 거리가 없다
        val layout = sheet(screenHeight = 380)
        assertTrue(layout.collapsed)
        assertEquals(layout.dockTop, layout.peekTop)
    }

    @Test
    fun logSheetLayout_bigTitleHittingTopBarCollapses() {
        // 620 - 32 - 540 = 48 < 52: 큰 제목 위 끝이 위 버튼 줄 아래로 내려오지 못한다
        assertTrue(sheet(bigTitleHeight = 540).collapsed)
        assertFalse(sheet(bigTitleHeight = 536).collapsed)
    }

    @Test
    fun `시트를 올리는 한 번의 밀기는 멈추는 선에서 끊긴다`() {
        // dock 500, 지금 480: 20만 더 올라가고 나머지 30은 먹는다
        assertEquals(-30f, sheetDockOverflow(startValue = 0f, value = 480f, dock = 500f, deltaY = -50f), 0.001f)
        assertEquals(0f, sheetDockOverflow(startValue = 0f, value = 400f, dock = 500f, deltaY = -50f), 0.001f)
        // 이미 dock 에 닿았으면 다 먹는다 (던지기 남은 힘)
        assertEquals(-50f, sheetDockOverflow(startValue = 0f, value = 500f, dock = 500f, deltaY = -50f), 0.001f)
        // 내리는 쪽은 막지 않는다
        assertEquals(0f, sheetDockOverflow(startValue = 0f, value = 480f, dock = 500f, deltaY = 50f), 0.001f)
    }

    @Test
    fun `시트 안 스크롤을 내리는 한 번의 밀기는 멈추는 선에서 끊긴다`() {
        assertEquals(30f, sheetDockOverflow(startValue = 900f, value = 520f, dock = 500f, deltaY = 50f), 0.001f)
        assertEquals(50f, sheetDockOverflow(startValue = 900f, value = 500f, dock = 500f, deltaY = 50f), 0.001f)
        assertEquals(0f, sheetDockOverflow(startValue = 900f, value = 520f, dock = 500f, deltaY = -50f), 0.001f)
    }

    @Test
    fun `멈추는 선에서 시작한 밀기는 막지 않는다`() {
        assertEquals(0f, sheetDockOverflow(startValue = 500f, value = 500f, dock = 500f, deltaY = -50f), 0.001f)
        assertEquals(0f, sheetDockOverflow(startValue = 500f, value = 500f, dock = 500f, deltaY = 50f), 0.001f)
    }

    @Test
    fun `손으로 미는 중이 아니면 멈추는 선에서 막지 않는다`() {
        // 접근성 스크롤 · 키보드 · 마우스 휠은 시작 위치가 없다
        assertEquals(0f, sheetDockOverflow(startValue = Float.NaN, value = 500f, dock = 500f, deltaY = -50f), 0.001f)
        assertEquals(0f, sheetDockOverflow(startValue = Float.NaN, value = 500f, dock = 500f, deltaY = 50f), 0.001f)
        assertFalse(heldAtDock(startValue = Float.NaN, value = 500f, dock = 500f))
    }

    @Test
    fun `멈추는 선에서 1 안쪽으로 시작하면 막지 않고 그 밖이면 막는다`() {
        assertEquals(0f, sheetDockOverflow(startValue = 499.5f, value = 500f, dock = 500f, deltaY = -50f), 0.001f)
        assertEquals(-50f, sheetDockOverflow(startValue = 498.5f, value = 500f, dock = 500f, deltaY = -50f), 0.001f)
        assertEquals(0f, sheetDockOverflow(startValue = 500.5f, value = 500f, dock = 500f, deltaY = 50f), 0.001f)
        assertEquals(50f, sheetDockOverflow(startValue = 501.5f, value = 500f, dock = 500f, deltaY = 50f), 0.001f)
    }

    @Test
    fun `멈추는 선에서 끊겨 서 있을 때만 던지기를 끝낸다`() {
        assertTrue(heldAtDock(startValue = 0f, value = 500f, dock = 500f))
        assertTrue(heldAtDock(startValue = 900f, value = 500f, dock = 500.4f))
        assertFalse(heldAtDock(startValue = 0f, value = 480f, dock = 500f))
        assertFalse(heldAtDock(startValue = 499.5f, value = 500f, dock = 500f))
        assertTrue(heldAtDock(startValue = 498.5f, value = 500f, dock = 500f))
    }

    // dock 1000, 던지기 기준 300, 움직임 기준 60
    private fun settle(start: Float, value: Float, velocityY: Float = 0f) =
        sheetSettleTarget(start, value, dock = 1000f, velocityY = velocityY, flingThreshold = 300f, moveThreshold = 60f)

    @Test
    fun `천천히 올리다 놓으면 움직인 방향으로 붙는다`() {
        assertEquals(1000f, settle(start = 0f, value = 60f)!!, 0.001f)
        assertEquals(1000f, settle(start = 0f, value = 400f)!!, 0.001f)
        assertEquals(0f, settle(start = 1000f, value = 940f)!!, 0.001f)
        assertEquals(0f, settle(start = 1000f, value = 700f)!!, 0.001f)
    }

    @Test
    fun `빠르게 던지면 움직인 거리와 상관없이 던진 방향으로 붙는다`() {
        // 손가락이 위로 가면 속도가 음수, 시트는 dock 으로
        assertEquals(1000f, settle(start = 0f, value = 10f, velocityY = -301f)!!, 0.001f)
        assertEquals(0f, settle(start = 1000f, value = 990f, velocityY = 301f)!!, 0.001f)
        // 올리다가 아래로 던지면 던진 쪽
        assertEquals(0f, settle(start = 0f, value = 700f, velocityY = 500f)!!, 0.001f)
        assertEquals(1000f, settle(start = 1000f, value = 300f, velocityY = -500f)!!, 0.001f)
        // 기준과 같으면 던진 것으로 보지 않는다
        assertEquals(0f, settle(start = 0f, value = 10f, velocityY = -300f)!!, 0.001f)
    }

    @Test
    fun `조금만 움직이고 놓으면 시작한 쪽으로 돌아간다`() {
        assertEquals(0f, settle(start = 0f, value = 59f)!!, 0.001f)
        assertEquals(1000f, settle(start = 1000f, value = 941f)!!, 0.001f)
        // 중간에서 잡았으면 가까운 쪽
        assertEquals(1000f, settle(start = 600f, value = 620f)!!, 0.001f)
        assertEquals(0f, settle(start = 400f, value = 380f)!!, 0.001f)
    }

    @Test
    fun `손으로 민 게 아니거나 peek · dock 에 있으면 붙이지 않는다`() {
        assertNull(settle(start = Float.NaN, value = 500f, velocityY = -900f))
        assertNull(settle(start = 0f, value = 0f, velocityY = -900f))
        assertNull(settle(start = 0f, value = 1000f))
        assertNull(settle(start = 0f, value = 999.5f))
        // 시트 안을 스크롤하다 dock 에서 끊긴 경우
        assertNull(settle(start = 1500f, value = 1000f, velocityY = 900f))
        assertNull(settle(start = 1500f, value = 1200f))
    }

    @Test
    fun `던지기는 dock 에서 막힌 쪽으로 갈 때만 걸린 것으로 본다`() {
        // dock 아래에서 시작: 위(+)로만 막힌다
        assertTrue(flingBlockedAtDock(startValue = 0f, value = 500f, dock = 500f, pixels = 0.4f))
        assertFalse(flingBlockedAtDock(startValue = 0f, value = 500f, dock = 500f, pixels = -0.4f))
        // dock 위에서 시작: 아래(-)로만 막힌다
        assertTrue(flingBlockedAtDock(startValue = 900f, value = 500f, dock = 500f, pixels = -0.4f))
        assertFalse(flingBlockedAtDock(startValue = 900f, value = 500f, dock = 500f, pixels = 0.4f))
        // dock 에서 시작했거나 dock 에 있지 않으면 막지 않는다
        assertFalse(flingBlockedAtDock(startValue = 500f, value = 500f, dock = 500f, pixels = 0.4f))
        assertFalse(flingBlockedAtDock(startValue = 0f, value = 480f, dock = 500f, pixels = 0.4f))
        assertFalse(flingBlockedAtDock(startValue = Float.NaN, value = 500f, dock = 500f, pixels = 0.4f))
    }

    @Test
    fun `권한 오류와 없다는 오류만 없는 로그로 보고 나머지는 실패로 둔다`() {
        assertTrue(readsAsMissingLog(PermissionDeniedException()))
        assertTrue(readsAsMissingLog(NotFoundException()))
        assertFalse(readsAsMissingLog(NetworkException(null)))
        assertFalse(readsAsMissingLog(TooManyRequestsException()))
        assertFalse(readsAsMissingLog(InvalidHandleException("x")))
        assertFalse(readsAsMissingLog(UnknownDataException(IllegalStateException())))
        assertFalse(readsAsMissingLog(IllegalStateException()))
    }

    @Test
    fun `네트워크 오류만 인터넷 연결 안내로 가른다`() {
        assertTrue(isNetworkLoadError(NetworkException(null)))
        assertFalse(isNetworkLoadError(TooManyRequestsException()))
        assertFalse(isNetworkLoadError(UnknownDataException(IllegalStateException())))
        assertFalse(isNetworkLoadError(IllegalStateException()))
    }

    @Test
    fun `작성자 줄 칸은 peek 에서 0이고 시트를 올린 만큼 늘어나 제 높이에서 멈춘다`() {
        assertEquals(0, sheetAuthorVisibleHeight(value = 0f, fullHeight = 120))
        assertEquals(40, sheetAuthorVisibleHeight(value = 40f, fullHeight = 120))
        assertEquals(41, sheetAuthorVisibleHeight(value = 40.6f, fullHeight = 120))
        assertEquals(120, sheetAuthorVisibleHeight(value = 120f, fullHeight = 120))
        assertEquals(120, sheetAuthorVisibleHeight(value = 900f, fullHeight = 120))
        assertEquals(0, sheetAuthorVisibleHeight(value = -10f, fullHeight = 120))
    }

    @Test
    fun `작성자 줄은 시트가 늘 펼쳐진 화면이면 다 보이고 높이가 0이면 칸도 0이다`() {
        assertEquals(120, sheetAuthorVisibleHeight(value = Float.POSITIVE_INFINITY, fullHeight = 120))
        assertEquals(0, sheetAuthorVisibleHeight(value = 50f, fullHeight = 0))
    }

    @Test
    fun `사진 위 작성자 박스는 시트가 덜 드러났을 때만 누르기를 맡는다`() {
        assertTrue(heroAuthorActive(collapsed = false, revealed = false))
        assertFalse(heroAuthorActive(collapsed = false, revealed = true))
        assertFalse(heroAuthorActive(collapsed = true, revealed = false))
        assertFalse(heroAuthorActive(collapsed = true, revealed = true))
    }

    private val authorBox = Rect(left = 20f, top = 300f, right = 160f, bottom = 330f)

    @Test
    fun `박스 안을 누르고 떼면 탭을 넘긴다`() {
        assertTrue(isHeroAuthorTap(true, authorBox, down = Offset(30f, 310f), up = Offset(32f, 312f)))
        // 사진 쪽 왼끝과 아이디 쪽 오른끝 모두 한 박스다
        assertTrue(isHeroAuthorTap(true, authorBox, down = Offset(20f, 300f), up = Offset(20f, 300f)))
        assertTrue(isHeroAuthorTap(true, authorBox, down = Offset(159f, 329f), up = Offset(159f, 329f)))
    }

    @Test
    fun `박스 밖이거나 밖에서 떼면 넘기지 않는다`() {
        assertFalse(isHeroAuthorTap(true, authorBox, down = Offset(200f, 310f), up = Offset(200f, 310f)))
        assertFalse(isHeroAuthorTap(true, authorBox, down = Offset(30f, 290f), up = Offset(30f, 290f)))
        assertFalse(isHeroAuthorTap(true, authorBox, down = Offset(30f, 310f), up = Offset(170f, 310f)))
        assertFalse(isHeroAuthorTap(true, authorBox, down = Offset(170f, 310f), up = Offset(30f, 310f)))
    }

    @Test
    fun `박스가 꺼졌거나 자리를 모르면 넘기지 않는다`() {
        assertFalse(isHeroAuthorTap(false, authorBox, down = Offset(30f, 310f), up = Offset(30f, 310f)))
        assertFalse(isHeroAuthorTap(true, null, down = Offset(30f, 310f), up = Offset(30f, 310f)))
    }
}
