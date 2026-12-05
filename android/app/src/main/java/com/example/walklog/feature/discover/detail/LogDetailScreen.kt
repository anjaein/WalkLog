package com.example.walklog.feature.discover.detail

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.core.view.WindowCompat
import androidx.core.view.children
import androidx.core.view.insets.ProtectionLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.walklog.R
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogConfirmDialog
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogToastHost
import com.example.walklog.ui.components.WalkLogToastState
import com.example.walklog.ui.components.rememberWalkLogToastState
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

// 프로토타입 js/screens/log.js 의 스크롤 연출: 큰 제목은 p*1.7 로 빨리 사라지고, 작은 제목은 p 0.55 부터 나타난다
private const val BIG_TITLE_FADE_RATE = 1.7f
private const val MINI_TITLE_START = 0.55f

/**
 * 로그 상세. 내 로그(log/{logId})와 남의 로그(post/{postId}) 모두 이 화면이다.
 * 공유 시트(Intent)는 Context 가 필요해 여기서 띄우고, ViewModel 은 Android 를 모른다.
 */
@Composable
fun LogDetailScreen(
    logId: String,
    initialPhotoIndex: Int,
    onBack: () -> Unit,
    onViewOnMap: (logId: String, isMine: Boolean) -> Unit,
    onFollow: (logId: String) -> Unit,
    onAuthorClick: (authorId: String) -> Unit,
    onEdit: (logId: String) -> Unit,
    onDeleted: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LogDetailViewModel = viewModel(factory = LogDetailViewModel.factory(logId, initialPhotoIndex)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val toast = rememberWalkLogToastState()
    val resources = LocalResources.current
    val context = LocalContext.current
    val currentOnDeleted by rememberUpdatedState(onDeleted)
    val menuCloseMillis = WalkLogTheme.motion.duration.toLong()
    var loginDialogOpen by rememberSaveable { mutableStateOf(false) }
    var viewerGridShown by remember { mutableStateOf(false) }

    // 메뉴에 open 을 넘기는 같은 구성에서 시각을 잡아야, 닫힘 애니메이션이 실제로 시작된 때와 맞는다
    val menuClosedAt = remember(state.menuOpen) { if (state.menuOpen) null else SystemClock.uptimeMillis() }
    val currentMenuClosedAt by rememberUpdatedState(menuClosedAt)

    LaunchedEffect(viewModel) {
        // 토스트는 메뉴 아래에 그려지므로, 메뉴가 다 사라진 뒤에만 띄운다. 기다리는 사이 다시 열면 다시 닫힐 때까지 기다린다
        suspend fun awaitMenuGone() {
            while (true) {
                val closedAt = snapshotFlow { currentMenuClosedAt }.filterNotNull().first()
                val wait = toastWaitAfterMenuClose(closedAt, SystemClock.uptimeMillis(), menuCloseMillis)
                if (wait == 0L) return
                delay(wait)
            }
        }

        viewModel.events.collect { event ->
            when (event) {
                is LogDetailEvent.ShowMessage -> {
                    val message = resources.getString(event.messageRes)
                    if (event.afterMenuClose) {
                        launch {
                            awaitMenuGone()
                            toast.show(message)
                        }
                    } else {
                        toast.show(message)
                    }
                }
                LogDetailEvent.LoginRequired -> loginDialogOpen = true
                LogDetailEvent.Deleted -> currentOnDeleted()
            }
        }
    }

    val shareTitle = stringResource(R.string.action_share)
    val shareFooter = stringResource(R.string.log_detail_share_footer)
    val separator = stringResource(R.string.log_detail_separator)
    val onShare: (LogDetailUi) -> Unit = { detail ->
        val stats = resources.getString(R.string.log_detail_share_stats, detail.minutes, detail.distanceText)
        context.shareText(buildLogShareText(detail.title, detail.place, stats, shareFooter, separator), shareTitle)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LogDetailContent(
            state = state,
            toast = toast,
            onBack = onBack,
            onRetry = viewModel::retry,
            onShare = onShare,
            onMenuClick = viewModel::onMenuClick,
            onLikeClick = viewModel::onLikeClick,
            onSaveClick = viewModel::onSaveClick,
            onPhotoClick = viewModel::onPhotoClick,
            onViewOnMap = { detail -> onViewOnMap(detail.logId, detail.isMine) },
            onFollow = { detail -> onFollow(detail.logId) },
            onAuthorClick = { detail -> onAuthorClick(detail.authorId) },
        )

        val detail = state.detail
        val viewerStart = state.viewerStartIndex
        val viewerOpen = detail != null && viewerStart != null && detail.photos.isNotEmpty()
        if (detail != null) {
            // 사진 위에서는 흰 아이콘, 흰 사이드바 · 크림색 사진 모두 보기가 덮을 때만 어두운 아이콘
            StatusBarIcons(darkIcons = state.menuOpen || (viewerOpen && viewerGridShown))
        }
        if (detail != null && detail.isMine) {
            // 삭제 확인창은 사이드바가 닫힌 뒤에도 떠 있어야 해서 open 과 상관없이 늘 그린다
            LogMenu(
                open = state.menuOpen,
                title = detail.title,
                dateText = logDateLine(detail.date),
                visibility = detail.visibility,
                visibilityUpdating = state.visibilityUpdating,
                onDismiss = viewModel::onMenuDismiss,
                onEdit = {
                    viewModel.onMenuDismiss()
                    onEdit(detail.logId)
                },
                onShare = {
                    viewModel.onMenuDismiss()
                    onShare(detail)
                },
                onVisibilityChange = viewModel::setVisibility,
                onDelete = viewModel::deleteLog,
            )
        }

        if (viewerOpen) {
            val timeZone = remember { TimeZone.getDefault() }
            val pages = remember(detail.photos, timeZone) { toPhotoPages(detail.photos, timeZone) }
            LogPhotoViewer(
                title = detail.title,
                dateStamp = logDateStamp(detail.date),
                photos = pages,
                startIndex = viewerStart,
                onClose = {
                    viewerGridShown = false
                    viewModel.onViewerDismiss()
                },
                onGridShownChange = { viewerGridShown = it },
            )
        }

        if (state.deleting) DeletingOverlay()

        if (loginDialogOpen) {
            WalkLogConfirmDialog(
                title = stringResource(R.string.log_detail_login_title),
                body = stringResource(R.string.log_detail_login_body),
                confirmText = stringResource(R.string.log_detail_login_confirm),
                dismissText = stringResource(R.string.log_detail_login_later),
                onConfirm = {
                    loginDialogOpen = false
                    onLoginClick()
                },
                onDismiss = { loginDialogOpen = false },
            )
        }
    }
}

/** 삭제하는 동안 화면 전체를 막는다. 누르기 · 뒤로 가기 모두 먹는다. */
@Composable
private fun DeletingOverlay() {
    val colors = WalkLogTheme.colors
    val label = stringResource(R.string.log_detail_deleting)
    BackHandler {}
    Box(
        modifier = Modifier
            .fillMaxSize()
            .blockTouchesBelow()
            .background(colors.dim),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = colors.onDark,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun LogDetailContent(
    state: LogDetailUiState,
    toast: WalkLogToastState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onShare: (LogDetailUi) -> Unit,
    onMenuClick: () -> Unit,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onViewOnMap: (LogDetailUi) -> Unit,
    onFollow: (LogDetailUi) -> Unit,
    onAuthorClick: (LogDetailUi) -> Unit,
) {
    when (val content = state.content) {
        is LogDetailContent.Loaded -> LoadedLogDetail(
            detail = content.detail,
            isLiked = state.isLiked,
            isSaved = state.isSaved,
            toast = toast,
            onBack = onBack,
            onShare = { onShare(content.detail) },
            onMenuClick = onMenuClick,
            onLikeClick = onLikeClick,
            onSaveClick = onSaveClick,
            onPhotoClick = onPhotoClick,
            onViewOnMap = { onViewOnMap(content.detail) },
            onFollow = { onFollow(content.detail) },
            onAuthorClick = { onAuthorClick(content.detail) },
        )
        LogDetailContent.Loading -> LogDetailMessage(onBack = onBack, toast = toast) {
            val loadingLabel = stringResource(R.string.log_detail_loading)
            CircularProgressIndicator(
                color = WalkLogTheme.colors.ink,
                modifier = Modifier.semantics { contentDescription = loadingLabel },
            )
        }
        LogDetailContent.NotFound -> LogDetailMessage(onBack = onBack, toast = toast) {
            MessageText(
                title = stringResource(R.string.log_detail_not_found_title),
                body = stringResource(R.string.log_detail_not_found_body),
            )
        }
        is LogDetailContent.Failed -> LogDetailMessage(onBack = onBack, toast = toast) {
            val title = if (content.isNetwork) R.string.log_detail_toast_network else R.string.log_detail_error_title
            MessageText(title = stringResource(title), body = null)
            Spacer(Modifier.height(WalkLogTheme.spacing.s16))
            PillButton(
                text = stringResource(R.string.action_retry),
                onClick = onRetry,
                size = PillSize.SMALL,
                style = PillStyle.INK,
            )
        }
    }
}

/** 불러오는 중 · 없는 로그 · 오류. 크림 바탕 가운데에 내용을 두고, 왼쪽 위에 뒤로 가기만 있다. */
@Composable
private fun LogDetailMessage(
    onBack: () -> Unit,
    toast: WalkLogToastState,
    content: @Composable () -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = spacing.gutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
        CircleIconButton(
            icon = WalkLogIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            style = CircleIconButtonStyle.LINE,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = spacing.s16, top = spacing.s4),
        )
        WalkLogToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = spacing.s24),
        )
    }
}

@Composable
private fun MessageText(title: String, body: String?) {
    val typography = WalkLogTheme.typography
    val colors = WalkLogTheme.colors
    Text(text = title, style = typography.subhead, color = colors.ink, textAlign = TextAlign.Center)
    if (body != null) {
        Spacer(Modifier.height(WalkLogTheme.spacing.s4))
        Text(text = body, style = typography.label, color = colors.inkTertiary, textAlign = TextAlign.Center)
    }
}

/**
 * 스크롤 하나로 움직인다. 사진은 뒤에 고정해 두고, 그 위 스크롤 영역(시트가 다 올라왔을 때의 위 끝부터 화면 아래까지)에
 * '빈 칸(사진이 보이는 높이) + 시트'를 쌓는다. 스크롤하면 시트가 사진 위로 올라오고,
 * 빈 칸을 다 넘기면 시트 위 끝이 스크롤 영역 위 끝에 닿아 거기서 멈춘 것처럼 보이며 그 뒤로는 시트 내용만 올라간다.
 * 이때 시트 둥근 머리(손잡이)를 같은 자리에 덧그려 둔다. 제목 · 버튼 줄은 스크롤 위치(p)로 투명도와 위치만 바꾼다.
 */
@Composable
private fun LoadedLogDetail(
    detail: LogDetailUi,
    isLiked: Boolean,
    isSaved: Boolean,
    toast: WalkLogToastState,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onMenuClick: () -> Unit,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onViewOnMap: () -> Unit,
    onFollow: () -> Unit,
    onAuthorClick: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scroll = rememberScrollState()
    var miniTitleHeightPx by remember { mutableIntStateOf(0) }
    var bigTitleHeightPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        val screenHeight = maxHeight
        val topBarBottom = statusTop + spacing.s4 + sizes.iconButton
        val miniTitleTop = topBarBottom + spacing.s20
        val layout = with(density) {
            logSheetLayout(
                screenHeight = screenHeight,
                sheetPeek = sizes.logSheetPeek,
                minDockTop = statusTop + sizes.logSheetDock,
                miniTitleBottom = miniTitleTop + miniTitleHeightPx.toDp(),
                gap = spacing.s12,
                topBarBottom = topBarBottom,
                bigTitleHeight = bigTitleHeightPx.toDp(),
                bigTitleBottomInset = spacing.s32,
            )
        }
        val dockTop = layout.dockTop
        val peekTop = layout.peekTop
        val travelPx = with(density) { (peekTop - dockTop).toPx() }.coerceAtLeast(1f)
        val revealPx = with(density) { sizes.logRevealScroll.toPx() }
        val titleShiftPx = with(density) { sizes.logTitleShift.toPx() }
        val miniShiftPx = with(density) { sizes.logMiniTitleShift.toPx() }
        // 매 프레임 바뀌는 값은 graphicsLayer 안에서만 읽어 다시 그리기만 하고 다시 구성하지 않는다
        val progress: () -> Float = if (layout.collapsed) {
            { 1f }
        } else {
            { (scroll.value / travelPx).coerceIn(0f, 1f) }
        }
        val revealed by remember(revealPx) { derivedStateOf { scroll.value > revealPx } }
        val heroAuthorOn = heroAuthorActive(layout.collapsed, revealed)
        val currentHeroAuthorOn by rememberUpdatedState(heroAuthorOn)
        val currentOnAuthorClick by rememberUpdatedState(onAuthorClick)
        val heroAuthor = remember { HeroAuthorAnchor() }
        val heroAuthorInteraction = remember { MutableInteractionSource() }
        val authorRevealScroll: () -> Float = if (layout.collapsed) {
            { Float.POSITIVE_INFINITY }
        } else {
            { scroll.value.toFloat() }
        }
        val flingPx = with(density) { sizes.logSheetFlingVelocity.toPx() }
        val docked by remember(travelPx) { derivedStateOf { scroll.value >= travelPx - 1f } }
        // 손으로 미는 동안(던지기 포함)만 값이 있고, 그 밖에는 NaN 이라 접근성 · 키보드 · 휠 스크롤은 막지 않는다
        val gestureStart = remember { floatArrayOf(Float.NaN) }
        val dockStop = remember(travelPx, layout.collapsed, revealPx, flingPx, motion) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (layout.collapsed) return Offset.Zero
                    val eat = sheetDockOverflow(gestureStart[0], scroll.value.toFloat(), travelPx, available.y)
                    return Offset(0f, eat)
                }

                // 끌기가 끝나면(취소 포함) 속도가 0이어도 던지기 전에 늘 불린다. 시트가 중간에 서지 않게 peek · dock 으로 붙이고 힘은 다 먹는다.
                // animateScrollTo 는 nested scroll 을 거치지 않아 onPreScroll 에 막히지 않고, 다시 잡으면 끌기(UserInput)가 이 애니메이션을 끊는다
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (layout.collapsed) return Velocity.Zero
                    val target = sheetSettleTarget(
                        startValue = gestureStart[0],
                        value = scroll.value.toFloat(),
                        dock = travelPx,
                        velocityY = available.y,
                        flingThreshold = flingPx,
                        moveThreshold = revealPx,
                    ) ?: return Velocity.Zero
                    scroll.animateScrollTo(target.roundToInt(), tween(motion.sheetSettle, easing = motion.sheetSettleEasing))
                    return available
                }

                // 끌기가 끝나면 던지기가 없어도 늘 불린다. 남은 힘을 넘기면 dock 한가운데에서 끝 늘어남(overscroll)이 생긴다
                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    val held = !layout.collapsed && heldAtDock(gestureStart[0], scroll.value.toFloat(), travelPx)
                    gestureStart[0] = Float.NaN
                    return if (held) available else Velocity.Zero
                }
            }
        }
        val baseFling = ScrollableDefaults.flingBehavior()
        val dockFling = remember(baseFling, travelPx, layout.collapsed, revealPx, flingPx, motion) {
            object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                    // 기본 던지기가 아니라서 마우스 휠을 멈출 때도 불린다. 손으로 민 게 아니면 기본처럼 관성 없이 끝낸다
                    if (gestureStart[0].isNaN()) return 0f
                    val outer = this
                    // dockStop 이 먹은 양도 움직인 것으로 돌아와 던지기가 보이지 않게 계속 돌고, 그동안 시트 안 탭이 멈춤으로 먹힌다.
                    // dock 에 걸려 안 움직이면 0을 돌려 기본 던지기가 스스로 끝나게 한다
                    val stopAtDock = object : ScrollScope {
                        override fun scrollBy(pixels: Float): Float {
                            val before = scroll.value
                            val consumed = outer.scrollBy(pixels)
                            val stuck = scroll.value == before && !layout.collapsed &&
                                flingBlockedAtDock(gestureStart[0], before.toFloat(), travelPx, pixels)
                            return if (stuck) 0f else consumed
                        }
                    }
                    val left = with(baseFling) { stopAtDock.performFling(initialVelocity) }
                    // dock 에서 시작해 막히지 않는 쪽으로 던지면 중간에서 멈출 수 있어 여기서도 붙인다. 던지기가 끝난 뒤라 속도는 0으로 본다
                    val target = if (layout.collapsed) null else sheetSettleTarget(
                        startValue = gestureStart[0],
                        value = scroll.value.toFloat(),
                        dock = travelPx,
                        velocityY = 0f,
                        flingThreshold = flingPx,
                        moveThreshold = revealPx,
                    )
                    if (target != null) {
                        var last = scroll.value.toFloat()
                        animate(last, target, animationSpec = tween(motion.sheetSettle, easing = motion.sheetSettleEasing)) { v, _ ->
                            outer.scrollBy(v - last)
                            last = v
                        }
                    }
                    return left
                }
            }
        }

        val actionBarHeight = spacing.s12 + sizes.pillLarge + spacing.s16 + navBottom
        val sheetBottomSpace = if (detail.isMine) navBottom + spacing.s32 else actionBarHeight + spacing.s24

        LogHero(
            url = detail.heroUrl,
            height = peekTop + spacing.s32,
            statusTop = statusTop,
            progress = progress,
        )

        BigTitle(
            detail = detail,
            hidden = layout.collapsed,
            onContentHeight = { bigTitleHeightPx = it },
            onAuthorClick = if (heroAuthorOn) onAuthorClick else null,
            authorInteraction = heroAuthorInteraction,
            onAuthorPlaced = { heroAuthor.chip = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(peekTop - spacing.s32)
                .graphicsLayer {
                    val p = progress()
                    alpha = (1f - p * BIG_TITLE_FADE_RATE).coerceIn(0f, 1f)
                    translationY = -p * titleShiftPx
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = dockTop)
                // 손을 댈 때의 위치를 기억한다. 던지기 중에 다시 잡으면 그때가 새 시작이다
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        // 마우스로는 끌어 스크롤하지 않아 onPostFling 이 오지 않는다. 기록하면 휠 · 접근성 스크롤까지 dock 에 막힌다
                        if (down.type == PointerType.Mouse) return@awaitEachGesture
                        gestureStart[0] = scroll.value.toFloat()
                        var dragged = scroll.isScrollInProgress
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val moved = event.changes.any {
                                it.id == down.id && abs(it.position.y - down.position.y) >= viewConfiguration.touchSlop
                            }
                            dragged = dragged || moved || scroll.isScrollInProgress
                        } while (event.changes.any { it.pressed })
                        // 끌었으면 손을 뗀 뒤 던지기까지 막아야 하므로 dockStop.onPostFling 에서 지운다.
                        // 탭만 했으면 onPostFling 이 오지 않아 여기서 지운다
                        if (!dragged) gestureStart[0] = Float.NaN
                    }
                }
                .nestedScroll(dockStop)
                .verticalScroll(scroll, flingBehavior = dockFling),
        ) {
            // 폭을 안 주면 Column 안 Spacer 는 폭 0이라 탭이 닿지 않는다
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(peekTop - dockTop)
                    .onPlaced { heroAuthor.cover = it }
                    .forwardHeroAuthorTap(
                        anchor = heroAuthor,
                        active = { currentHeroAuthorOn },
                        isScrolling = { scroll.isScrollInProgress },
                        interaction = heroAuthorInteraction,
                        onClick = { currentOnAuthorClick() },
                    ),
            )
            LogDetailSheet(
                detail = detail,
                onAuthorClick = onAuthorClick,
                onPhotoClick = onPhotoClick,
                onViewOnMap = onViewOnMap,
                bottomSpace = sheetBottomSpace,
                authorRevealScroll = authorRevealScroll,
                authorActive = layout.collapsed || revealed,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = screenHeight - dockTop),
            )
        }

        if (docked) {
            SheetCap(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = dockTop),
            )
        }

        MiniTitle(
            detail = detail,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = miniTitleTop)
                .padding(horizontal = spacing.gutter)
                .onSizeChanged { miniTitleHeightPx = it.height }
                .graphicsLayer {
                    val p = progress()
                    alpha = ((p - MINI_TITLE_START) / (1f - MINI_TITLE_START)).coerceIn(0f, 1f)
                    translationY = (1f - p) * miniShiftPx
                },
        )

        TopBar(
            isMine = detail.isMine,
            isSaved = isSaved,
            showSave = !revealed,
            onBack = onBack,
            onShare = onShare,
            onMenuClick = onMenuClick,
            onSaveClick = onSaveClick,
        )

        if (!detail.isMine) {
            val barShown by animateFloatAsState(
                targetValue = if (revealed) 1f else 0f,
                animationSpec = tween(motion.durationSlow, easing = motion.easeOut),
                label = "logActionBar",
            )
            LogActionBar(
                hidden = !revealed,
                isLiked = isLiked,
                isSaved = isSaved,
                likeCount = detail.likeCount,
                onLikeClick = onLikeClick,
                onSaveClick = onSaveClick,
                onFollow = onFollow,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { translationY = (1f - barShown) * size.height },
            )
        }

        // 아래에 고정된 버튼 줄이 있으면 그 위 12, 없으면 화면 아래에서 띄운다
        val toastBottom by animateDpAsState(
            targetValue = if (!detail.isMine && revealed) actionBarHeight + spacing.s12 else navBottom + spacing.s24,
            animationSpec = tween(motion.duration, easing = motion.easeOut),
            label = "logToastBottom",
        )
        WalkLogToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = toastBottom),
        )
    }
}

/** 사진 위 작성자 박스와 그 위를 덮은 빈 칸의 자리. 탭할 때만 읽으므로 상태로 두지 않는다. */
private class HeroAuthorAnchor {
    var chip: LayoutCoordinates? = null
    var cover: LayoutCoordinates? = null

    /** 빈 칸 기준 박스 자리. 제목의 graphicsLayer 이동과 스크롤 위치가 그 순간 값으로 들어간다. */
    fun chipBoundsInCover(): Rect? {
        val chip = chip?.takeIf { it.isAttached } ?: return null
        val cover = cover?.takeIf { it.isAttached } ?: return null
        return cover.localBoundingBoxOf(chip, clipBounds = false)
    }
}

/**
 * 사진 위 작성자 박스는 시트 스크롤 영역 아래에 깔려 직접 눌리지 않아, 덮은 빈 칸에서 박스 자리의 탭만 골라 넘긴다.
 * 누름은 먹지 않으므로 끌면 그대로 시트 스크롤이 되고, 스크롤이 움직임을 먹으면 탭은 취소된다.
 */
private fun Modifier.forwardHeroAuthorTap(
    anchor: HeroAuthorAnchor,
    active: () -> Boolean,
    isScrolling: () -> Boolean,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
): Modifier = pointerInput(anchor, interaction) {
    awaitEachGesture {
        val down = awaitFirstDown()
        // 시트가 움직이는 중의 탭은 멈춤으로 먹힌다
        if (isScrolling()) return@awaitEachGesture
        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
        val box = anchor.chipBoundsInCover()
        if (box == null || !isHeroAuthorTap(active(), box, down.position, up.position)) return@awaitEachGesture
        up.consume()
        val press = PressInteraction.Press(up.position - box.topLeft)
        interaction.tryEmit(press)
        interaction.tryEmit(PressInteraction.Release(press))
        onClick()
    }
}

@Composable
private fun LogHero(url: String?, height: Dp, statusTop: Dp, progress: () -> Float) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            // 사진이 없거나 불러오는 동안은 흰 글자가 읽히는 어두운 바탕
            .background(colors.inkSecondary),
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusTop + sizes.logHeroScrimTop)
                .background(Brush.verticalGradient(listOf(colors.logScrimTop, Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sizes.logHeroScrimBottom)
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.logScrimBottom))),
        )
        // 시트를 올릴수록 사진을 어둡게 해서 위에 남는 작은 제목이 읽히게 한다
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = progress() }
                .background(colors.dim),
        )
    }
}

@Composable
private fun BigTitle(
    detail: LogDetailUi,
    hidden: Boolean,
    onContentHeight: (Int) -> Unit,
    onAuthorClick: (() -> Unit)?,
    authorInteraction: MutableInteractionSource,
    onAuthorPlaced: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography
    Box(modifier = modifier.then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)) {
        // 칸보다 길어도 제 높이를 재야 위 버튼 줄과 겹치는지 알 수 있어서 높이 제한 없이 잰다
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                .onSizeChanged { onContentHeight(it.height) }
                .padding(horizontal = spacing.gutter),
        ) {
            if (detail.authorHandle != null) {
                // 스크롤 영역 아래에 깔려 터치는 덮은 빈 칸이 넘겨준다(forwardHeroAuthorTap). 여기 onClick 은 접근성과 덮이지 않은 자리용
                AuthorChip(
                    handle = detail.authorHandle,
                    photoUrl = detail.authorPhotoUrl,
                    avatarSize = WalkLogTheme.sizes.logAuthorAvatar,
                    color = colors.onDark,
                    onClick = onAuthorClick,
                    modifier = Modifier.onPlaced(onAuthorPlaced),
                    interactionSource = authorInteraction,
                )
                Spacer(Modifier.height(spacing.s12))
            }
            Text(
                text = detail.title,
                style = typography.display,
                color = colors.onDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(spacing.s8))
            Text(text = logDateLine(detail.date), style = typography.label, color = colors.onDark)
        }
    }
}

@Composable
private fun MiniTitle(detail: LogDetailUi, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val typography = WalkLogTheme.typography
    Column(modifier = modifier) {
        Text(
            text = detail.title,
            style = typography.title,
            color = colors.onDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = logDateLine(detail.date), style = typography.label, color = colors.onDark)
    }
}

@Composable
internal fun logDateLine(date: LogDateParts): String = formatLogDateLine(
    parts = date,
    weekdayLabels = stringArrayResource(R.array.log_detail_weekdays).toList(),
    format = stringResource(R.string.log_detail_date),
)

/** 시트가 다 올라온 뒤 시트 머리를 같은 자리에 덧그린다. 그 아래로 시트 내용이 지나간다. */
@Composable
private fun SheetCap(modifier: Modifier = Modifier) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier = modifier
            .height(spacing.s24)
            .clip(WalkLogTheme.shapes.sheetLarge)
            .background(WalkLogTheme.colors.surface),
        contentAlignment = Alignment.TopCenter,
    ) {
        SheetHandle(Modifier.padding(top = spacing.s8))
    }
}

@Composable
private fun TopBar(
    isMine: Boolean,
    isSaved: Boolean,
    showSave: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onMenuClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = spacing.s16, end = spacing.s16, top = spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(
            icon = WalkLogIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            style = CircleIconButtonStyle.FLOAT,
        )
        Spacer(Modifier.weight(1f))
        // QA: 공유는 메뉴 안이 아니라 밖에 바로 보이게 둔다
        CircleIconButton(
            icon = WalkLogIcons.Share,
            contentDescription = stringResource(R.string.action_share),
            onClick = onShare,
            style = CircleIconButtonStyle.FLOAT,
        )
        if (isMine) {
            CircleIconButton(
                icon = WalkLogIcons.Menu,
                contentDescription = stringResource(R.string.log_detail_menu),
                onClick = onMenuClick,
                style = CircleIconButtonStyle.FLOAT,
                modifier = Modifier.padding(start = spacing.s8),
            )
        } else {
            // 아래 버튼 줄에 저장이 생기면 위 저장 버튼은 비켜 준다
            AnimatedVisibility(
                visible = showSave,
                enter = fadeIn(tween(motion.duration, easing = motion.easeOut)) +
                    scaleIn(tween(motion.duration, easing = motion.easeOut)) +
                    expandHorizontally(tween(motion.duration, easing = motion.easeOut)),
                exit = fadeOut(tween(motion.durationFast, easing = motion.easeOut)) +
                    scaleOut(tween(motion.duration, easing = motion.easeOut)) +
                    shrinkHorizontally(tween(motion.duration, easing = motion.easeOut)),
            ) {
                CircleIconButton(
                    icon = if (isSaved) WalkLogIcons.BookmarkFill else WalkLogIcons.Bookmark,
                    contentDescription = stringResource(if (isSaved) R.string.log_detail_unsave else R.string.log_detail_save),
                    onClick = onSaveClick,
                    style = CircleIconButtonStyle.FLOAT,
                    modifier = Modifier.padding(start = spacing.s8),
                )
            }
        }
    }
}

/** 남의 로그 아래 고정 버튼 줄: 좋아요 · 저장 · 따라 걷기. */
@Composable
private fun LogActionBar(
    hidden: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    likeCount: Int,
    onLikeClick: () -> Unit,
    onSaveClick: () -> Unit,
    onFollow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    Row(
        modifier = modifier
            // 올라오기 전(화면 밖)에는 저장이 위 버튼과 두 번 읽히지 않게 접근성 트리에서 뺀다
            .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
            .fillMaxWidth()
            // 버튼 사이 빈 곳 · 위아래 여백을 눌러도 뒤 시트가 눌리지 않게 막는다
            .blockTouchesBelow()
            .background(colors.surface)
            .drawBehind {
                drawLine(colors.hairline, Offset.Zero, Offset(size.width, 0f), strokeWidth = sizes.hairline.toPx())
            }
            .navigationBarsPadding()
            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s12, bottom = spacing.s16),
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PressScaleButton(
            onClick = onLikeClick,
            contentDescription = stringResource(if (isLiked) R.string.log_detail_unlike else R.string.log_detail_like),
            modifier = Modifier.padding(start = spacing.s12, end = spacing.s12 + spacing.s2),
        ) {
            ReactionIcon(if (isLiked) WalkLogIcons.HeartFill else WalkLogIcons.Heart)
            Text(text = likeCount.toString(), style = WalkLogTheme.typography.numberAction, color = colors.ink)
        }
        PressScaleButton(
            onClick = onSaveClick,
            contentDescription = stringResource(if (isSaved) R.string.log_detail_unsave else R.string.log_detail_save),
            modifier = Modifier.size(sizes.pillLarge),
        ) {
            ReactionIcon(if (isSaved) WalkLogIcons.BookmarkFill else WalkLogIcons.Bookmark)
        }
        PillButton(
            text = stringResource(R.string.log_detail_follow),
            onClick = onFollow,
            modifier = Modifier.weight(1f),
            size = PillSize.LARGE,
            style = PillStyle.COBALT,
            leadingIcon = WalkLogIcons.Nav,
        )
    }
}

@Composable
private fun ReactionIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = WalkLogTheme.colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.icon))
}

/** 아이콘 버튼은 누르는 동안 0.9 로 줄었다가 돌아온다. */
@Composable
private fun PressScaleButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = WalkLogTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScaleIcon else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "reactionPressScale",
    )
    Row(
        modifier = Modifier
            .height(WalkLogTheme.sizes.pillLarge)
            .clip(WalkLogTheme.shapes.pill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription }
            .then(modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s6, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/**
 * 상태 표시줄 아이콘 색을 정한다(darkIcons = 밝은 바탕용 어두운 아이콘). 화면을 나가면 들어오기 전 값으로 되돌린다.
 * 겹마다 따로 바꾸고 되돌리면 닫히는 순서에 따라 엉키므로, 상세 화면 한 곳에서만 부른다.
 */
@Composable
private fun StatusBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val controller = remember(view) {
        view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    val before = remember(controller) { controller?.isAppearanceLightStatusBars }
    SideEffect { controller?.isAppearanceLightStatusBars = darkIcons }
    DisposableEffect(controller) {
        onDispose {
            if (controller != null && before != null) controller.isAppearanceLightStatusBars = before
        }
    }
    TransparentSystemBarScrim(view)
}

/**
 * MainActivity 의 enableEdgeToEdge 가 깐 크림색 시스템 바 바탕을 이 화면에서만 걷어 사진이 상태 표시줄 밑까지 깔리게 한다.
 * API 35+ 는 decorView 에 붙은 ProtectionLayout 이, 그 아래는 window.statusBarColor 가 바탕을 칠한다.
 * 같이 숨는 아래 내비 바 바탕은 액션 바 · 시트가 surface 색으로 navigationBars 만큼 채워서 티가 나지 않는다.
 */
@Composable
private fun TransparentSystemBarScrim(view: View) {
    val window = remember(view) { view.context.findActivity()?.window } ?: return
    DisposableEffect(window) {
        @Suppress("DEPRECATION")
        val colorBefore = window.statusBarColor
        val protections = (window.decorView as? ViewGroup)?.children
            ?.filterIsInstance<ProtectionLayout>()
            ?.associateWith { it.visibility }
            .orEmpty()
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        protections.keys.forEach { it.visibility = View.INVISIBLE }
        onDispose {
            protections.forEach { (layout, visibility) -> layout.visibility = visibility }
            @Suppress("DEPRECATION")
            window.statusBarColor = colorBefore
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.shareText(text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, chooserTitle))
}

private val PreviewDetail = LogDetailUi(
    logId = "l1",
    authorId = "u1",
    isMine = false,
    title = "망원시장 지나 강까지",
    text = "망원시장에서 고로케 하나 사 들고 강까지.\n해 지기 직전에 도착하면 딱 좋아요.",
    place = "망원동",
    date = LogDateParts("2026.11.12", 3),
    minutes = 18,
    distanceText = "1.2",
    photos = List(7) { LogPhoto(url = "") },
    course = CourseDrawing(listOf(listOf(CoursePoint(0f, 1f), CoursePoint(0.5f, 0.5f), CoursePoint(1f, 0f)))),
    visibility = Visibility.PUBLIC,
    likeCount = 128,
    saveCount = 41,
    authorHandle = "@mangwon_cat",
    authorPhotoUrl = null,
)

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun LogDetailOthersPreview() {
    WalkLogTheme {
        LogDetailContent(
            state = LogDetailUiState(content = LogDetailContent.Loaded(PreviewDetail), isLiked = true),
            toast = rememberWalkLogToastState(),
            onBack = {},
            onRetry = {},
            onShare = {},
            onMenuClick = {},
            onLikeClick = {},
            onSaveClick = {},
            onPhotoClick = {},
            onViewOnMap = {},
            onFollow = {},
            onAuthorClick = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun LogDetailFailedPreview() {
    WalkLogTheme {
        LogDetailContent(
            state = LogDetailUiState(content = LogDetailContent.Failed(isNetwork = true)),
            toast = rememberWalkLogToastState(),
            onBack = {},
            onRetry = {},
            onShare = {},
            onMenuClick = {},
            onLikeClick = {},
            onSaveClick = {},
            onPhotoClick = {},
            onViewOnMap = {},
            onFollow = {},
            onAuthorClick = {},
        )
    }
}
