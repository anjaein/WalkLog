package com.example.walklog.feature.discover.detail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.feature.discover.formatDistanceKm
import com.example.walklog.feature.discover.formatHandle
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/** 사진 칸은 2×2까지 보이고, 넘치면 마지막 칸에 남은 장수(+N)를 덮는다. */
const val LOG_GRID_MAX_CELLS = 4

/** 작은 코스 지도에 꽂는 사진 핀 수. */
const val COURSE_MAX_PINS = 3

/** 피그마 작은 코스 지도 362×180. */
const val COURSE_CARD_ASPECT = 362f / 180f

private const val RADIANS_PER_DEGREE = Math.PI / 180.0

/** 로그인한 사용자가 쓴 로그면 내 로그. 경로(log · post)가 아니라 작성자로 가려서 어느 주소로 열어도 같은 화면이 된다. */
fun isMyLog(authorId: String, currentUid: String?): Boolean =
    currentUid != null && currentUid.isNotBlank() && authorId == currentUid

/**
 * 로그 구독이 이 오류로 끝나면 실패가 아니라 없는 로그로 본다.
 * 보안 규칙이 남의 나만 보기 로그 읽기를 막으면 권한 오류가 오는데, 사용자에게는 없는 로그와 구분하지 않는다.
 */
fun readsAsMissingLog(error: Throwable): Boolean =
    error is PermissionDeniedException || error is NotFoundException

fun isNetworkLoadError(error: Throwable): Boolean = error is NetworkException

/** dayOfWeekIndex 는 월요일 0 ~ 일요일 6. */
data class LogDateParts(val dateText: String, val dayOfWeekIndex: Int)

fun logDateParts(epochMillis: Long, timeZone: TimeZone): LogDateParts {
    val calendar = Calendar.getInstance(timeZone, Locale.ROOT).apply { timeInMillis = epochMillis }
    val date = String.format(
        Locale.ROOT,
        "%04d.%02d.%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
    // Calendar 는 일요일이 1, 토요일이 7이다
    val mondayFirst = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    return LogDateParts(date, mondayFirst)
}

/** 사진 보기 머리의 Doto 날짜. "2026.11.18" → "26 11 18". */
fun logDateStamp(parts: LogDateParts): String {
    val pieces = parts.dateText.split('.')
    if (pieces.size != 3) return parts.dateText
    return "${pieces[0].takeLast(2)} ${pieces[1]} ${pieces[2]}"
}

/** 사진 보기 한 장씩. 찍은 시각을 모르면 시각 자리를 비운다. */
fun toPhotoPages(photos: List<LogPhoto>, timeZone: TimeZone): List<LogPhotoPage> = photos.map { photo ->
    val takenAtText = photo.takenAt?.let { millis ->
        val calendar = Calendar.getInstance(timeZone, Locale.ROOT).apply { timeInMillis = millis }
        String.format(Locale.ROOT, "%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
    }
    LogPhotoPage(url = photo.url, takenAtText = takenAtText)
}

/** "2026.11.18 · 수". weekdayLabels 는 월요일부터 7개, format 은 "%1$s · %2$s" 꼴이다. */
fun formatLogDateLine(parts: LogDateParts, weekdayLabels: List<String>, format: String): String {
    val weekday = weekdayLabels.getOrNull(parts.dayOfWeekIndex).orEmpty()
    return if (weekday.isEmpty()) parts.dateText else String.format(Locale.ROOT, format, parts.dateText, weekday)
}

/** 2×2 칸에 다 못 보여 준 사진 수. 0이면 +N 을 그리지 않는다. */
fun extraPhotoCount(photoCount: Int, maxCells: Int = LOG_GRID_MAX_CELLS): Int =
    (photoCount - maxCells).coerceAtLeast(0)

/** 사진 칸 수. */
fun gridCellCount(photoCount: Int, maxCells: Int = LOG_GRID_MAX_CELLS): Int =
    photoCount.coerceIn(0, maxCells)

/** 주소의 photo 로 사진 보기를 바로 열지. 0(기본값)이거나 없는 번호면 열지 않는다. */
fun initialViewerIndex(requested: Int, photoCount: Int): Int? =
    requested.takeIf { it in 1 until photoCount }

/**
 * 시트가 멈추는 위(dockTop)와 처음 보이는 위(peekTop). collapsed 면 큰 제목 없이 시트가 처음부터 다 올라와 있고 작은 제목만 보인다.
 * 글자를 키우면 작은 제목이 길어지므로 dockTop 은 작은 제목 아래 끝 + gap 보다 위로 가지 않는다.
 * 가로 화면처럼 높이가 모자라 시트가 처음부터 dockTop 위에 걸리거나, 큰 제목이 위 버튼 줄과 겹치면 collapsed 다.
 */
internal data class LogSheetLayout(val dockTop: Dp, val peekTop: Dp, val collapsed: Boolean)

internal fun logSheetLayout(
    screenHeight: Dp,
    sheetPeek: Dp,
    minDockTop: Dp,
    miniTitleBottom: Dp,
    gap: Dp,
    topBarBottom: Dp,
    bigTitleHeight: Dp,
    bigTitleBottomInset: Dp,
): LogSheetLayout {
    val dockTop = maxOf(minDockTop, miniTitleBottom + gap)
    val rawPeek = screenHeight - sheetPeek
    val collapsed = rawPeek <= dockTop || rawPeek - bigTitleBottomInset - bigTitleHeight < topBarBottom
    return LogSheetLayout(dockTop = dockTop, peekTop = if (collapsed) dockTop else rawPeek, collapsed = collapsed)
}

/**
 * 시트 올리기와 시트 안 스크롤이 한 스크롤이라, 한 번 민 힘이 멈추는 선(dock)을 넘어 이어지지 않게 넘친 만큼을 먹는다.
 * 손을 댈 때 dock 아래였으면 dock 위로, 위였으면 dock 아래로 못 간다. dock 에 딱 있었으면 막지 않는다.
 * startValue 가 NaN 이면 손으로 미는 중이 아니다(접근성 스크롤 · 키보드 · 마우스 휠). 이때는 막지 않는다.
 * deltaY 는 nested scroll 의 available.y (손가락이 위로 가면 음수, 그만큼 value 가 는다). 돌려주는 값은 먹을 양이다.
 */
internal fun sheetDockOverflow(startValue: Float, value: Float, dock: Float, deltaY: Float): Float = when {
    startValue.isNaN() -> 0f
    startValue < dock - DOCK_SLOP && deltaY < 0f -> {
        val room = (dock - value).coerceAtLeast(0f)
        if (-deltaY > room) deltaY + room else 0f
    }
    startValue > dock + DOCK_SLOP && deltaY > 0f -> {
        val room = (value - dock).coerceAtLeast(0f)
        if (deltaY > room) deltaY - room else 0f
    }
    else -> 0f
}

/** 손으로 민 스크롤이 dock 에서 끊겨 서 있는지. 이때는 남은 던지기를 끝내고 그 힘도 dock 이 먹는다. */
internal fun heldAtDock(startValue: Float, value: Float, dock: Float): Boolean =
    !startValue.isNaN() && abs(startValue - dock) > DOCK_SLOP && abs(value - dock) <= DOCK_SLOP

/**
 * 던지기가 dock 에 걸려 더 못 가는지. 막힌 쪽(dock 아래에서 시작했으면 위, 위에서 시작했으면 아래)으로 가려 할 때만 걸린 것으로 본다.
 * 그래야 dock 에서 반대로 천천히 던져 첫 프레임이 1px 도 안 움직였을 때 던지기가 끝나 버리지 않는다.
 * pixels 는 던지기 scrollBy 값이라 양수면 value 가 는다.
 */
internal fun flingBlockedAtDock(startValue: Float, value: Float, dock: Float, pixels: Float): Boolean {
    if (!heldAtDock(startValue, value, dock)) return false
    return if (startValue < dock) pixels > 0f else pixels < 0f
}

/**
 * 시트 작성자 줄 칸의 보이는 높이(px). peek(0)에서는 0이고, 시트를 올린 만큼 늘어나 fullHeight 에서 멈춘다.
 * 올린 만큼 칸이 늘어나므로 그동안 아래 글은 화면에서 제자리에 있고 시트 위 끝만 올라간다.
 */
internal fun sheetAuthorVisibleHeight(value: Float, fullHeight: Int): Int =
    if (fullHeight <= 0) 0 else value.coerceIn(0f, fullHeight.toFloat()).roundToInt()

/** 작성자 누르기는 사진 위 박스와 시트 작성자 줄이 번갈아 맡는다. 사진 위 박스는 시트가 덜 드러났을 때만 맡는다. */
internal fun heroAuthorActive(collapsed: Boolean, revealed: Boolean): Boolean = !collapsed && !revealed

/** 사진 위 작성자 박스를 덮은 스크롤 영역에서 받은 탭을 박스로 넘길지. 누른 자리 · 뗀 자리 모두 박스 안이어야 한다. */
internal fun isHeroAuthorTap(active: Boolean, box: Rect?, down: Offset, up: Offset): Boolean =
    active && box != null && box.contains(down) && box.contains(up)

/**
 * 손을 뗐을 때 시트가 peek(0)과 dock 사이에 떠 있으면 붙일 곳. 중간이 아니거나 손으로 민 게 아니면(startValue NaN) null.
 * 빠르게 던졌으면 던진 방향, 아니면 손을 댄 뒤 움직인 방향(moveThreshold 이상)으로 붙이고, 조금만 움직였으면 시작 쪽으로 돌아간다.
 * velocityY 는 nested scroll 속도라 손가락이 위로 가면 음수다(시트가 올라가는 쪽).
 */
internal fun sheetSettleTarget(
    startValue: Float,
    value: Float,
    dock: Float,
    velocityY: Float,
    flingThreshold: Float,
    moveThreshold: Float,
): Float? {
    if (startValue.isNaN() || value <= 0f || value >= dock - DOCK_SLOP) return null
    return when {
        velocityY < -flingThreshold -> dock
        velocityY > flingThreshold -> 0f
        value - startValue >= moveThreshold -> dock
        startValue - value >= moveThreshold -> 0f
        startValue >= dock / 2f -> dock
        else -> 0f
    }
}

private const val DOCK_SLOP = 1f

/**
 * 공유 문구. 빈 줄은 뺀다.
 * 예: "연남동 골목 한 바퀴\n연남동 · 47분 · 2.8km\nWalkLog에서 …"
 */
fun buildLogShareText(title: String, place: String, stats: String, footer: String, separator: String): String {
    val meta = listOf(place.trim(), stats.trim()).filter { it.isNotEmpty() }.joinToString(" $separator ")
    return listOf(title.trim(), meta, footer.trim()).filter { it.isNotEmpty() }.joinToString("\n")
}

/** 좋아요 · 저장 버튼 한 개의 보이는 상태. */
data class ReactionUi(val active: Boolean, val count: Int)

/**
 * 서버 값 위에 아직 확정되지 않은 내 누름(pending)을 얹는다.
 * 서버가 이미 같은 상태면 서버 수를 그대로 쓰고, 아직이면 수를 하나 더하거나 뺀다. 그래야 응답과 구독 값이 어느 쪽이 먼저 와도 두 번 세지 않는다.
 */
fun displayReaction(serverActive: Boolean, serverCount: Int, pending: Boolean?): ReactionUi {
    val active = pending ?: serverActive
    val diff = when {
        pending == null || pending == serverActive -> 0
        pending -> 1
        else -> -1
    }
    return ReactionUi(active, (serverCount + diff).coerceAtLeast(0))
}

/** 0..1 로 맞춘 지도 위 위치. x 는 카드 너비, y 는 카드 높이에 대한 비율이다. */
data class CoursePoint(val x: Float, val y: Float)

data class CoursePin(val point: CoursePoint, val photoIndex: Int, val url: String)

/** segments 는 GPS 가 끊긴 곳마다 나뉜 선들. 시작 · 끝 점은 첫 선의 처음과 마지막 선의 끝이다. */
data class CourseDrawing(
    val segments: List<List<CoursePoint>> = emptyList(),
    val pins: List<CoursePin> = emptyList(),
) {
    val start: CoursePoint? get() = segments.firstOrNull { it.isNotEmpty() }?.first()
    val end: CoursePoint? get() = segments.lastOrNull { it.isNotEmpty() }?.last()
}

/** 위치가 있는 사진 중 핀으로 꽂을 것: 처음 · 가운데 · 끝처럼 고르게 고른다. 돌려주는 값은 photos 안의 번호다. */
fun pickPinPhotoIndices(photos: List<LogPhoto>, max: Int = COURSE_MAX_PINS): List<Int> {
    val located = photos.indices.filter { photos[it].lat != null && photos[it].lng != null && photos[it].url.isNotBlank() }
    if (located.size <= max) return located
    if (max <= 0) return emptyList()
    if (max == 1) return listOf(located.first())
    return (0 until max).map { i -> located[(i * (located.size - 1)) / (max - 1)] }.distinct()
}

/**
 * 경로와 핀 위치를 aspect(너비 / 높이) 비율의 상자 안에 비율을 지켜 가운데로 맞춘다.
 * 걷는 거리 정도면 평면으로 봐도 되므로, 경도는 가운데 위도의 cos 만큼 줄여 가로세로 비율만 맞춘다.
 * 점이 하나뿐이거나 모두 같은 곳이면 가운데에 둔다.
 */
fun fitCourse(route: List<RoutePoint>, photos: List<LogPhoto>, aspect: Float, pinIndices: List<Int>): CourseDrawing {
    val pinSources = pinIndices.mapNotNull { index ->
        val photo = photos.getOrNull(index) ?: return@mapNotNull null
        val lat = photo.lat ?: return@mapNotNull null
        val lng = photo.lng ?: return@mapNotNull null
        Triple(index, photo.url, lat to lng)
    }
    val validRoute = route.filter { it.lat.isFinite() && it.lng.isFinite() }
    val all = validRoute.map { it.lat to it.lng } + pinSources.map { it.third }
    if (all.isEmpty() || aspect <= 0f || !aspect.isFinite()) return CourseDrawing()

    val meanLat = all.sumOf { it.first } / all.size
    val lngScale = cos(meanLat * RADIANS_PER_DEGREE).coerceAtLeast(0.01)
    fun planeX(lng: Double) = lng * lngScale
    fun planeY(lat: Double) = -lat

    val minX = all.minOf { planeX(it.second) }
    val maxX = all.maxOf { planeX(it.second) }
    val minY = all.minOf { planeY(it.first) }
    val maxY = all.maxOf { planeY(it.first) }
    val spanX = maxX - minX
    val spanY = maxY - minY
    // 상자 높이를 1, 너비를 aspect 로 두고 계산한다
    val scale = when {
        spanX <= 0.0 && spanY <= 0.0 -> 0.0
        spanX <= 0.0 -> 1.0 / spanY
        spanY <= 0.0 -> aspect / spanX
        else -> minOf(aspect / spanX, 1.0 / spanY)
    }
    val offsetX = (aspect - spanX * scale) / 2.0
    val offsetY = (1.0 - spanY * scale) / 2.0

    fun project(lat: Double, lng: Double) = CoursePoint(
        x = ((offsetX + (planeX(lng) - minX) * scale) / aspect).toFloat(),
        y = (offsetY + (planeY(lat) - minY) * scale).toFloat(),
    )

    val segments = validRoute
        .groupConsecutiveBy { it.segment }
        .map { segment -> segment.map { project(it.lat, it.lng) } }
    val pins = pinSources.map { (index, url, latLng) -> CoursePin(project(latLng.first, latLng.second), index, url) }
    return CourseDrawing(segments, pins)
}

// 같은 segment 번호가 이어지는 동안을 한 선으로 묶는다
private fun <T, K> List<T>.groupConsecutiveBy(key: (T) -> K): List<List<T>> {
    val groups = mutableListOf<MutableList<T>>()
    var lastKey: K? = null
    for (item in this) {
        val k = key(item)
        if (groups.isEmpty() || k != lastKey) groups.add(mutableListOf())
        groups.last().add(item)
        lastKey = k
    }
    return groups
}

/** 로그 하나를 화면 값으로. author 는 내 로그든 남의 로그든 그 로그 작성자의 프로필이다. */
fun WalkLog.toLogDetailUi(
    isMine: Boolean,
    author: User?,
    timeZone: TimeZone,
    like: ReactionUi,
    save: ReactionUi,
    visibilityOverride: Visibility?,
): LogDetailUi {
    // 주소가 빈 사진은 빼고, 사진 칸 · 사진 보기 · 핀 번호를 모두 이 목록 기준으로 맞춘다
    val shownPhotos = photos.filter { it.url.isNotBlank() }
    val pinIndices = pickPinPhotoIndices(shownPhotos)
    return LogDetailUi(
        logId = id,
        authorId = authorId,
        isMine = isMine,
        title = title,
        text = text,
        place = place,
        date = logDateParts(startedAt, timeZone),
        minutes = minutes.coerceAtLeast(0),
        distanceText = formatDistanceKm(distanceKm),
        photos = shownPhotos,
        course = fitCourse(route, shownPhotos, COURSE_CARD_ASPECT, pinIndices),
        visibility = visibilityOverride ?: visibility,
        likeCount = like.count,
        saveCount = save.count,
        authorHandle = formatHandle(author?.handle),
        authorPhotoUrl = author?.photoUrl?.takeIf { it.isNotBlank() },
    )
}
