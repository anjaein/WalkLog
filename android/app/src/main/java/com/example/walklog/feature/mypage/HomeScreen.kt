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
import com.example.walklog.ui.components.InkChip
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.RecordingGlyphLine
import com.example.walklog.ui.components.WalkLogAvatar
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.RecordingDimensions
import com.example.walklog.ui.theme.WalkLogTheme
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
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(uiState, onOpenProfileEdit, onOpenSettings, onOpenMap, onOpenMyLogs, onOpenArchive, onOpenLog, onSignIn)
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
                TodayWidget(uiState.today, onOpenMap)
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
    background: androidx.compose.ui.graphics.Color,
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
        HomeScreen(HomeUiState.Ready(PreviewMe, PreviewLogs, savedCount = 11), {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenWalkingPreview() {
    WalkLogTheme {
        HomeScreen(
            HomeUiState.Ready(PreviewMe, PreviewLogs, savedCount = 11, today = HomeToday(recording = true, placeName = "망원동", minutes = 38, photoCount = 3)),
            {}, {}, {}, {}, {}, {}, {},
        )
    }
}
