package com.example.walklog.feature.mypage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.User
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.InkChip
import com.example.walklog.ui.components.LOG_CARD_ASPECT
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.RecordingGlyphLine
import com.example.walklog.ui.components.WalkLogAvatar
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.RecordingDimensions
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.ShapePoint
import com.example.walklog.domain.fitFollowProgressToBox
import com.example.walklog.ui.theme.HomeFollowDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun HomeRoute(
    onOpenProfileEdit: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMyLogs: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLog: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFollow: (String) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(uiState, onOpenProfileEdit, onOpenSettings, onOpenMap, onOpenMyLogs, onOpenArchive, onOpenLog, onSignIn, onOpenFollow)
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenProfileEdit: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMyLogs: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLog: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFollow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    // 다른 화면에 갔다 와도 보던 카드에서 이어 보도록 여기서 들고 있는다 (프로토타입 WL.hx.deckIndex)
    var deckIndex by rememberSaveable { mutableIntStateOf(0) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.gutter),
    ) {
        when (uiState) {
            HomeUiState.Loading -> LoadingState(Modifier.padding(top = spacing.s32 * 4))
            HomeUiState.SignedOut -> SignedOutState(onSignIn, Modifier.padding(top = spacing.s32 * 4))
            is HomeUiState.Error -> ErrorState(uiState.messageRes, Modifier.padding(top = spacing.s32 * 4))
            is HomeUiState.Ready -> {
                ProfileRow(uiState.user, onOpenProfileEdit, onOpenSettings)
                // 기록 중이면 기록 위젯이 먼저다. 기록을 멈추는 길이 이 위젯이라 따라 걷기 카드로 가리지 않는다
                val following = uiState.following?.takeUnless { uiState.today.recording }
                if (following != null) {
                    FollowingWidget(following) { onOpenFollow(following.courseId) }
                } else {
                    TodayWidget(uiState.today, onOpenMap)
                }
                Spacer(Modifier.height(spacing.s12))
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                    MyLogsWidget(uiState.logs, onOpenMyLogs, Modifier.weight(1f))
                    ArchiveWidget(uiState.savedCount, onOpenArchive, Modifier.weight(1f))
                }
                Spacer(Modifier.height(spacing.s12))
                if (uiState.logs.isEmpty()) {
                    EmptyDeck()
                } else {
                    LogDeck(uiState.logs, deckIndex, { deckIndex = it }, onOpenLog)
                }
            }
        }
        Spacer(Modifier.height(navBarClearance()))
    }
}

@Composable
private fun ProfileRow(user: User?, onOpenProfileEdit: () -> Unit, onOpenSettings: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(WalkLogTheme.shapes.pill)
                .clickable(role = Role.Button, onClick = onOpenProfileEdit),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            WalkLogAvatar(user?.photoUrl, stringResource(R.string.screen_profile_edit), WalkLogTheme.sizes.avatar)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
                Text(
                    user?.name ?: stringResource(R.string.profile_missing),
                    style = WalkLogTheme.typography.subhead,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (user != null) {
                    Text(stringResource(R.string.handle_format, user.handle), style = WalkLogTheme.typography.caption, color = colors.inkSecondary)
                }
            }
        }
        CircleIconButton(WalkLogIcons.Gear, stringResource(R.string.screen_settings), onOpenSettings, style = CircleIconButtonStyle.LINE)
    }
}

/**
 * 오늘 위젯 (프로토타입 홈 todayWidget()). 기록 중이면 '● 걷는 중', 아니면 '오늘' 칩.
 * 동 이름(기록 중에만 안다) · 오늘 걸은 분 · 미리 넣은 사진 수 · 오른쪽 오늘 길(없으면 속 빈 시작 원). 누르면 지도 탭으로 간다.
 */
@Composable
private fun TodayWidget(today: HomeToday, onOpenMap: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(WalkLogTheme.sizes.todayWidgetHeight)
            .clip(WalkLogTheme.shapes.widget)
            .background(colors.tomato)
            .clickable(role = Role.Button, onClick = onOpenMap),
    ) {
        if (today.route != null) {
            RecordingGlyphLine(
                route = today.route,
                color = colors.ink,
                strokeWidth = RecordingDimensions.widgetGlyphStroke,
                startFill = colors.tomato,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = RecordingDimensions.widgetGlyphTop, end = spacing.s12)
                    .size(
                        minOf(maxWidth * RecordingDimensions.widgetGlyphWidthFraction, RecordingDimensions.widgetGlyphMaxWidth),
                        RecordingDimensions.widgetGlyphHeight,
                    ),
            )
        } else {
            Box(
                Modifier
                    .offset(x = maxWidth * RecordingDimensions.widgetOriginLeftFraction, y = maxHeight / 2)
                    .size(RecordingDimensions.widgetOrigin)
                    .border(RecordingDimensions.widgetOriginBorder, colors.ink, WalkLogTheme.shapes.pill),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = spacing.s16, top = spacing.s16, end = spacing.s16, bottom = spacing.s20),
        ) {
            if (today.recording) {
                InkChip(stringResource(R.string.home_walking), dotColor = colors.tomato, pulse = true)
            } else {
                InkChip(stringResource(R.string.home_today))
            }
            today.placeName?.let { place ->
                Spacer(Modifier.height(spacing.s12))
                Text(
                    place,
                    style = WalkLogTheme.typography.title,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(RecordingDimensions.widgetTitleWidthFraction),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(RecordingDimensions.widgetMetaGap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                    Text(today.minutes.toString(), style = WalkLogTheme.typography.dotBig, color = colors.ink, modifier = Modifier.alignByBaseline())
                    Text(
                        stringResource(R.string.log_minutes_unit),
                        style = WalkLogTheme.typography.label,
                        color = colors.ink,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                // 분 숫자 줄 높이가 프로토타입(32)보다 4 커서, 바닥에서 2 더 띄워야 사진 수가 같은 자리에 온다
                Row(
                    modifier = Modifier.padding(bottom = spacing.s4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s4),
                ) {
                    Icon(WalkLogIcons.Camera, contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.iconTiny))
                    Text(today.photoCount.toString(), style = WalkLogTheme.typography.dotStamp, color = colors.ink)
                }
            }
        }
    }
}

/** 따라 걷는 중인 오늘 위젯 (피그마 476:1643). 남의 로그는 코발트, 내 로그는 토마토 바탕이다. */
@Composable
private fun FollowingWidget(following: HomeFollowing, onClick: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val background = if (following.mine) colors.myLog else colors.othersLog
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(WalkLogTheme.sizes.todayWidgetHeight)
            .clip(WalkLogTheme.shapes.widget)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        FollowProgressArt(
            following.routeSegments,
            following.coveredMeters,
            background,
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = HomeFollowDimensions.artEndPadding, bottom = spacing.s16)
                .size(HomeFollowDimensions.artWidth, HomeFollowDimensions.artHeight),
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = spacing.s16, top = spacing.s16, end = spacing.s16, bottom = HomeFollowDimensions.bottomPadding),
        ) {
            Row(
                modifier = Modifier
                    .background(colors.background, WalkLogTheme.shapes.pill)
                    .padding(
                        start = spacing.s8, end = HomeFollowDimensions.chipEndPadding,
                        top = HomeFollowDimensions.chipVerticalPadding, bottom = HomeFollowDimensions.chipVerticalPadding,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s6),
            ) {
                Icon(WalkLogIcons.Nav, contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.iconChip))
                Text(stringResource(R.string.home_following), style = type.labelBold, color = colors.ink)
            }
            Spacer(Modifier.height(spacing.s8 + spacing.s2))
            Text(following.title, style = type.title, color = colors.onDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                following.authorHandle?.let { stringResource(R.string.home_following_author, it) }.orEmpty(),
                Modifier.padding(top = HomeFollowDimensions.handleTop),
                style = type.caption, color = colors.onDark, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(HomeFollowDimensions.remainingGap)) {
                Text(following.remainingMinutes.toString(), Modifier.alignByBaseline(), style = type.dotBig, color = colors.onDark)
                Text(stringResource(R.string.home_following_remaining), Modifier.alignByBaseline(), style = type.label, color = colors.onDark)
            }
        }
    }
}

/** 코스 진행 그림: 걸은 길은 흰 실선, 남은 길은 흰 점선, 시작은 속 빈 원, 끝은 네모, 지금 자리는 테두리 원과 옅은 둘레. */
@Composable
private fun FollowProgressArt(segments: List<List<GeoPoint>>, coveredMeters: Double, background: Color, modifier: Modifier) {
    val line = WalkLogTheme.colors.onDark
    Box(
        modifier.drawWithCache {
            val inset = HomeFollowDimensions.artInset.toPx()
            val width = (size.width - inset * 2).coerceAtLeast(1f)
            val height = (size.height - inset * 2).coerceAtLeast(1f)
            val shape = fitFollowProgressToBox(segments, coveredMeters, width / height)
            fun ShapePoint.at() = Offset(inset + x * width, inset + y * height)
            fun path(lines: List<List<ShapePoint>>) = Path().apply {
                lines.forEach { points -> points.forEachIndexed { i, p -> if (i == 0) moveTo(p.at().x, p.at().y) else lineTo(p.at().x, p.at().y) } }
            }
            val walked = path(shape?.walked.orEmpty())
            val ahead = path(shape?.ahead.orEmpty())
            val walkedStyle = Stroke(HomeFollowDimensions.walkedStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val aheadStyle = Stroke(
                HomeFollowDimensions.aheadStroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(HomeFollowDimensions.aheadDash.toPx(), HomeFollowDimensions.aheadGap.toPx())),
            )
            val endSize = Size(HomeFollowDimensions.endSize.toPx(), HomeFollowDimensions.endSize.toPx())
            onDrawBehind {
                if (shape == null) return@onDrawBehind
                drawPath(ahead, line.copy(alpha = HomeFollowDimensions.aheadAlpha), style = aheadStyle)
                drawPath(walked, line, style = walkedStyle)
                val start = shape.start.at()
                drawCircle(background, HomeFollowDimensions.startRadius.toPx(), start)
                drawCircle(line, HomeFollowDimensions.startRadius.toPx(), start, style = Stroke(HomeFollowDimensions.startRing.toPx()))
                val end = shape.end.at()
                drawRoundRect(
                    line, topLeft = end - Offset(endSize.width / 2, endSize.height / 2), size = endSize,
                    cornerRadius = CornerRadius(HomeFollowDimensions.endCorner.toPx()),
                )
                val here = shape.current.at()
                drawCircle(line.copy(alpha = HomeFollowDimensions.hereHaloAlpha), HomeFollowDimensions.hereHaloRadius.toPx(), here)
                drawCircle(line, HomeFollowDimensions.hereRadius.toPx(), here)
                drawCircle(background, HomeFollowDimensions.hereRadius.toPx(), here, style = Stroke(HomeFollowDimensions.hereRing.toPx()))
            }
        },
    )
}

@Composable
private fun MyLogsWidget(logs: List<LogItem>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    MiniWidget(
        title = stringResource(R.string.screen_my_logs),
        count = logs.size,
        unit = pluralStringResource(R.plurals.home_logs_unit, logs.size),
        background = colors.surface,
        onClick = onClick,
        modifier = modifier,
    ) {
        // 최근 로그 사진 석 장을 인화한 사진처럼 겹쳐 놓는다
        val prints = logs.take(PRINT_COUNT).reversed()
        prints.forEachIndexed { i, log ->
            WalkLogPhoto(
                url = log.coverUrl,
                contentDescription = null,
                modifier = Modifier
                    .offset(x = WalkLogTheme.spacing.s16 * i, y = if (i == 1) WalkLogTheme.spacing.s6 else WalkLogTheme.spacing.s2)
                    .rotate(PRINT_TILT[i])
                    .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.print)
                    .background(colors.surface)
                    .padding(WalkLogTheme.spacing.s4)
                    .size(WalkLogTheme.sizes.printWidth, WalkLogTheme.sizes.printHeight),
            )
        }
    }
}

@Composable
private fun ArchiveWidget(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    MiniWidget(
        title = stringResource(R.string.screen_archive),
        count = count,
        unit = stringResource(R.string.home_archive_unit),
        background = colors.mint,
        onClick = onClick,
        modifier = modifier,
    ) {
        repeat(PRINT_COUNT) { i ->
            Box(
                modifier = Modifier
                    .offset(x = WalkLogTheme.spacing.s16 * i, y = if (i == 1) WalkLogTheme.spacing.s8 else WalkLogTheme.spacing.s2)
                    .rotate(-PRINT_TILT[i])
                    .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.chip)
                    .background(colors.surface, WalkLogTheme.shapes.chip)
                    .size(WalkLogTheme.sizes.printWidth + WalkLogTheme.spacing.s8, WalkLogTheme.sizes.printHeight),
            ) {
                if (i == PRINT_COUNT - 1 && count > 0) {
                    // 마지막 엽서에만 우표를 붙인다
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(WalkLogTheme.spacing.s6)
                            .size(WalkLogTheme.sizes.iconSmall, WalkLogTheme.sizes.icon)
                            .background(colors.cobalt, WalkLogTheme.shapes.print),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniWidget(
    title: String,
    count: Int,
    unit: String,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    decoration: @Composable () -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(WalkLogTheme.shapes.widget)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(spacing.s16),
    ) {
        Column {
            Text(title, style = WalkLogTheme.typography.subhead, color = colors.ink)
            Spacer(Modifier.height(spacing.s12))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                Text(count.toString(), style = WalkLogTheme.typography.dotStat, color = colors.ink)
                Text(unit, style = WalkLogTheme.typography.label, color = colors.inkSecondary)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = spacing.s4, bottom = spacing.s4),
        ) { decoration() }
    }
}

/**
 * 내 로그 카드 더미 (프로토타입 home.js mountDeck). 앞 카드를 옆으로 밀면 날아가고 뒤 카드가 한 칸씩 앞으로 오며,
 * 끌지 않고 누르면 로그 상세로 간다. 뒤 카드 둘은 위로 조금씩 고개를 내밀고 서로 반대로 기운다.
 */
@Composable
private fun LogDeck(logs: List<LogItem>, index: Int, onIndexChange: (Int) -> Unit, onOpenLog: (String) -> Unit) {
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val colors = WalkLogTheme.colors
    val density = LocalDensity.current
    val start = if (index in logs.indices) index else 0
    val poses = remember(density, sizes) {
        with(density) { deckPoses(sizes.deckStep.toPx(), sizes.deckIncomingRise.toPx()) }
    }
    val deck = remember(poses) { DeckStack(logs, start, poses) }
    val scope = rememberCoroutineScope()
    val moveSpec = tween<Float>(DECK_MOVE_MS, easing = motion.easeOut)
    val fadeSpec = tween<Float>(DECK_FADE_MS, easing = motion.easeOut)
    val currentLogs by rememberUpdatedState(logs)
    val currentStart by rememberUpdatedState(start)
    val currentOnIndexChange by rememberUpdatedState(onIndexChange)
    val currentOnOpenLog by rememberUpdatedState(onOpenLog)

    LaunchedEffect(deck, logs, start) {
        deck.sync(logs, start) { card, pose -> scope.launch { card.settle(pose, moveSpec, fadeSpec) } }
    }

    fun advance(dir: Float, widthPx: Float) {
        val all = currentLogs
        if (deck.busy || all.size < 2) return
        val front = deck.front() ?: return
        deck.busy = true
        front.leaving = true
        scope.launch { front.x.animateTo(dir * LEAVE_DISTANCE * widthPx, moveSpec) }
        scope.launch { front.rotation.animateTo(dir * LEAVE_TILT, moveSpec) }
        scope.launch { front.alpha.animateTo(0f, moveSpec) }
        deck.cards.filter { !it.leaving }.forEach { card ->
            card.slot -= 1
            scope.launch { card.settle(poses[card.slot], moveSpec, fadeSpec) }
        }
        val next = nextDeckIndex(currentStart, all.size)
        val lastSlot = minOf(DECK_SLOTS, all.size) - 1
        val incoming = deck.newCard(all[(next + lastSlot) % all.size], DECK_INCOMING_SLOT)
        incoming.slot = lastSlot
        scope.launch { incoming.settle(poses[lastSlot], moveSpec, fadeSpec) }
        currentOnIndexChange(next)
        scope.launch {
            delay(DECK_BUSY_MS)
            deck.cards.remove(front)
            deck.busy = false
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.s12),
    ) {
        val widthPx by rememberUpdatedState(constraints.maxWidth.toFloat())
        Box(Modifier.padding(top = sizes.deckStep * 2)) {
            for (card in deck.cards) {
                key(card.uid) {
                    val isFront = card.slot == 0 && !card.leaving
                    Box(
                        modifier = Modifier
                            .zIndex(if (card.leaving) DECK_LEAVING_Z else (DECK_SLOTS - card.slot).toFloat())
                            // 끌기 좌표가 카드와 같이 움직이지 않도록 기울이기 · 옮기기보다 바깥에서 받는다
                            .pointerInput(deck, card.uid) {
                                val slop = sizes.deckDragSlop.toPx()
                                val swipe = sizes.deckSwipeDistance.toPx()
                                val fling = sizes.deckFlingVelocity.toPx() / MILLIS_PER_SECOND
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    if (card.leaving || card.slot != 0 || deck.busy) return@awaitEachGesture
                                    var dx = 0f
                                    var moved = false
                                    while (true) {
                                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                        if (change == null || (!moved && change.isConsumed)) break
                                        if (!change.pressed) {
                                            // 시스템이 터치를 취소하면 이미 소비된 놓기가 온다: 넘기지 않고 제자리로
                                            if (change.isConsumed) break
                                            val release = deckRelease(
                                                moved = moved,
                                                dx = dx,
                                                elapsedMillis = change.uptimeMillis - down.uptimeMillis,
                                                swipeDistance = swipe,
                                                flingSpeed = fling,
                                                canAdvance = currentLogs.size >= 2,
                                            )
                                            when (release) {
                                                DeckRelease.OPEN -> currentOnOpenLog(card.log.id)
                                                DeckRelease.ADVANCE -> advance(if (dx < 0f) -1f else 1f, widthPx)
                                                DeckRelease.SETTLE -> Unit
                                            }
                                            break
                                        }
                                        val delta = change.position - down.position
                                        dx = delta.x
                                        if (!moved && isDeckDragStart(delta.x, delta.y, slop)) {
                                            moved = true
                                        } else if (!moved && abs(delta.y) > viewConfiguration.touchSlop) {
                                            // 세로로 먼저 움직이면 화면 스크롤에 넘긴다 (프로토타입 touch-action: pan-y)
                                            break
                                        }
                                        if (moved) {
                                            change.consume()
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                card.x.snapTo(dx)
                                                card.rotation.snapTo(dx.toDp().value / DRAG_TILT_DIVISOR)
                                            }
                                        }
                                    }
                                    // 제자리로 놓거나 중간에 취소되면 360ms 동안 돌아온다 (넘겼으면 이미 날아가는 중)
                                    if (moved && !card.leaving) {
                                        scope.launch { card.settle(poses[card.slot], moveSpec, fadeSpec) }
                                    }
                                }
                            }
                            .graphicsLayer {
                                translationX = card.x.value
                                translationY = card.y.value
                                rotationZ = card.rotation.value
                                alpha = card.alpha.value
                            }
                            .then(
                                if (isFront) {
                                    Modifier.semantics(mergeDescendants = true) {
                                        role = Role.Button
                                        onClick { currentOnOpenLog(card.log.id); true }
                                    }
                                } else {
                                    Modifier.clearAndSetSemantics {}
                                },
                            ),
                    ) {
                        val log = card.log
                        LogCard(
                            title = log.title,
                            minutes = log.minutes,
                            distanceText = log.distanceText,
                            likeCount = log.likeCount,
                            coverUrl = log.coverUrl,
                            routeSegments = log.routeSegments,
                            isMine = log.isMine,
                            onClick = null,
                            stampAt = log.startedAt,
                            isPrivate = log.isPrivate,
                        )
                        // 뒤 카드는 어둡게 눌러 앞 카드가 돋보이게 한다
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = card.shade.value }
                                .background(colors.ink, WalkLogTheme.shapes.widget),
                        )
                    }
                }
            }
        }
    }
    if (logs.size > 1) {
        DeckDots(count = logs.size, current = start)
    }
}

/** 카드 더미 한 자리의 모양. y 는 px, rotation 은 도. */
private data class DeckPose(val y: Float, val rotation: Float, val alpha: Float, val shade: Float)

// 0 앞 카드, 1 · 2 뒤 카드, 3 다음에 들어올 카드 (프로토타입 .h-card[data-slot])
private fun deckPoses(step: Float, incomingRise: Float) = listOf(
    DeckPose(y = 0f, rotation = 0f, alpha = 1f, shade = 0f),
    DeckPose(y = -step, rotation = -1.8f, alpha = 1f, shade = 0.15f),
    DeckPose(y = -step * 2, rotation = 1.6f, alpha = 1f, shade = 0.3f),
    DeckPose(y = -incomingRise, rotation = 2.4f, alpha = 0f, shade = 0.3f),
)

@Stable
private class DeckCard(val uid: Int, log: LogItem, slot: Int, pose: DeckPose) {
    var log by mutableStateOf(log)
    var slot by mutableIntStateOf(slot)
    var leaving by mutableStateOf(false)
    val x = Animatable(0f)
    val y = Animatable(pose.y)
    val rotation = Animatable(pose.rotation)
    val alpha = Animatable(pose.alpha)
    val shade = Animatable(pose.shade)

    suspend fun settle(pose: DeckPose, move: AnimationSpec<Float>, fade: AnimationSpec<Float>) = coroutineScope {
        launch { x.animateTo(0f, move) }
        launch { y.animateTo(pose.y, move) }
        launch { rotation.animateTo(pose.rotation, move) }
        launch { alpha.animateTo(pose.alpha, fade) }
        launch { shade.animateTo(pose.shade, fade) }
    }
}

/**
 * 화면에 올라간 카드들. 넘길 때 같은 로그가 날아가는 카드와 들어오는 카드로 동시에 있을 수 있어서(로그 2 · 3개)
 * 로그 id 가 아니라 카드마다 따로 붙인 [DeckCard.uid]로 구분한다.
 */
@Stable
private class DeckStack(logs: List<LogItem>, start: Int, private val poses: List<DeckPose>) {
    private var nextUid = 0
    val cards = mutableStateListOf<DeckCard>()
    var busy = false

    init {
        visibleLogs(logs, start).forEachIndexed { slot, log -> newCard(log, slot) }
    }

    fun newCard(log: LogItem, slot: Int): DeckCard = DeckCard(nextUid++, log, slot, poses[slot]).also { cards.add(it) }

    fun front(): DeckCard? = cards.firstOrNull { !it.leaving && it.slot == 0 }

    /** 로그 목록이 바깥에서 바뀌었으면 자리를 다시 맞춘다. 남은 로그 카드는 새 자리로 움직이고, 새로 보일 로그는 그 자리에 바로 놓인다. */
    fun sync(logs: List<LogItem>, start: Int, settle: (DeckCard, DeckPose) -> Unit) {
        val wanted = visibleLogs(logs, start)
        val staying = cards.filter { !it.leaving }
        if (staying.size == wanted.size && staying.all { wanted.getOrNull(it.slot)?.id == it.log.id }) {
            staying.forEach { it.log = wanted[it.slot] }
            return
        }
        val pool = staying.toMutableList()
        cards.removeAll(staying)
        wanted.forEachIndexed { slot, log ->
            val reused = pool.firstOrNull { it.log.id == log.id }
            if (reused == null) {
                newCard(log, slot)
            } else {
                pool.remove(reused)
                reused.log = log
                reused.slot = slot
                cards.add(reused)
                settle(reused, poses[slot])
            }
        }
    }

    private fun visibleLogs(logs: List<LogItem>, start: Int): List<LogItem> =
        if (logs.isEmpty()) emptyList() else List(minOf(DECK_SLOTS, logs.size)) { logs[(start + it) % logs.size] }
}

@Composable
private fun DeckDots(count: Int, current: Int) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    // 많으면 지금 카드 주변 다섯 개만 보여 준다
    val start = (current - 2).coerceIn(0, maxOf(0, count - DOTS_MAX))
    val end = minOf(count, start + DOTS_MAX)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.s12 + spacing.s2),
        horizontalArrangement = Arrangement.spacedBy(spacing.s4, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in start until end) {
            val edge = (i == start && start > 0) || (i == end - 1 && end < count)
            val size by animateDpAsState(
                if (i == current || !edge) WalkLogTheme.sizes.dot else WalkLogTheme.sizes.dotSmall,
                label = "deckDot",
            )
            Box(
                Modifier
                    .size(size)
                    .background(if (i == current) colors.ink else colors.routeDay, WalkLogTheme.shapes.pill),
            )
        }
    }
}

/**
 * 로그가 없을 때의 빈 카드 더미. 첫 로그가 생기면 같은 자리 · 같은 모양으로 [LogDeck]이 이어받도록
 * 카드 비율 · 쌓는 간격 · 기울기를 [LogDeck]과 똑같이 둔다(프로토타입 .h-deck.is-fresh).
 */
@Composable
private fun EmptyDeck() {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val cardShape = WalkLogTheme.shapes.widget
    val slotShape = WalkLogTheme.shapes.deckEmptySlot
    val step = sizes.deckStep
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.s12)
            .padding(top = step * 2),
    ) {
        val poses = with(LocalDensity.current) { deckPoses(step.toPx(), sizes.deckIncomingRise.toPx()) }
        for (slot in DECK_SLOTS - 1 downTo 1) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(LOG_CARD_ASPECT)
                    .graphicsLayer {
                        translationY = poses[slot].y
                        rotationZ = poses[slot].rotation
                    }
                    .background(colors.surface, cardShape)
                    .border(sizes.hairline, colors.hairline, cardShape),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(LOG_CARD_ASPECT)
                .shadow(WalkLogTheme.elevation.float, cardShape)
                .background(colors.surface, cardShape)
                .border(sizes.hairline, colors.hairline, cardShape)
                .padding(spacing.s12),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.background, slotShape)
                    .drawBehind {
                        val dash = sizes.deckEmptyDash.toPx()
                        drawOutline(
                            outline = slotShape.createOutline(size, layoutDirection, this),
                            color = colors.hairline,
                            style = Stroke(
                                width = dash,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash * DASH_ON_RATIO, dash * DASH_OFF_RATIO)),
                            ),
                        )
                    }
                    .padding(horizontal = spacing.s16),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.home_deck_empty),
                    style = WalkLogTheme.typography.label,
                    color = colors.inkTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private const val PRINT_COUNT = 3
private val PRINT_TILT = listOf(-4f, 3f, -2f)
private const val DECK_SLOTS = 3
private const val DECK_INCOMING_SLOT = 3
private const val DECK_LEAVING_Z = 4f
private const val DECK_MOVE_MS = 360
private const val DECK_FADE_MS = 300
// 날아가는 카드(360ms)가 거의 다 빠졌을 때 지우고 다음 입력을 받는다
private const val DECK_BUSY_MS = 340L
private const val DRAG_TILT_DIVISOR = 22f
private const val LEAVE_DISTANCE = 1.3f
private const val LEAVE_TILT = 14f
private const val MILLIS_PER_SECOND = 1_000f
private const val DOTS_MAX = 5
// 브라우저가 그리는 dashed 테두리처럼 선 굵기의 배수로 점선 길이 · 틈을 잡는다
private const val DASH_ON_RATIO = 3f
private const val DASH_OFF_RATIO = 2f

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    WalkLogTheme {
        HomeScreen(HomeUiState.Ready(PreviewMe, PreviewLogs, savedCount = 11), {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenEmptyPreview() {
    WalkLogTheme {
        HomeScreen(HomeUiState.Ready(PreviewMe, emptyList(), savedCount = 0), {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenWalkingPreview() {
    WalkLogTheme {
        HomeScreen(
            HomeUiState.Ready(PreviewMe, PreviewLogs, savedCount = 11, today = HomeToday(recording = true, placeName = "망원동", minutes = 38, photoCount = 3)),
            {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}
