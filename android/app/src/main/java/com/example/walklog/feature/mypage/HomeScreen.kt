package com.example.walklog.feature.mypage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.User
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.WalkLogAvatar
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.ShapePoint
import com.example.walklog.domain.fitFollowProgressToBox
import com.example.walklog.ui.theme.HomeFollowDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun HomeRoute(
    onOpenProfileEdit: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecord: () -> Unit,
    onOpenMyLogs: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLog: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFollow: (String) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(uiState, onOpenProfileEdit, onOpenSettings, onRecord, onOpenMyLogs, onOpenArchive, onOpenLog, onSignIn, onOpenFollow)
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenProfileEdit: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecord: () -> Unit,
    onOpenMyLogs: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLog: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFollow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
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
                val following = uiState.following
                if (following != null) {
                    FollowingWidget(following) { onOpenFollow(following.courseId) }
                } else {
                    TodayWidget(uiState.user, onRecord)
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
                    LogDeck(uiState.logs, onOpenLog)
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

/** 오늘 위젯. 걷는 중 표시(기록 중인 거리 · 시간)는 로그 남기기 기능이 생기면 이어 붙인다. */
@Composable
private fun TodayWidget(user: User?, onRecord: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(WalkLogTheme.sizes.todayWidgetHeight)
            .clip(WalkLogTheme.shapes.widget)
            .background(colors.tomato)
            .clickable(role = Role.Button, onClick = onRecord)
            .padding(spacing.s16),
    ) {
        Box(
            modifier = Modifier
                .background(colors.ink, WalkLogTheme.shapes.pill)
                .padding(horizontal = spacing.s12, vertical = spacing.s6),
        ) {
            Text(stringResource(R.string.home_today), style = WalkLogTheme.typography.labelBold, color = colors.background)
        }
        Spacer(Modifier.height(spacing.s12))
        Text(
            user?.area?.takeIf { it.isNotBlank() } ?: stringResource(R.string.home_today_title),
            style = WalkLogTheme.typography.title,
            color = colors.ink,
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s2)) {
            Text(stringResource(R.string.home_today_action), style = WalkLogTheme.typography.subhead, color = colors.ink)
            Icon(WalkLogIcons.ChevronRight, contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.iconSmall))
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
        unit = stringResource(R.string.home_logs_unit),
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
 * 내 로그 카드 더미. 앞 카드를 옆으로 밀면 다음 카드가 앞으로 오고, 누르면 로그 상세로 간다.
 * 뒤 카드 둘은 위로 조금씩 고개를 내밀고 서로 반대로 기운다(프로토타입 홈 카드 더미).
 */
@Composable
private fun LogDeck(logs: List<LogItem>, onOpenLog: (String) -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    var index by rememberSaveable { mutableIntStateOf(0) }
    if (index >= logs.size) index = 0
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val density = LocalDensity.current

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.s12),
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val stepPx = with(density) { WalkLogTheme.sizes.deckStep.toPx() }
        Box(Modifier.padding(top = WalkLogTheme.sizes.deckStep * 2)) {
            val visible = minOf(DECK_VISIBLE, logs.size)
            for (slot in visible - 1 downTo 0) {
                val log = logs[(index + slot) % logs.size]
                key(log.id) {
                    val isFront = slot == 0
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationY = -stepPx * slot
                                translationX = if (isFront) dragX.value else 0f
                                rotationZ = if (isFront) dragX.value / DRAG_TILT_DIVISOR else DECK_TILT[slot]
                            }
                            .then(
                                if (isFront && logs.size > 1) {
                                    Modifier.pointerInput(log.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                scope.launch {
                                                    val dx = dragX.value
                                                    if (abs(dx) > widthPx * SWIPE_THRESHOLD) {
                                                        dragX.animateTo(if (dx > 0) widthPx * FLING_OUT else -widthPx * FLING_OUT, tween(DECK_ANIM_MS))
                                                        index = (index + 1) % logs.size
                                                        dragX.snapTo(0f)
                                                    } else {
                                                        dragX.animateTo(0f, tween(DECK_ANIM_MS))
                                                    }
                                                }
                                            },
                                            onDragCancel = { scope.launch { dragX.animateTo(0f) } },
                                        ) { change, amount ->
                                            change.consume()
                                            scope.launch { dragX.snapTo(dragX.value + amount) }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        LogCard(
                            title = log.title,
                            minutes = log.minutes,
                            distanceText = log.distanceText,
                            likeCount = log.likeCount,
                            coverUrl = log.coverUrl,
                            routeSegments = log.routeSegments,
                            isMine = log.isMine,
                            onClick = { if (isFront) onOpenLog(log.id) },
                            stampAt = log.startedAt,
                            isPrivate = log.isPrivate,
                        )
                        if (!isFront) {
                            // 뒤 카드는 어둡게 눌러 앞 카드가 돋보이게 한다
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(colors.scrimWeak.copy(alpha = colors.scrimWeak.alpha * slot), WalkLogTheme.shapes.widget),
                            )
                        }
                    }
                }
            }
        }
    }
    if (logs.size > 1) {
        DeckDots(count = logs.size, current = index)
    }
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

@Composable
private fun EmptyDeck() {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = WalkLogTheme.sizes.deckStep * 2, start = spacing.s12, end = spacing.s12)
            .aspectRatio(EMPTY_DECK_ASPECT)
            .background(colors.surface, WalkLogTheme.shapes.widget)
            .border(WalkLogTheme.sizes.hairline, colors.hairline, WalkLogTheme.shapes.widget)
            .padding(spacing.s12),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.home_deck_empty), style = WalkLogTheme.typography.label, color = colors.inkTertiary)
    }
}

private const val PRINT_COUNT = 3
private val PRINT_TILT = listOf(-4f, 3f, -2f)
private const val DECK_VISIBLE = 3
private val DECK_TILT = listOf(0f, -1.8f, 1.6f)
private const val DRAG_TILT_DIVISOR = 22f
private const val SWIPE_THRESHOLD = 0.25f
private const val FLING_OUT = 1.3f
private const val DECK_ANIM_MS = 320
private const val DOTS_MAX = 5
private const val EMPTY_DECK_ASPECT = 362f / 180f

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    WalkLogTheme {
        HomeScreen(HomeUiState.Ready(PreviewMe, PreviewLogs, savedCount = 11), {}, {}, {}, {}, {}, {}, {}, {})
    }
}
