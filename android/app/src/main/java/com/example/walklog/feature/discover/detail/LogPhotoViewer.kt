package com.example.walklog.feature.discover.detail

import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import com.example.walklog.R
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.flow.first

/** 사진 보기 한 장. takenAtText 는 찍은 시각 (예: "17:41"), 모르면 null. */
data class LogPhotoPage(val url: String, val takenAtText: String?)

/**
 * 로그 사진 보기 (피그마 531:2339). 로그 상세 위에 전체 화면으로 덮는다. 인스타그램 스토리처럼 밀리지 않고 바로 바뀌며,
 * 위 막대가 motion.storyPhotoMillis 동안 차면 다음 사진, 마지막 사진이 끝나면 닫힌다.
 * 부르는 쪽은 보일 때만 그리면 된다. 열 때 페이드 인, 닫기 · 뒤로 가기는 페이드 아웃이 끝난 뒤 onClose 를 부른다.
 * 위 오른쪽 격자 버튼으로 "사진 모두 보기"(531:2474)를 열고, 거기서 사진을 누르면 그 사진으로 돌아온다.
 * onGridShownChange 는 사진 모두 보기(밝은 바탕)가 보이는지 알린다(상태 표시줄 아이콘 색).
 */
@Composable
internal fun LogPhotoViewer(
    title: String,
    dateStamp: String,
    photos: List<LogPhotoPage>,
    startIndex: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onGridShownChange: (Boolean) -> Unit = {},
) {
    val motion = WalkLogTheme.motion
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    var currentIndex by rememberSaveable { mutableIntStateOf(clampPhotoIndex(startIndex, photos.size)) }
    var showGrid by rememberSaveable { mutableStateOf(false) }
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnGridShownChange by rememberUpdatedState(onGridShownChange)
    val close = { visibleState.targetState = false }

    // 페이드 아웃 중에도 뒤로 가기를 잡아 둔다. 놓으면 두 번째 뒤로 가기가 상세 화면까지 닫는다
    BackHandler(enabled = visibleState.currentState || visibleState.targetState) {
        when {
            !visibleState.targetState -> Unit
            showGrid -> showGrid = false
            else -> close()
        }
    }

    LaunchedEffect(visibleState) {
        snapshotFlow { visibleState.isIdle && !visibleState.currentState }.first { it }
        currentOnClose()
    }

    LaunchedEffect(showGrid) { currentOnGridShownChange(showGrid) }

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(tween(motion.overlayEnter, easing = motion.easeOut)),
        exit = fadeOut(tween(motion.overlayExit, easing = motion.easeOut)),
    ) {
        Crossfade(
            targetState = showGrid,
            modifier = Modifier
                .fillMaxSize()
                .blockTouchesBelow(),
            animationSpec = tween(motion.duration, easing = motion.easeOut),
            label = "logPhotoViewerGrid",
        ) { grid ->
            if (grid) {
                PhotoGrid(
                    photos = photos,
                    title = title,
                    onBack = { showGrid = false },
                    onPhotoClick = { index ->
                        currentIndex = index
                        showGrid = false
                    },
                )
            } else {
                PhotoStory(
                    title = title,
                    dateStamp = dateStamp,
                    photos = photos,
                    index = currentIndex,
                    // 모두 보기로 넘어가며 겹쳐 보이는 동안에도 막대가 흐르지 않게 한다
                    paused = showGrid || !visibleState.targetState,
                    onIndexChange = { currentIndex = it },
                    onOpenGrid = { showGrid = true },
                    onClose = close,
                )
            }
        }
    }
}

// 빈 곳(사진 보기의 가운데, 모두 보기의 빈 바탕, 상세 아래 버튼 줄의 여백)을 눌러도 뒤 화면이 눌리지 않게 막는다.
// 겹친 형제 중 맨 위에서 맞은 것만 누르기를 받으므로, 받기만 하고 소비하지 않아도 뒤로 넘어가지 않는다
internal fun Modifier.blockTouchesBelow(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}

/**
 * 스토리 한 화면. 사진은 밀지 않고 바로 바꾼다. 앞뒤 사진을 보이지 않게 미리 그려 둬서 바꿀 때 빈 화면이 번쩍이지 않는다.
 * 오른쪽을 누르면 다음(마지막이면 닫기), 왼쪽은 이전(첫 사진이면 처음부터), 누르고 있으면 멈춤, 아래로 밀면 닫기, 옆으로 밀면 넘기기.
 * 앱이 뒤로 가거나 paused 거나 TalkBack 이 켜져 있으면 막대가 흐르지 않는다.
 */
@Composable
private fun PhotoStory(
    title: String,
    dateStamp: String,
    photos: List<LogPhotoPage>,
    index: Int,
    paused: Boolean,
    onIndexChange: (Int) -> Unit,
    onOpenGrid: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val typography = WalkLogTheme.typography
    val motion = WalkLogTheme.motion

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val excludeTop = sizes.viewerTapExcludeTop + statusTop
    val excludeBottom = sizes.viewerTapExcludeBottom + navBottom

    var restartCount by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val touchExploring = rememberTouchExplorationEnabled()
    val running = !paused && !holding && !touchExploring && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val currentIndex by rememberUpdatedState(index)
    val currentOnIndexChange by rememberUpdatedState(onIndexChange)
    val currentOnClose by rememberUpdatedState(onClose)
    val go: (StoryTarget?) -> Unit = { target ->
        when (target) {
            null -> Unit
            StoryTarget.Close -> currentOnClose()
            is StoryTarget.Show -> if (target.index == currentIndex) restartCount++ else currentOnIndexChange(target.index)
        }
    }
    // 손동작 · 타이머는 한 번 시작한 뒤 계속 도므로, 그 안에서는 늘 최신 값을 읽는다
    val currentGo by rememberUpdatedState(go)
    val currentTotal by rememberUpdatedState(photos.size)

    // 사진이 바뀌거나 처음부터 다시 볼 때마다 새 막대(0부터)를 쓴다. 멈췄다 다시 가면 남은 만큼만 채운다
    val progress = remember(index, restartCount) { Animatable(0f) }
    LaunchedEffect(progress, running) {
        if (!running) return@LaunchedEffect
        val remaining = storyRemainingMillis(progress.value, motion.storyPhotoMillis)
        progress.animateTo(1f, tween(remaining, easing = LinearEasing))
        currentGo(storyNext(currentIndex, currentTotal))
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (holding) 0f else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "logPhotoChrome",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.viewerBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .storyGestures(
                    excludeTop = excludeTop,
                    excludeBottom = excludeBottom,
                    swipeThreshold = sizes.viewerSwipeThreshold,
                    holdMillis = motion.storyHoldMillis,
                    onHoldChange = { holding = it },
                    onTap = { action -> currentGo(storyTapTarget(action, currentIndex, currentTotal)) },
                    onSwipe = { swipe -> currentGo(storySwipeTarget(swipe, currentIndex, currentTotal)) },
                ),
        ) {
            storyPreloadIndices(index, photos.size).forEach { photoIndex ->
                key(photoIndex) {
                    val shown = photoIndex == index
                    AsyncImage(
                        model = photos[photoIndex].url,
                        contentDescription = stringResource(R.string.log_photo_viewer_photo, title, photoIndex + 1),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (shown) 1f else 0f)
                            .graphicsLayer { alpha = if (shown) 1f else 0f }
                            .then(if (shown) Modifier else Modifier.clearAndSetSemantics {}),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(sizes.viewerScrimTop)
                .graphicsLayer { alpha = chromeAlpha }
                .background(Brush.verticalGradient(listOf(colors.viewerScrimTop, Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sizes.viewerScrimBottom)
                .graphicsLayer { alpha = chromeAlpha }
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.viewerScrimBottom))),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha }
                .statusBarsPadding()
                .padding(top = spacing.s8),
        ) {
            ProgressBars(
                count = photos.size,
                current = index,
                progress = { progress.value },
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.gutter, end = spacing.s12, top = spacing.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = typography.labelBold,
                        color = colors.onDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = spacing.s6)
                            .size(sizes.viewerTitleDot)
                            .clip(WalkLogTheme.shapes.pill)
                            .background(colors.onDarkSecondary),
                    )
                    Text(
                        text = dateStamp,
                        style = typography.dotStamp,
                        color = colors.onDarkSecondary,
                        maxLines = 1,
                    )
                }
                ViewerIconButton(
                    icon = WalkLogIcons.Grid,
                    contentDescription = stringResource(R.string.log_photo_viewer_open_grid),
                    onClick = onOpenGrid,
                )
                ViewerIconButton(
                    icon = WalkLogIcons.Close,
                    contentDescription = stringResource(R.string.log_photo_viewer_close),
                    onClick = onClose,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = chromeAlpha }
                .navigationBarsPadding()
                .padding(bottom = spacing.s24),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = photos.getOrNull(index)?.takenAtText.orEmpty(),
                    style = typography.dotStat,
                    color = colors.onDark,
                    modifier = Modifier.weight(1f),
                )
                if (photos.isNotEmpty()) {
                    Text(
                        text = photoCountText(index, photos.size),
                        style = typography.labelBold,
                        color = colors.onDarkSecondary,
                    )
                }
            }
            Spacer(Modifier.height(spacing.s12))
            ThumbnailStrip(photos = photos, current = index, onThumbClick = { go(StoryTarget.Show(it)) })
        }
    }
}

/**
 * 스토리 손동작. 짧게 누르고 떼면 onTap(위 · 아래 띠는 빼고), holdMillis 넘게 누르거나 끌기 시작하면 onHoldChange(true)로 멈추고
 * 손을 떼면 onHoldChange(false). 끌었다 떼면 움직인 거리로 onSwipe. 누르고 있다 뗀 것은 넘기기로 치지 않는다.
 * 위 버튼 · 썸네일 줄은 이 위에 겹친 형제라 그쪽을 누르면 여기로 오지 않는다.
 */
private fun Modifier.storyGestures(
    excludeTop: Dp,
    excludeBottom: Dp,
    swipeThreshold: Dp,
    holdMillis: Long,
    onHoldChange: (Boolean) -> Unit,
    onTap: (PhotoTapAction) -> Unit,
    onSwipe: (StorySwipe) -> Unit,
): Modifier = pointerInput(excludeTop, excludeBottom, swipeThreshold, holdMillis) {
    val topPx = excludeTop.toPx()
    val bottomPx = excludeBottom.toPx()
    val thresholdPx = swipeThreshold.toPx()
    awaitEachGesture {
        val down = awaitFirstDown()
        val height = size.height.toFloat()
        val inTapArea = down.position.y >= topPx && down.position.y <= height - bottomPx
        val holdDeadline = down.uptimeMillis + holdMillis
        var lastUptime = down.uptimeMillis
        var paused = false
        var dragging = false
        var drag = Offset.Zero
        val pause = {
            if (!paused) {
                paused = true
                onHoldChange(true)
            }
        }
        try {
            while (true) {
                val waitHold = inTapArea && !paused && !dragging
                val event = if (waitHold) {
                    withTimeoutOrNull((holdDeadline - lastUptime).coerceAtLeast(0L)) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    pause()
                    continue
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                lastUptime = change.uptimeMillis
                // 뗄 때의 이동도 먼저 더한다. 빠르게 밀면 중간 이동 없이 누름 · 뗌만 와서, 안 더하면 밀기가 누르기로 읽힌다
                drag += change.positionChange()
                if (change.changedToUpIgnoreConsumed()) {
                    when {
                        dragging || drag.getDistance() > viewConfiguration.touchSlop ->
                            onSwipe(storySwipe(drag.x, drag.y, thresholdPx))
                        paused -> Unit
                        inTapArea -> onTap(
                            photoTapAction(
                                x = down.position.x,
                                y = down.position.y,
                                width = size.width.toFloat(),
                                height = height,
                                excludeTop = topPx,
                                excludeBottom = bottomPx,
                            ),
                        )
                    }
                    break
                }
                if (!dragging && drag.getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                    pause()
                }
                if (dragging) change.consume()
            }
        } finally {
            if (paused) onHoldChange(false)
        }
    }
}

/** TalkBack 처럼 화면을 더듬어 읽는 중이면 true. 그때는 사진이 저절로 넘어가거나 닫히지 않게 한다. */
@Composable
private fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

@Composable
private fun ProgressBars(count: Int, current: Int, progress: () -> Float, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4),
    ) {
        repeat(count) { segment ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(WalkLogTheme.sizes.viewerProgressHeight)
                    .clip(WalkLogTheme.shapes.pill)
                    .background(colors.onDarkFaint)
                    // 매 프레임 바뀌는 진행은 그리기에서만 읽어 다시 구성하지 않는다
                    .drawBehind {
                        val fill = storySegmentFill(segment, current, progress())
                        if (fill > 0f) {
                            val width = size.width * fill
                            val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                            drawRect(colors.onDark, topLeft = Offset(left, 0f), size = Size(width, size.height))
                        }
                    },
            )
        }
    }
}

@Composable
private fun ThumbnailStrip(
    photos: List<LogPhotoPage>,
    current: Int,
    onThumbClick: (Int) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(sizes.viewerThumbCurrent + sizes.viewerThumbRingCurrent * 2),
        contentAlignment = Alignment.Center,
    ) {
        val viewportPx = constraints.maxWidth
        LaunchedEffect(current, viewportPx) {
            val target = with(density) {
                thumbnailScrollTarget(
                    index = current,
                    thumbPx = sizes.viewerThumb.roundToPx(),
                    currentThumbPx = sizes.viewerThumbCurrent.roundToPx(),
                    gapPx = sizes.viewerThumbGap.roundToPx(),
                    startPaddingPx = spacing.gutter.roundToPx(),
                    viewportPx = viewportPx,
                )
            }
            scrollState.animateScrollTo(target, tween(motion.duration, easing = motion.easeOut))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.viewerThumbLine)
                .background(colors.onDarkFaint),
        )
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .widthIn(min = maxWidth)
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(sizes.viewerThumbGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            photos.forEachIndexed { index, photo ->
                Thumbnail(
                    url = photo.url,
                    number = index + 1,
                    selected = index == current,
                    onClick = { onThumbClick(index) },
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(url: String, number: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val shape = WalkLogTheme.shapes.pill
    val size by animateDpAsState(
        targetValue = if (selected) sizes.viewerThumbCurrent else sizes.viewerThumb,
        animationSpec = tween(motion.duration, easing = motion.easeOut),
        label = "logPhotoThumbSize",
    )
    AsyncImage(
        model = url,
        contentDescription = stringResource(R.string.log_photo_viewer_thumb, number),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(colors.inkSecondary)
            .border(
                width = if (selected) sizes.viewerThumbRingCurrent else sizes.viewerThumbRing,
                color = if (selected) colors.onDark else colors.onDarkSecondary,
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun ViewerIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScaleSmall else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "logPhotoButtonPress",
    )
    Box(
        modifier = Modifier
            .size(sizes.iconButton)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.viewerButtonCircle)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(WalkLogTheme.shapes.pill)
                .background(colors.viewerButton),
        )
        Icon(icon, contentDescription = contentDescription, tint = colors.onDark, modifier = Modifier.size(sizes.iconSmall))
    }
}

@Composable
private fun PhotoGrid(
    photos: List<LogPhotoPage>,
    title: String,
    onBack: () -> Unit,
    onPhotoClick: (Int) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val typography = WalkLogTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = spacing.s8, end = spacing.gutter, top = spacing.s8, bottom = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.iconButton)
                    .clip(WalkLogTheme.shapes.pill)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = WalkLogIcons.Back,
                    contentDescription = stringResource(R.string.log_photo_viewer_back_to_viewer),
                    tint = colors.ink,
                    modifier = Modifier.size(sizes.icon),
                )
            }
            Row {
                Text(
                    text = stringResource(R.string.log_photo_viewer_grid_title),
                    style = typography.display,
                    color = colors.ink,
                    modifier = Modifier.alignByBaseline(),
                )
                Spacer(Modifier.width(spacing.s6))
                Text(
                    text = photos.size.toString(),
                    style = typography.numberStat,
                    color = colors.inkSecondary,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(GRID_COLUMNS),
            modifier = Modifier.fillMaxSize(),
            contentPadding = WindowInsets.navigationBars.asPaddingValues(),
            horizontalArrangement = Arrangement.spacedBy(spacing.s2),
            verticalArrangement = Arrangement.spacedBy(spacing.s2),
        ) {
            itemsIndexed(photos) { index, photo ->
                AsyncImage(
                    model = photo.url,
                    contentDescription = stringResource(R.string.log_photo_viewer_photo, title, index + 1),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .aspectRatio(1f)
                        .background(colors.hairline)
                        .clickable(role = Role.Button) { onPhotoClick(index) },
                )
            }
        }
    }
}

private const val GRID_COLUMNS = 3

private val PreviewPhotos = (1..9).map { LogPhotoPage("https://picsum.photos/seed/walklog$it/800/1200", "17:${30 + it}") }

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun PhotoStoryPreview() {
    WalkLogTheme {
        PhotoStory(
            title = "연남동 골목 한 바퀴",
            dateStamp = "26 11 18",
            photos = PreviewPhotos,
            index = 2,
            paused = true,
            onIndexChange = {},
            onOpenGrid = {},
            onClose = {},
        )
    }
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun PhotoGridPreview() {
    WalkLogTheme {
        PhotoGrid(photos = PreviewPhotos, title = "연남동 골목 한 바퀴", onBack = {}, onPhotoClick = {})
    }
}
