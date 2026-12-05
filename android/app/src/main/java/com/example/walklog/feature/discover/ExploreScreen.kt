package com.example.walklog.feature.discover

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.WalkLogChip
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.launch

// 프로토타입 css/screens-explore.css 의 스크롤 뒤 제목 크기(scale 0.45)
private const val COLLAPSED_TITLE_SCALE = 0.45f

// 카드 key 는 칩 이름이나 "null" 로 시작하므로 이 값과 겹치지 않는다
private const val LOADING_MORE_KEY = "explore:loadingMore"

@Composable
fun ExploreScreen(
    onSearchClick: () -> Unit,
    onLogClick: (logId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ExploreContent(
        state = uiState,
        onSearchClick = onSearchClick,
        onChipClick = viewModel::onChipClick,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore,
        onLogClick = onLogClick,
        modifier = modifier,
    )
}

@Composable
private fun ExploreContent(
    state: ExploreUiState,
    onSearchClick: () -> Unit,
    onChipClick: (ExploreChip) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onLogClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val collapsed by remember { derivedStateOf { listState.canScrollBackward } }
    val bottomSpace = navBarSpace()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background),
    ) {
        ExploreHeader(
            collapsed = collapsed,
            chips = state.chips,
            selectedChip = state.selectedChip,
            onSearchClick = onSearchClick,
            onChipClick = { chip ->
                onChipClick(chip)
                scope.launch { listState.scrollToItem(0) }
            },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (val feed = state.feed) {
                ExploreFeedState.Loading -> {
                    val loadingLabel = stringResource(R.string.explore_loading)
                    CircularProgressIndicator(
                        color = WalkLogTheme.colors.ink,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = bottomSpace)
                            .semantics { contentDescription = loadingLabel },
                    )
                }
                is ExploreFeedState.Failed -> ExploreErrorMessage(
                    error = feed.error,
                    bottomSpace = bottomSpace,
                    onRetry = onRetry,
                )
                is ExploreFeedState.Loaded -> if (feed.cards.isEmpty()) {
                    ExploreMessage(
                        text = stringResource(exploreEmptyMessageFor(state.selectedChip)),
                        bottomSpace = bottomSpace,
                    )
                } else {
                    val nearEnd by remember {
                        derivedStateOf {
                            val info = listState.layoutInfo
                            shouldLoadMore(info.visibleItemsInfo.lastOrNull()?.index ?: -1, info.totalItemsCount)
                        }
                    }
                    // 카드 수도 key 로 둬서, 다음 쪽이 왔는데도 여전히 끝 근처면(목록이 짧을 때) 한 번 더 부른다
                    LaunchedEffect(nearEnd, feed.canLoadMore, feed.cards.size) {
                        if (nearEnd && feed.canLoadMore) onLoadMore()
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = WalkLogTheme.spacing.gutter,
                            end = WalkLogTheme.spacing.gutter,
                            bottom = bottomSpace,
                        ),
                        verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s12),
                    ) {
                        // 칩까지 key 에 넣는다. logId 만 쓰면 칩을 바꿨을 때 목록이 이전 첫 카드를 따라가 새 목록의 중간에서 시작한다
                        items(feed.cards, key = { "${state.selectedChip}:${it.logId}" }) { card ->
                            LogCard(
                                title = card.title,
                                minutes = card.minutes,
                                distanceText = card.distanceText,
                                likeCount = card.likeCount,
                                coverUrl = card.photoUrl,
                                routeSegments = card.routeSegments,
                                isMine = card.isMine,
                                onClick = { onLogClick(card.logId) },
                                authorHandle = card.handle,
                            )
                        }
                        if (feed.loadingMore) {
                            item(key = LOADING_MORE_KEY, contentType = LOADING_MORE_KEY) {
                                LoadingMoreIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingMoreIndicator() {
    val loadingLabel = stringResource(R.string.explore_loading)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = WalkLogTheme.colors.ink,
            modifier = Modifier
                .size(WalkLogTheme.sizes.icon)
                .semantics { contentDescription = loadingLabel },
        )
    }
}

/** 떠 있는 냅바(WalkLogApp)에 마지막 카드가 가리지 않게 비워 둘 높이. PlaceholderScreen 과 같은 계산이다. */
@Composable
private fun navBarSpace(): Dp {
    val sizes = WalkLogTheme.sizes
    val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return systemBar + sizes.navBarItemHeight + sizes.navBarPadding * 2 + sizes.navBarBottom + WalkLogTheme.spacing.s24
}

@Composable
private fun ExploreHeader(
    collapsed: Boolean,
    chips: List<ExploreChip>,
    selectedChip: ExploreChip?,
    onSearchClick: () -> Unit,
    onChipClick: (ExploreChip) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion

    val titleScale by animateFloatAsState(
        targetValue = if (collapsed) COLLAPSED_TITLE_SCALE else 1f,
        animationSpec = tween(motion.duration, easing = motion.easeOut),
        label = "exploreTitleScale",
    )
    val dividerColor by animateColorAsState(
        targetValue = if (collapsed) colors.hairline else colors.background,
        animationSpec = tween(motion.duration, easing = motion.easeOut),
        label = "exploreHeaderDivider",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .padding(top = spacing.s16),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.iconButton)
                .padding(start = spacing.gutter, end = spacing.s16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.screen_explore),
                style = WalkLogTheme.typography.display,
                color = colors.ink,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = titleScale
                        scaleY = titleScale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .semantics { heading() },
            )
            CircleIconButton(
                icon = WalkLogIcons.Search,
                contentDescription = stringResource(R.string.screen_search),
                onClick = onSearchClick,
                style = CircleIconButtonStyle.LINE,
            )
        }
        Spacer(Modifier.height(spacing.s12))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing.s8),
        ) {
            chips.forEach { chip ->
                WalkLogChip(
                    text = stringResource(chip.labelRes),
                    selected = chip == selectedChip,
                    onClick = { onChipClick(chip) },
                    large = true,
                )
            }
        }
        Spacer(Modifier.height(spacing.s16))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.hairline)
                .background(dividerColor),
        )
    }
}

private val PreviewCards = listOf(
    ExploreCardUi("l1", "u1", "망원 골목 한 바퀴", "@mangwon_cat", null, 42, "2.4", 18, listOf(PreviewCardRoute), isMine = false),
    ExploreCardUi("l2", "u2", "단풍 든 성곽길", "@seoul_walker", null, 65, "4.1", 7, listOf(PreviewCardRoute), isMine = true),
)

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun ExploreContentPreview() {
    WalkLogTheme {
        ExploreContent(
            state = ExploreUiState(selectedChip = ExploreChip.AUTUMN, feed = ExploreFeedState.Loaded(PreviewCards)),
            onSearchClick = {},
            onChipClick = {},
            onRetry = {},
            onLoadMore = {},
            onLogClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun ExploreErrorPreview() {
    WalkLogTheme {
        ExploreContent(
            state = ExploreUiState(feed = ExploreFeedState.Failed(ExploreError.NETWORK)),
            onSearchClick = {},
            onChipClick = {},
            onRetry = {},
            onLoadMore = {},
            onLogClick = {},
        )
    }
}
