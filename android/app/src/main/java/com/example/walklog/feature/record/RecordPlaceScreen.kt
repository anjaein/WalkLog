package com.example.walklog.feature.record

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.example.walklog.ui.theme.RecordingDimensions
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapCamera
import com.example.walklog.data.map.WalkMapProjection
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.distanceMeters
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.RecordPlaceDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt

/** ② 위에 차례로 겹쳐 여는 판: 위치 정하기 → 주소로 찾기 · 사진 고르기 (프로토타입 openPlace · openAddr · openPick). */
internal enum class RecordPanel { NONE, PLACE, ADDRESS, PICK }

/**
 * '추가' → 위치 정하기 → 주소로 찾기 · 사진 고르기를 [panel]에 따라 겹쳐 연다. 로그 남기기 ②와 기록 중 지도가 함께 쓴다.
 * 판을 여닫는 일과 지도 칸을 화면 끝까지 넓히는 일은 부르는 화면이 맡는다. 인자는 [RecordPlacePanel] · [RecordPhotoPicker]와 같다.
 * [onPicked]는 판을 닫은 뒤 고른 사진과 놓은 시각을 받는다.
 */
@Composable
internal fun RecordPlaceFlow(
    panel: RecordPanel,
    onPanel: (RecordPanel) -> Unit,
    route: WalkRoute,
    projection: WalkMapProjection?,
    camera: WalkMapCamera?,
    mapOrigin: Offset,
    placeTime: Long?,
    onPlaceTime: (Long) -> Unit,
    dayStartMillis: Long?,
    isYesterday: Boolean,
    excluded: Set<Uri>,
    remaining: Int,
    onPicked: (uris: List<Uri>, placedAt: Long) -> Unit,
) {
    val motion = WalkLogTheme.motion
    var searchPick by remember { mutableStateOf<SearchPick?>(null) }
    // 열 때는 흐림이 걷히며 버튼이 12 올라오고, 닫을 때는 0.2초 동안 흐려지며 8 내려간다 (.rc-panel · .rc-panel.leaving)
    AnimatedVisibility(
        panel != RecordPanel.NONE,
        enter = fadeIn(tween(motion.duration, easing = motion.easeOut)),
        exit = fadeOut(tween(motion.overlayExit, easing = motion.easeOut)),
    ) {
        RecordPlacePanel(
            panel != RecordPanel.NONE, route, projection, camera, mapOrigin, placeTime, searchPick,
            isAddressSearchAvailable(),
            onTime = onPlaceTime, onClose = { onPanel(RecordPanel.NONE) },
            onSearch = { onPanel(RecordPanel.ADDRESS) }, onPut = { onPanel(RecordPanel.PICK) },
        )
    }
    when (panel) {
        RecordPanel.ADDRESS -> RecordAddressSearch(
            route,
            onCancel = { onPanel(RecordPanel.PLACE) },
            onPicked = { place, onCourse ->
                route.nearestPoint(onCourse)?.let {
                    onPlaceTime(it.timestampMillis)
                    searchPick = SearchPick(place, it.position)
                }
                onPanel(RecordPanel.PLACE)
            },
        )
        RecordPanel.PICK -> {
            val at = placeTime
            if (at != null && dayStartMillis != null) RecordPhotoPicker(
                aroundMillis = at, dayStartMillis = dayStartMillis, isYesterday = isYesterday,
                excluded = excluded, remaining = remaining,
                onBack = { onPanel(RecordPanel.PLACE) },
                onPicked = { uris ->
                    onPanel(RecordPanel.NONE)
                    onPicked(uris, at)
                },
            )
        }
        else -> Unit
    }
}

/**
 * 주소로 찾기에서 고른 곳([place])과 그 코스 위 점([pin]). 일부러 data class 가 아니다:
 * 고를 때마다 새 값이라, 같은 곳을 다시 골라도 그사이 옮긴 지도를 다시 데려온다.
 */
internal class SearchPick(val place: GeoPoint, val pin: GeoPoint)

/**
 * ② '추가' → 위치 정하기 (프로토타입 record.js openPlace). 지도를 누르면 검은 핀이 코스 위 가장 가까운 점에 붙고,
 * 그 시각이 [time]이 된다. 판은 바탕 없이 ②의 지도(화면 끝까지 넓혀 둔 것) 위에 핀과 버튼만 그린다.
 * 코스는 ②와 같은 자리 · 크기로 보인다(.rc-pmap · .rc-pbox).
 * [mapOrigin]은 ② 지도 칸의 왼쪽 위(이 판 기준)로, [projection] 좌표가 그 칸 기준이라 더해서 쓴다.
 * 판이 손가락을 먼저 받는다. 핀 위에서 시작해 끌면 핀을 코스를 따라 옮기고, 그 밖에서 끌거나 두 손가락이면 [camera]로
 * 지도를 옮기 · 키운다(프로토타입은 판에서 지도를 움직이지 않았다).
 * [searchPick]이 바뀌면(주소로 찾기에서 고른 뒤) 찾은 곳을 버튼 사이 보이는 곳 가운데로 옮기고, 그러면 핀이 그 밖이면 둘 다 보일 만큼만 줄인다.
 * [open]이 false 면 닫히며 흐려지는 중이라 손가락을 받지 않는다.
 */
@Composable
internal fun AnimatedVisibilityScope.RecordPlacePanel(
    open: Boolean,
    route: WalkRoute,
    projection: WalkMapProjection?,
    camera: WalkMapCamera?,
    mapOrigin: Offset,
    time: Long?,
    searchPick: SearchPick?,
    searchAvailable: Boolean,
    onTime: (Long) -> Unit,
    onClose: () -> Unit,
    onSearch: () -> Unit,
    onPut: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val type = WalkLogTheme.typography
    val motion = WalkLogTheme.motion
    val density = LocalDensity.current
    val point = remember(route, time) { time?.let(route::pointAtTime) }
    var dragging by remember { mutableStateOf(false) }
    val currentRoute by rememberUpdatedState(route)
    val currentProjection by rememberUpdatedState(projection)
    val currentCamera by rememberUpdatedState(camera)
    val currentOrigin by rememberUpdatedState(mapOrigin)
    val currentTime by rememberUpdatedState(time)
    val currentPoint by rememberUpdatedState(point)
    val setTime by rememberUpdatedState(onTime)
    val currentOpen by rememberUpdatedState(open)
    val reduceMotion = rememberReduceMotion()
    var panelSize by remember { mutableStateOf(Size.Zero) }
    var controlsBottom by remember { mutableFloatStateOf(0f) }
    var actionsTop by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(searchPick) {
        val pick = searchPick ?: return@LaunchedEffect
        val margin = with(density) { spacing.s16.toPx() }
        val visible = Rect(margin, controlsBottom + with(density) { RecordPlaceDimensions.dropHeight.toPx() },
            panelSize.width - margin, actionsTop)
        if (visible.isEmpty) return@LaunchedEffect
        currentCamera?.reveal(pick.place, pick.pin, visible.translate(-currentOrigin), if (reduceMotion) 0 else motion.duration, motion.easeOut)
    }
    val controls = Modifier.animateEnterExit(
        enter = slideInVertically(tween(motion.duration, easing = motion.easeOut)) {
            with(density) { RecordingDimensions.enterOffset.roundToPx() }
        },
        exit = slideOutVertically(tween(motion.overlayExit, easing = motion.easeOut)) {
            with(density) { RecordPlaceDimensions.leaveOffset.roundToPx() }
        },
    )
    BackHandler(enabled = open, onBack = onClose)
    val close = { if (currentOpen) onClose() }
    val search = { if (currentOpen) onSearch() }
    val put = { if (currentOpen) onPut() }

    Box(Modifier.fillMaxSize().onSizeChanged { panelSize = Size(it.width.toFloat(), it.height.toFloat()) }) {
        Box(
            Modifier.matchParentSize().pointerInput(Unit) {
                var dragTime: Long? = null
                val reach = viewConfiguration.minimumTouchTargetSize.width.toPx()
                placeOrMoveMap(
                    active = { currentOpen },
                    pinAt = { at ->
                        val tip = currentPoint?.let { currentProjection?.toScreen(it.position) }?.plus(currentOrigin)
                        tip?.takeIf { dropGrabArea(it).contains(at) }
                    },
                    onPinStart = {
                        dragTime = currentTime
                        dragging = true
                    },
                    onPinDrag = { at ->
                        val from = dragTime
                        val projection = currentProjection
                        val finger = projection?.fromScreen(at - currentOrigin)
                        if (from != null && finger != null) {
                            // 손가락 하나 너비 안이면 같은 번 지나간 길로 본다
                            val tolerance = projection.fromScreen(at - currentOrigin + Offset(reach, 0f))
                                ?.let { distanceMeters(finger, it) } ?: 0.0
                            currentRoute.pointAlong(finger, from, tolerance)?.let {
                                dragTime = it.timestampMillis
                                setTime(it.timestampMillis)
                            }
                        }
                    },
                    onTap = { at ->
                        currentProjection?.snapToRoute(currentRoute, at - currentOrigin)?.let { setTime(it.timestampMillis) }
                    },
                    onMapStart = { currentCamera?.beginGesture() },
                    // 판 기준 변환을 지도 칸 기준으로 바꾼다
                    onMapMove = { scale, shift -> currentCamera?.moveGesture(scale, shift + currentOrigin * (scale - 1f)) },
                    onEnd = { dragging = false },
                )
            },
        )
        if (point != null) DropPin(point, projection, mapOrigin, dragging)
        Row(
            controls.fillMaxWidth().onGloballyPositioned { controlsBottom = it.boundsInParent().bottom }.statusBarsPadding()
                .padding(start = spacing.s16, end = spacing.s16, top = RecordPlaceDimensions.placeTop),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(WalkLogIcons.Close, stringResource(R.string.action_close), close, style = CircleIconButtonStyle.FLOAT)
            if (searchAvailable) {
                Row(
                    Modifier.weight(1f).height(RecordPlaceDimensions.searchHeight)
                        .shadow(WalkLogTheme.elevation.float, WalkLogTheme.shapes.pill)
                        .clip(WalkLogTheme.shapes.pill).background(colors.surface)
                        .clickable(role = Role.Button, onClick = search)
                        .padding(horizontal = spacing.s16),
                    horizontalArrangement = Arrangement.spacedBy(RecordPlaceDimensions.searchIconGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(WalkLogIcons.Search, null, Modifier.size(RecordPlaceDimensions.searchIcon), tint = colors.ink)
                    Text(stringResource(R.string.walk_record_place_search), style = type.body, color = colors.inkTertiary, maxLines = 1)
                }
            }
        }
        Column(
            controls.align(Alignment.BottomCenter).fillMaxWidth().onGloballyPositioned { actionsTop = it.boundsInParent().top }
                .navigationBarsPadding()
                .padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s24),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.height(sizes.chip).shadow(WalkLogTheme.elevation.float, WalkLogTheme.shapes.pill)
                    .clip(WalkLogTheme.shapes.pill).background(colors.surface).padding(horizontal = sizes.chipPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.walk_record_place_hint), style = type.label, color = colors.ink, maxLines = 1)
            }
            PillButton(stringResource(R.string.walk_record_place_put), put, Modifier.fillMaxWidth(), enabled = point != null)
        }
        // 닫히며 흐려지는 동안 새로 닿는 손가락은 판 · 아래 지도 어디에도 가지 않게 여기서 받아 버린다
        if (!open) Box(Modifier.matchParentSize().pointerInput(Unit) { swallowTouches() })
    }
}

private suspend fun PointerInputScope.swallowTouches() {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/** 판 기준 핀 끝 [tip]에 그린 물방울 핀을 잡을 수 있는 곳: 핀 둘레로 [RecordPlaceDimensions.pinGrabSlop]만큼 넓게. */
private fun Density.dropGrabArea(tip: Offset): Rect {
    val halfWidth = RecordPlaceDimensions.dropWidth.toPx() / 2
    val slop = RecordPlaceDimensions.pinGrabSlop.toPx()
    return Rect(tip.x - halfWidth - slop, tip.y - RecordPlaceDimensions.dropHeight.toPx() - slop, tip.x + halfWidth + slop, tip.y + slop)
}

/**
 * 누른 손가락을 놓을 때까지 지도보다 먼저 받는다. [active]가 false 가 되면 그 뒤로는 받기만 하고 아무것도 하지 않는다.
 * - [pinAt]이 핀 끝을 돌려주는 곳(핀 위)에서 시작한 한 손가락은 터치 슬롭을 넘게 끌어야 핀을 끈다([onPinStart]).
 *   잡은 곳과 핀 끝 사이는 그대로 두고 [onPinDrag]에 핀 끝 자리를 준다. 끌지 않고 떼면 아무것도 하지 않는다.
 * - 그 밖에서 끌지 않고 뗀 한 손가락은 [onTap], 끈 한 손가락은 지도 옮기기다.
 * - 두 손가락이 닿으면 그때부터 손을 다 뗄 때까지 지도 옮기기 · 키우기만 한다.
 * [onMapStart]가 돌려주는 값은 쓸 수 있는 배율 범위다(null 이면 이번에는 지도를 옮기지 않는다).
 * [onMapMove]는 시작 때 판의 x 에 있던 것이 scale · x + shift 에 보여야 한다는 뜻이다.
 */
private suspend fun PointerInputScope.placeOrMoveMap(
    active: () -> Boolean,
    pinAt: (Offset) -> Offset?,
    onPinStart: () -> Unit,
    onPinDrag: (Offset) -> Unit,
    onTap: (Offset) -> Unit,
    onMapStart: () -> ClosedFloatingPointRange<Float>?,
    onMapMove: (scale: Float, shift: Offset) -> Unit,
    onEnd: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        var stopped = !active()
        val grab = if (stopped) null else pinAt(down.position)?.minus(down.position)
        var slid = false
        var pinDragging = false
        var moving = false
        var zoomRange: ClosedFloatingPointRange<Float>? = null
        var scale = 1f
        var shift = Offset.Zero
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // 제스처가 취소되면(ACTION_CANCEL) Compose 는 이미 소비된 '모두 뗌'을 보낸다. 누르기로 치지 않는다
                val cancelled = event.changes.any { it.isConsumed }
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) {
                    if (!stopped && !cancelled && grab == null && !moving) onTap(down.position)
                    break
                }
                if (!stopped && !active()) stopped = true
                if (stopped) continue
                val first = event.changes.firstOrNull { it.id == down.id }
                if (!slid && first != null && (first.position - down.position).getDistance() > viewConfiguration.touchSlop) slid = true
                val pressed = event.changes.count { it.pressed }
                if (!moving && (pressed >= 2 || (grab == null && slid))) {
                    moving = true
                    zoomRange = onMapStart()
                    // 슬롭을 넘기 전에 끈 만큼도 지도에 준다. 그러지 않으면 지도가 손가락보다 슬롭만큼 뒤처진다
                    if (pressed < 2 && first != null) shift = first.previousPosition - down.position
                }
                if (moving) {
                    val range = zoomRange ?: continue
                    val centroid = event.calculateCentroid()
                    if (centroid == Offset.Unspecified) continue
                    val next = (scale * event.calculateZoom()).coerceIn(range)
                    val zoom = next / scale
                    // 이번 이동만큼 옮긴 뒤 손가락 가운데를 축으로 키운다
                    shift = (shift + event.calculatePan() - centroid) * zoom + centroid
                    scale = next
                    onMapMove(scale, shift)
                } else if (grab != null && slid) {
                    if (first == null || !first.pressed) break
                    if (!pinDragging) {
                        pinDragging = true
                        onPinStart()
                        onPinDrag(first.position + grab)
                    } else if (first.position != first.previousPosition) {
                        onPinDrag(first.position + grab)
                    }
                }
            }
        } finally {
            onEnd()
        }
    }
}

/** 검은 물방울 핀(아래 끝이 그 자리)과 그 시각 꼬리표. 누르면 짧게 미끄러져 가고, 끄는 동안은 손을 바로 따라간다 (.rc-drop). */
@Composable
private fun DropPin(point: RoutePoint, projection: WalkMapProjection?, mapOrigin: Offset, dragging: Boolean) {
    val target = projection?.toScreen(point.position)?.plus(mapOrigin) ?: return
    val motion = WalkLogTheme.motion
    val colors = WalkLogTheme.colors
    val density = LocalDensity.current
    val position = remember { Animatable(target, Offset.VectorConverter) }
    val followFinger by rememberUpdatedState(dragging)
    val currentPoint by rememberUpdatedState(point)
    // 지도만 움직여 자리가 바뀐 것은 지도에 붙어 따라가고, 코스 위 다른 점으로 옮긴 것만 미끄러진다
    var slidTo by remember { mutableStateOf(point) }
    LaunchedEffect(target) {
        val glide = !followFinger && currentPoint != slidTo
        slidTo = currentPoint
        if (glide) position.animateTo(target, tween(motion.durationFast, easing = motion.easeOut)) else position.snapTo(target)
    }
    // 미끄러지는 중이 아니면 이번 프레임의 자리를 바로 쓴다. 효과에서 옮기면 한 프레임 늦어 지도를 옮길 때 핀이 처진다
    val currentTarget by rememberUpdatedState(target)
    val at = { if (position.isRunning) position.value else currentTarget }
    val shape = remember { GenericShape { size, _ -> addPath(dropPath(size)) } }
    val width = with(density) { RecordPlaceDimensions.dropWidth.toPx() }
    val height = with(density) { RecordPlaceDimensions.dropHeight.toPx() }
    Box(
        Modifier
            .offset { at().let { IntOffset((it.x - width / 2).roundToInt(), (it.y - height).roundToInt()) } }
            .size(RecordPlaceDimensions.dropWidth, RecordPlaceDimensions.dropHeight)
            .shadow(WalkLogTheme.elevation.marker, shape)
            .drawBehind {
                val path = dropPath(size)
                drawPath(path, colors.ink)
                drawPath(path, colors.surface, style = Stroke(RecordPlaceDimensions.dropStroke.toPx()))
                drawCircle(colors.surface, RecordPlaceDimensions.dropHole.toPx(), Offset(size.width / 2, size.height * DROP_HOLE_Y))
            },
    )
    PinTimeTip(formatClock(point.timestampMillis), at, RecordPlaceDimensions.dropTipX, -RecordPlaceDimensions.dropTipY)
}

// 프로토타입 DROP SVG(28 × 36 칸): 아래 끝 (14, 34.5)에서 양옆으로 부풀어 위가 반지름 11.5 반원인 물방울. 구멍 중심은 위에서 13.5
private const val DROP_HOLE_Y = 13.5f / 36f

private fun dropPath(size: Size): Path = Path().apply {
    moveTo(14f, 34.5f)
    cubicTo(14f, 34.5f, 2.5f, 22.4f, 2.5f, 13.6f)
    arcTo(Rect(Offset(14f, 13.6f), 11.5f), 180f, 180f, false)
    cubicTo(25.5f, 22.4f, 14f, 34.5f, 14f, 34.5f)
    close()
    transform(Matrix().apply {
        scale(size.width / RecordPlaceDimensions.dropWidth.value, size.height / RecordPlaceDimensions.dropHeight.value)
    })
}

/**
 * 핀 옆 HH:mm 꼬리표 (.rc-tip). 왼쪽 위가 [anchor]에서 ([dx], [dy]) 떨어진 곳이다.
 * 핀이 지도 오른쪽 끝에 붙으면 꼬리표가 화면 밖으로 나가서, 그때는 핀 왼쪽으로 같은 거리만큼 옮긴다.
 */
@Composable
internal fun PinTimeTip(text: String, anchor: () -> Offset, dx: Dp, dy: Dp) {
    val colors = WalkLogTheme.colors
    val margin = WalkLogTheme.spacing.s8
    Box(
        Modifier
            .layout { measurable, constraints ->
                val tip = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(tip.width, tip.height) {
                    val at = anchor()
                    val right = at.x + dx.toPx()
                    val x = if (right + tip.width > constraints.maxWidth - margin.toPx()) at.x - dx.toPx() - tip.width else right
                    tip.place(x.roundToInt(), (at.y + dy.toPx()).roundToInt())
                }
            }
            .height(RecordPlaceDimensions.tipHeight)
            .shadow(WalkLogTheme.elevation.float, RecordPlaceDimensions.tipShape)
            .clip(RecordPlaceDimensions.tipShape).background(colors.surface)
            .padding(horizontal = RecordPlaceDimensions.tipPaddingH),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = RecordPlaceDimensions.tipText, color = colors.ink, maxLines = 1)
    }
}

/**
 * ② 지도에서 고른 핀 끌기 (프로토타입 record.js 핀 끌기). 고른 핀 위를 누르면 지도보다 먼저 받아서 코스 선을 따라 미끄러뜨리고,
 * 다른 곳을 누르면 그대로 지도(핀 누르기 · 지도 움직이기)로 넘긴다.
 */
internal suspend fun PointerInputScope.dragSelectedPin(
    grab: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onEnd: (moved: Boolean) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!grab(down.position)) return@awaitEachGesture
        down.consume()
        var moved = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (change.position != change.previousPosition) {
                    moved = true
                    onDrag(change.position)
                }
            }
        } finally {
            onEnd(moved)
        }
    }
}

/** 화면 좌표를 코스 위 가장 가까운 점으로. 지도가 아직 준비되지 않았으면 null. */
internal fun WalkMapProjection.snapToRoute(route: WalkRoute, at: Offset): RoutePoint? =
    fromScreen(at)?.let(route::nearestPoint)
