package com.example.walklog.feature.record

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapCamera
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.map.WalkMapProjection
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.PhotoPlacement
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.ui.components.AddPhotoTile
import com.example.walklog.ui.components.PhotoTile
import com.example.walklog.ui.components.WalkRouteMap
import com.example.walklog.ui.components.rememberWalkPhotoBitmap
import com.example.walklog.ui.theme.RecordPlaceDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.ui.theme.rememberReduceMotion
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/*
 * 로그 남기기 ②와 기록 중 지도가 함께 쓰는 코스 지도 · 사진 줄. 두 화면은 아래 시트(머리 · 버튼)만 다르다.
 * 핀은 둘 다 [RecordPhotoDraft]에서 같은 규칙(recordWalkPhoto · placePhotos)으로 꽂는다.
 */

/** 코스 지도와 그 위에 겹쳐 여는 위치 정하기 판이 함께 보는 상태. [rememberRecordCourseState]로 만든다. */
@Stable
internal class RecordCourseState(placing: Boolean) {
    var placing by mutableStateOf(placing)
        internal set

    /** 1 이면 위치 정하기 판이 다 열린 것. 판과 같은 빠르기로 아래 시트가 흐려지며 넓힌 지도가 드러난다 (.rc-panel 페이드). */
    val shown = Animatable(if (placing) 1f else 0f)

    var projection by mutableStateOf<WalkMapProjection?>(null)
    var camera by mutableStateOf<WalkMapCamera?>(null)

    // 판을 처음 열 때 지도를 칸 가운데 · 축척을 둔 채 화면 네 끝에 닿도록 넓히고 그대로 둔다.
    // 지도 크기를 바꾸는 순간 SDK 가 축척을 몇 프레임 늦게 맞출 수 있어서, 판을 닫을 때마다 줄이지 않는다
    var keepBleed by mutableStateOf(placing)

    /** 판이 열려 있거나 닫히는 중. 그동안 지도를 칸에 자르지 않고, 길이 늘어도 카메라를 옮기지 않는다(판의 핀 · 두 손가락 이동이 어긋나지 않게). */
    val extended: Boolean by derivedStateOf { this.placing || shown.value > 0f }

    /** 지도 칸 [box]를 화면([screen], 같은 기준 좌표) 네 끝까지 넓힐 만큼. */
    fun bleed(box: Rect?, screen: Size?): IntSize = if (!keepBleed || box == null || screen == null) IntSize.Zero else IntSize(
        maxOf(box.left, screen.width - box.right, 0f).roundToInt(),
        maxOf(box.top, screen.height - box.bottom, 0f).roundToInt(),
    )
}

@Composable
internal fun rememberRecordCourseState(placing: Boolean): RecordCourseState {
    val state = remember { RecordCourseState(placing) }
    state.placing = placing
    val motion = WalkLogTheme.motion
    val reduceMotion = rememberReduceMotion()
    // 위치 정하기 판에서 두 손가락으로 옮긴 지도는 판을 닫으면 원래 카메라로 돌린다
    LaunchedEffect(placing) { if (!placing) state.camera?.restore(if (reduceMotion) 0 else motion.overlayExit) }
    LaunchedEffect(placing) {
        if (placing) state.keepBleed = true
        state.shown.animateTo(if (placing) 1f else 0f,
            tween(if (placing) motion.duration else motion.overlayExit, easing = motion.easeOut))
    }
    return state
}

/**
 * 코스와 사진 핀을 그린 지도. 핀을 누르면 그 핀의 사진들을 [onPinClick]으로 알리고, 고른 핀([selectedPin])은 코스 선을 따라 끌어
 * [onMove]로 놓은 시각을 알린다. 위치 정하기 판이 열린 동안에는 핀을 흐리게 둔다. [content]는 지도 위에 겹쳐 그린다.
 */
@Composable
internal fun RecordCourseMap(
    state: RecordCourseState,
    route: WalkRoute,
    placement: PhotoPlacement,
    photos: List<RecordPhotoDraft>,
    selectedPin: Int,
    onPinClick: (ids: List<String>) -> Unit,
    onMapClick: () -> Unit,
    onMove: (ids: List<String>, placedAt: Long) -> Unit,
    modifier: Modifier = Modifier,
    mapModifier: Modifier = Modifier.fillMaxSize(),
    dimOthers: Boolean = false,
    dragEnabled: Boolean = true,
    position: GeoPoint? = null,
    accent: Color? = null,
    pinSize: Dp = WalkMapDimensions.photoPinSize,
    previewMapOffset: Int = WalkMapDimensions.mapArtworkTop,
    topInset: Dp = Dp.Hairline,
    bottomInset: Dp = Dp.Hairline,
    fitKey: Any? = null,
    bleed: IntSize = IntSize.Zero,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    var drag by remember { mutableStateOf<PinDrag?>(null) }
    val basePins = rememberRecordPins(placement, photos, selectedPin, dimOthers)
    val pins = when {
        state.placing -> basePins.map { it.copy(selected = false, alpha = RecordPlaceDimensions.placePinAlpha) }
        else -> drag?.let { moving -> basePins.map { if (it.id == moving.pin) it.copy(position = moving.point.position) else it } } ?: basePins
    }
    val segments = remember(route) { route.segments.map { it.map(RoutePoint::position) } }
    val grabRadius = with(density) { (WalkMapDimensions.selectedPinRadius + RecordPlaceDimensions.pinGrabSlop).toPx() }
    val currentRoute by rememberUpdatedState(route)
    val currentPin by rememberUpdatedState(placement.pins.getOrNull(selectedPin)?.let { selectedPin to it })
    val photoTimes by rememberUpdatedState(photos.associate { it.id to it.timeMillis })
    val move by rememberUpdatedState(onMove)
    Box(modifier.then(if (!dragEnabled) Modifier else Modifier.pointerInput(Unit) {
        dragSelectedPin(
            grab = { at ->
                val (index, pin) = currentPin ?: return@dragSelectedPin false
                val screen = state.projection?.toScreen(pin.position) ?: return@dragSelectedPin false
                val ids = pin.photos.map { it.id }
                // 찍은 위치만 있고 시각이 없는 사진도 끌 수 있게, 핀이 붙은 코스 위 점의 시각에서 시작한다
                val time = photoTimes[ids.first()] ?: currentRoute.nearestPoint(pin.position)?.timestampMillis
                    ?: return@dragSelectedPin false
                if ((at - screen).getDistance() > grabRadius) return@dragSelectedPin false
                drag = PinDrag(index, ids, pin.position, RoutePoint(pin.position, time))
                true
            },
            onDrag = { at ->
                val moving = drag
                val point = state.projection?.snapToRoute(currentRoute, at)
                if (moving != null && point != null) drag = moving.copy(point = point)
            },
            onEnd = { moved ->
                val moving = drag
                drag = null
                if (moved && moving != null) move(moving.ids, moving.point.timestampMillis)
            },
        )
    })) {
        WalkRouteMap(
            segments, Modifier.align(Alignment.Center).then(mapModifier),
            pins = pins, position = position, accent = accent, rounded = false, showEmpty = false,
            previewMapOffset = previewMapOffset, topInset = topInset, bottomInset = bottomInset, pinSize = pinSize,
            fitKey = fitKey, bleed = bleed, holdCamera = state.extended,
            onPinClick = { pin -> placement.pins.getOrNull(pin)?.photos?.map { it.id }?.let(onPinClick) },
            onMapClick = { onMapClick() },
            onProjection = { state.projection = it },
            onCamera = { state.camera = it },
        )
        drag?.let { moving -> PinDragMarks(moving, state.projection) }
        content()
    }
}

/**
 * 사진 줄: 맨 앞 '추가', 사진마다 보이는 시각 · 빼기 버튼 · 고른 표시. [logged]를 주면 그 밖의 사진(로그에 올라가지 않는 것)은 흐리게 둔다.
 * [onRemove]가 null 이면 빼기 버튼이 없다.
 */
@Composable
internal fun RecordPhotoStrip(
    photos: List<RecordPhotoDraft>,
    selected: Set<String>,
    onSelect: (String) -> Unit,
    onRemove: ((RecordPhotoDraft) -> Unit)?,
    onAdd: () -> Unit,
    canAdd: Boolean,
    adding: Boolean,
    contentPadding: PaddingValues,
    logged: Set<String>? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val spacing = WalkLogTheme.spacing
    LazyRow(
        state = listState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
    ) {
        item {
            AddPhotoTile(
                stringResource(R.string.walk_record_add), onAdd,
                enabled = canAdd && !adding && photos.size < MAX_WALK_PHOTOS,
                loading = adding,
            )
        }
        items(photos, key = { it.id }) { photo ->
            // 로그에 올라가지 않는 사진(코스 위에 놓았지만 고른 시간 밖)은 흐리게 (record.js .rc-card.is-out)
            val outside = logged != null && photo.id !in logged
            PhotoTile(
                photo.uri, photo.title.ifBlank { stringResource(R.string.walk_photo) }, stringResource(R.string.walk_record_remove_photo),
                onRemove = onRemove?.let { remove -> { remove(photo) } },
                modifier = Modifier.animateItem().then(if (outside) Modifier.alpha(RecordPlaceDimensions.outPhotoAlpha) else Modifier),
                time = photo.timeMillis?.let(::formatClock),
                selected = photo.id in selected,
                onClick = { onSelect(photo.id) },
            )
        }
    }
}

/** 사진 줄에서 보여 줄 칸. 핀을 눌러 고르면 가운데로, 새로 넣으면 왼쪽 끝으로 (프로토타입 select · openPick). 같은 칸이어도 다시 움직이도록 data class 가 아니다. */
internal class CardReveal(val id: String, val center: Boolean)

/** [reveal]이 바뀌면 사진 줄([strip], 맨 앞은 '추가')에서 그 사진 칸을 보여 준다. */
@Composable
internal fun RevealPhotoCard(strip: LazyListState, photos: List<RecordPhotoDraft>, reveal: CardReveal?) {
    val latestPhotos by rememberUpdatedState(photos)
    LaunchedEffect(reveal) {
        val target = reveal ?: return@LaunchedEffect
        // 방금 넣은 사진은 다음 상태가 와야 줄에 생긴다
        val index = snapshotFlow { latestPhotos.indexOfFirst { it.id == target.id } }.first { it >= 0 } + 1
        if (target.center) strip.centerItem(index) else strip.animateScrollToItem(index)
    }
}

/** 칸 가운데가 줄 가운데에 오도록 민다. 화면 밖이면 먼저 그 칸까지 간다. */
private suspend fun LazyListState.centerItem(index: Int) {
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) animateScrollToItem(index)
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val center = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    animateScrollBy((item.offset + item.size / 2 - center).toFloat())
}

/** 끄는 중인 핀: [pin]은 지도 핀 번호, [from]은 끌기 시작한 자리, [point]는 지금 붙은 코스 위 점. */
private data class PinDrag(val pin: Int, val ids: List<String>, val from: GeoPoint, val point: RoutePoint)

/** 끄는 동안 시작한 자리의 작은 점과 핀 오른쪽 HH:mm 꼬리표 (.rc-ghost · .rc-tip). */
@Composable
private fun PinDragMarks(drag: PinDrag, projection: WalkMapProjection?) {
    val from = projection?.toScreen(drag.from) ?: return
    val at = projection.toScreen(drag.point.position) ?: return
    val colors = WalkLogTheme.colors
    Box(
        Modifier.offset {
            val half = (RecordPlaceDimensions.ghostDot / 2).toPx()
            IntOffset((from.x - half).roundToInt(), (from.y - half).roundToInt())
        }.size(RecordPlaceDimensions.ghostDot)
            .border(RecordPlaceDimensions.ghostRing, colors.inkTertiary, WalkLogTheme.shapes.pill)
            .padding(RecordPlaceDimensions.ghostRing).clip(WalkLogTheme.shapes.pill).background(colors.surface),
    )
    PinTimeTip(formatClock(drag.point.timestampMillis), { at }, RecordPlaceDimensions.tipOffsetX, -RecordPlaceDimensions.tipHeight / 2)
}

@Composable
internal fun rememberRecordPins(
    placement: PhotoPlacement, photos: List<RecordPhotoDraft>, selected: Int, dimOthers: Boolean = false,
): List<WalkMapPin> =
    placement.pins.mapIndexed { index, pin ->
        val photo = photos.find { it.id == pin.photos.firstOrNull()?.id }
        key(index, photo?.uri) {
            WalkMapPin(index, pin.position, pin.photoCount, rememberWalkPhotoBitmap(photo?.uri), index == selected,
                alpha = if (dimOthers && index != selected) RecordPlaceDimensions.dimPinAlpha else 1f)
        }
    }
