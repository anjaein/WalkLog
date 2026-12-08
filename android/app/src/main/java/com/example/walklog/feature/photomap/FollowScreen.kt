package com.example.walklog.feature.photomap

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.feature.record.courseDistance
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.components.WalkMapLook
import com.example.walklog.ui.components.WalkRouteMap
import com.example.walklog.ui.components.rememberLocationPermissionRequest
import com.example.walklog.ui.components.rememberPhotoBitmap
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkMapDimensions
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun FollowScreen(
    viewModel: FollowViewModel,
    onExit: () -> Unit,
    onArrived: () -> Unit,
    onLeave: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    val density = LocalDensity.current
    val course = state.course

    val requestLocation = rememberLocationPermissionRequest(onGranted = viewModel::start, onDenied = {})
    // 위치 받기는 화면이 아니라 앱 틀(WalkLogApp)이 앱이 뒤로 갈 때 멈춘다. 다른 탭으로 옮겨도 따라 걷기는 이어진다
    LifecycleStartEffect(viewModel) {
        requestLocation()
        onStopOrDispose {}
    }
    val latestLeave by rememberUpdatedState(onLeave)
    LaunchedEffect(state.ended) {
        if (state.ended) latestLeave()
    }

    val endScale = remember { Animatable(1f) }
    val latestArrived by rememberUpdatedState(onArrived)
    LaunchedEffect(state.arrived) {
        if (!state.arrived || state.ended) return@LaunchedEffect
        launch {
            endScale.animateTo(1f, keyframes {
                durationMillis = motion.arrivePulse
                1f at 0 using motion.easeOut
                WalkMapDimensions.followArrivePulse at motion.arrivePulsePeak using motion.easeOut
            })
        }
        delay(motion.arriveLeaveMillis)
        viewModel.stop()
        latestArrived()
    }

    // 시트는 늘 다 그려 두고, 접힐 때는 사진 칸 높이만큼 아래로 내린다(프로토타입 .mp-sheet.is-low)
    var expanded by rememberSaveable { mutableStateOf(false) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    var moreHeight by remember { mutableIntStateOf(-1) }
    val drop = remember { Animatable(0f) }
    // 처음에는 접힌 자리에 바로 놓고, 그 뒤 여닫을 때만 움직인다. 자리를 잡기 전에는 시트를 숨긴다
    var placed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(expanded, moreHeight, state.loading) {
        if (moreHeight < 0 || state.loading) return@LaunchedEffect
        val target = if (expanded) 0f else moreHeight.toFloat()
        if (placed) {
            drop.animateTo(target, tween(motion.sheetSettle, easing = motion.sheetSettleEasing))
            dragging = false
        } else {
            drop.snapTo(target)
            placed = true
        }
    }
    val scope = rememberCoroutineScope()
    val flingPx = with(density) { WalkLogTheme.sizes.logSheetFlingVelocity.toPx() }
    val movePx = with(density) { WalkLogTheme.sizes.logRevealScroll.toPx() }
    var dragStart by remember { mutableFloatStateOf(0f) }
    // 끄는 위치는 snapTo 가 늦게 반영돼도 놓는 순간 판정에 빠지지 않게 따로 들고 있는다
    var dragPos by remember { mutableFloatStateOf(0f) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val mapTop = statusTop + spacing.s12
    val mapBottom = with(density) { (sheetHeight - moreHeight.coerceAtLeast(0)).coerceAtLeast(0).toDp() }

    Box(Modifier.fillMaxSize().background(colors.mapLand)) {
        val pinSize = with(density) { WalkMapDimensions.followPhotoPin.roundToPx() }
        val pins = course?.pins?.mapIndexed { index, pin ->
            key(index) {
                WalkMapPin(index, pin.position, pin.photoCount, rememberPhotoBitmap(state.pinPhotoUrls.getOrNull(index), pinSize))
            }
        }.orEmpty()
        WalkRouteMap(
            course?.routeSegments.orEmpty(),
            Modifier.fillMaxSize(),
            pins = pins, position = state.position, rounded = false, showEmpty = false,
            accent = if (state.mine) colors.myLog else colors.othersLog,
            coveredMeters = state.coveredMeters,
            previewMapOffset = WalkMapDimensions.followArtworkTop,
            topInset = mapTop, bottomInset = mapBottom,
            look = WalkMapLook.FOLLOW, endScale = { endScale.value },
        )
        val sheetLabel = stringResource(R.string.walk_follow_sheet_label)
        MapBottomSheet(
            Modifier.align(Alignment.BottomCenter)
                .offset { IntOffset(0, drop.value.roundToInt()) }
                .graphicsLayer { alpha = if (placed) 1f else 0f }
                .onSizeChanged { sheetHeight = it.height }
                .semantics { paneTitle = sheetLabel },
            onHandle = { expanded = !expanded },
            onHandleDragStart = {
                dragStart = drop.value
                dragPos = drop.value
                dragging = true
            },
            onHandleDrag = if (!placed) null else { delta ->
                dragPos = (dragPos + delta).coerceIn(0f, moreHeight.coerceAtLeast(0).toFloat())
                scope.launch { drop.snapTo(dragPos) }
            },
            onHandleDragEnd = { velocity ->
                val up = sheetOpensAfterDrag(dragStart, dragPos, moreHeight, velocity, flingPx, movePx)
                if (up != expanded) {
                    expanded = up
                } else {
                    scope.launch {
                        drop.animateTo(if (expanded) 0f else moreHeight.toFloat(), tween(motion.sheetSettle, easing = motion.sheetSettleEasing))
                    dragging = false
                    }
                }
            },
            handleLabel = R.string.walk_follow_toggle_sheet,
        ) {
            Column(Modifier.fillMaxWidth()) {
                FollowHead(state) {
                    viewModel.stop()
                    onExit()
                }
                FollowNextRow(state) { expanded = true }
                // 접혀 있을 때는 숨은 사진 칸을 화면 읽기에서도 뺀다
                Column(
                    Modifier.onSizeChanged { moreHeight = it.height }.graphicsLayer { alpha = if (expanded || dragging || drop.isRunning) sheetMoreAlpha(drop.value, moreHeight, expanded) else 0f }
                        .then(if (expanded) Modifier else Modifier.clearAndSetSemantics {}),
                ) {
                    Box(Modifier.padding(horizontal = spacing.gutter).fillMaxWidth()
                        .height(WalkLogTheme.sizes.hairline).background(colors.hairline))
                    FollowPhotoSlider(state, expanded)
                }
                Spacer(Modifier.height(spacing.s16))
            }
        }
    }
}

@Composable
private fun FollowHead(state: FollowUiState, onExit: () -> Unit) {
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val spacing = WalkLogTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Column(Modifier.weight(1f)) {
            val title = state.course?.title ?: state.message?.let { stringResource(it) }.orEmpty()
            Text(title, style = type.caption, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (state.course != null) {
                Row(Modifier.padding(top = spacing.s4)) {
                    Text(
                        stringResource(R.string.walk_follow_km, state.remainingMeters / 1000),
                        Modifier.alignByBaseline(), style = type.numberRemaining, color = colors.ink, maxLines = 1,
                    )
                    val minutes = state.remainingMinutes
                    Text(
                        highlightNumber(stringResource(R.string.walk_follow_remaining, minutes), minutes, numberSpan()),
                        Modifier.alignByBaseline().padding(start = spacing.s8 + spacing.s2),
                        style = type.subhead, color = colors.ink, maxLines = 1,
                    )
                }
            }
        }
        PillButton(stringResource(R.string.link_stop_walking), onExit, size = PillSize.MEDIUM, style = PillStyle.MUTED)
    }
}

@Composable
private fun FollowNextRow(state: FollowUiState, onExpand: () -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val next = state.nextPhoto
    // 사진을 다 지나면 마지막으로 보던 사진을 그대로 둔다(프로토타입과 같음)
    val photo = state.photos.getOrNull(next) ?: state.photos.lastOrNull()
    val offCourse = state.metersToCourse?.let(::courseDistance)
    // 숫자 규칙 · 문구는 로그 남기기 ② 주소 찾기의 "코스까지"와 같다
    val (text, number) = when {
        offCourse != null -> stringResource(
            if (offCourse.kilometers) R.string.walk_record_address_km else R.string.walk_record_address_meters,
            offCourse.number,
        ) to offCourse.number
        next >= 0 -> {
            val meters = state.metersAhead(state.photos[next])
            stringResource(R.string.walk_follow_next_photo, meters) to meters.toString()
        }
        else -> stringResource(R.string.walk_follow_to_finish, state.metersToFinish) to state.metersToFinish.toString()
    }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = state.course != null, onClick = onExpand)
            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s12, bottom = spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalkMapDimensions.followNextGap),
    ) {
        if (state.course == null) return@Row
        photo?.let {
            WalkLogPhoto(it.url, null, Modifier.size(WalkMapDimensions.followNextPhoto).clip(WalkLogTheme.shapes.pill))
        }
        Text(highlightNumber(text, number, numberSpan()), style = WalkLogTheme.typography.caption, color = colors.inkSecondary)
    }
}

@Composable
private fun FollowPhotoSlider(state: FollowUiState, expanded: Boolean) {
    val motion = WalkLogTheme.motion
    val spacing = WalkLogTheme.spacing
    val listState = rememberLazyListState()
    var touchedAt by remember { mutableLongStateOf(Long.MIN_VALUE / 2) }
    val target = state.nextPhoto.takeIf { it >= 0 } ?: state.photos.lastIndex
    fun untouched() = SystemClock.uptimeMillis() - touchedAt >= motion.followSliderHoldMillis
    LaunchedEffect(expanded) {
        if (expanded && target >= 0 && untouched()) listState.scrollToItem(target)
    }
    LaunchedEffect(target) {
        if (expanded && target >= 0 && untouched()) listState.animateScrollToItem(target)
    }
    val photosLabel = stringResource(R.string.walk_follow_photos_label)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = maxWidth - WalkMapDimensions.followSliderPadding * 2
        LazyRow(
            Modifier.fillMaxWidth()
                .semantics { contentDescription = photosLabel }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        touchedAt = SystemClock.uptimeMillis()
                    }
                },
            state = listState,
            contentPadding = PaddingValues(
                start = WalkMapDimensions.followSliderPadding, end = WalkMapDimensions.followSliderPadding, top = spacing.s16,
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Center),
            userScrollEnabled = expanded,
        ) {
            itemsIndexed(state.photos) { index, photo ->
                FollowPhotoCard(state, photo, index, Modifier.width(cardWidth))
            }
        }
    }
}

@Composable
private fun FollowPhotoCard(state: FollowUiState, photo: FollowPhoto, index: Int, modifier: Modifier) {
    val colors = WalkLogTheme.colors
    val motion = WalkLogTheme.motion
    val passed = state.isPassed(photo)
    val alpha by animateFloatAsState(
        if (passed) WalkMapDimensions.followPassedAlpha else 1f, tween(motion.duration, easing = motion.easeOut), label = "followCard",
    )
    val count = state.photos.size
    val label = if (passed) {
        stringResource(R.string.walk_follow_photo_index, index + 1, count)
    } else {
        stringResource(R.string.walk_follow_photo_ahead, index + 1, count, state.metersAhead(photo))
    }
    Box(modifier.aspectRatio(WalkMapDimensions.followCardAspect).graphicsLayer { this.alpha = alpha }.clip(WalkLogTheme.shapes.modal)) {
        WalkLogPhoto(photo.url, null, Modifier.fillMaxSize())
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.ink.copy(alpha = WalkMapDimensions.followCaptionScrimAlpha))))
                .padding(
                    start = WalkMapDimensions.followCaptionHorizontal, end = WalkMapDimensions.followCaptionHorizontal,
                    top = WalkMapDimensions.followCaptionTop, bottom = WalkMapDimensions.followCaptionBottom,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(photo.timeText.orEmpty(), style = WalkLogTheme.typography.dotStampLarge, color = colors.onDark)
            Text(label, style = WalkLogTheme.typography.labelBold, color = colors.onDark)
        }
    }
}

// 글자 크기는 둘러싼 문장(캡션 · 서브헤드)을 따른다
@Composable
private fun numberSpan(): SpanStyle = WalkLogTheme.typography.numberMeta.toSpanStyle()
    .copy(fontSize = TextUnit.Unspecified, color = WalkLogTheme.colors.ink, fontFeatureSettings = "tnum")

private fun highlightNumber(text: String, number: Int, style: SpanStyle): AnnotatedString = highlightNumber(text, number.toString(), style)

private fun highlightNumber(text: String, number: String, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    append(text)
    val start = text.indexOf(number)
    if (start >= 0) addStyle(style, start, start + number.length)
}
