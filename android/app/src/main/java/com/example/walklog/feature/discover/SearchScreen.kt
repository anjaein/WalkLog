package com.example.walklog.feature.discover

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

// 검색창이 어느 정도 펴진 뒤에 '취소' · 입력 글자, 그다음 아래 목록이 나타난다
// (프로토타입: 검색창 340ms, '취소'는 120ms 뒤, 목록은 160ms 뒤부터)
private const val CANCEL_FADE_START = 0.35f
private const val BODY_FADE_START = 0.45f

// 결과 없음 그림. 프로토타입 .ex-empty-art 의 180×64 좌표를 그대로 쓰고, 그린 너비에 맞춰 늘린다
private const val ART_VIEWPORT_WIDTH = 180f
private const val ART_VIEWPORT_HEIGHT = 64f
private const val ART_LINE_WIDTH = 3f
private const val ART_DOT_GAP = 9f
private const val ART_FADED_ALPHA = 0.4f
private const val ART_START_X = 14f
private const val ART_START_Y = 53f
private const val ART_START_RADIUS = 6f
private const val ART_START_STROKE = 2.5f
private val ART_ROUTE = floatArrayOf(22f, 50f, 40f, 43f, 58f, 35f, 80f, 39f, 96f, 41f, 110f, 31f, 126f, 20f)
private val ART_ROUTE_FADED = floatArrayOf(136f, 14f, 152f, 9f, 170f, 11f)

// 길이 0 인 선분에 둥근 끝을 붙여 점선을 점으로 찍는다(프로토타입 stroke-dasharray "0 9")
private const val ART_DOT_LENGTH = 0f

@Composable
fun SearchScreen(
    onClose: () -> Unit,
    onLogClick: (logId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val submittedQuery by viewModel.submittedQuery.collectAsStateWithLifecycle()
    SearchLayout(
        query = viewModel.query,
        submittedQuery = submittedQuery,
        state = uiState,
        onQueryChange = viewModel::onQueryChange,
        onClear = viewModel::onClear,
        onSubmit = viewModel::onSubmit,
        onRecentClick = viewModel::onRecentClick,
        onRemoveRecent = viewModel::onRemoveRecent,
        onRetry = viewModel::retry,
        onResultClick = { logId ->
            viewModel.onResultOpen()
            onLogClick(logId)
        },
        onClose = onClose,
        modifier = modifier,
    )
}

/**
 * 탐색 헤더의 검색 버튼(48 원)과 같은 자리에서 검색창이 왼쪽으로 펴지며 열린다.
 * 화면 전환 애니메이션은 WalkLogNavHost 에서 끄고, 여는 · 닫는 움직임은 이 화면이 직접 그린다.
 * 닫을 때는 거꾸로 원까지 접힌 뒤 onClose 를 부른다.
 */
@Composable
private fun SearchLayout(
    query: TextFieldValue,
    submittedQuery: String,
    state: SearchUiState,
    onQueryChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Boolean,
    onRecentClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onRetry: () -> Unit,
    onResultClick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    startOpen: Boolean = false,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    // 로그 상세에 갔다가 돌아왔을 때나 화면을 돌렸을 때는 다시 펴지 않는다.
    // 펴는 도중에 떠나도 그렇도록 움직임을 시작할 때 바로 남긴다
    var opened by rememberSaveable { mutableStateOf(startOpen) }
    // 닫는 도중에 화면을 돌려도 닫기를 마저 하도록 남긴다
    var closing by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (opened) 1f else 0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnClose by rememberUpdatedState(onClose)

    LaunchedEffect(closing) {
        if (closing) {
            focusManager.clearFocus(force = true)
            progress.animateTo(0f, tween(motion.duration, easing = motion.easeOut))
            // 화면을 돌린 직후처럼 아직 맨 앞 화면이 아니면, 맨 앞이 된 뒤에 닫는다
            lifecycle.withResumed {}
            currentOnClose()
        } else if (!opened) {
            opened = true
            focusRequester.requestFocus()
            progress.animateTo(1f, tween(motion.durationSlow, easing = motion.easeOut))
        }
    }

    val close: () -> Unit = { closing = true }
    // 닫는 동안에도 뒤로 가기를 여기서 받아야, 두 번째 뒤로 가기가 탐색 화면까지 닫지 않는다(close 는 한 번만 돈다)
    BackHandler(onBack = close)

    // imePadding 이 이미 내비게이션 바 높이를 품고 있어서, 키보드가 덮은 만큼은 빼고 더한다
    val bottomSpace = WindowInsets.navigationBars.exclude(WindowInsets.ime).asPaddingValues().calculateBottomPadding() + spacing.s24
    val resultsListState = rememberLazyListState()
    var listedText by rememberSaveable { mutableStateOf(submittedQuery) }
    // 검색어가 바뀌면 결과를 맨 위부터 보여 준다. 로그 상세에서 돌아왔을 때는 보던 자리를 지킨다
    LaunchedEffect(submittedQuery) {
        if (submittedQuery != listedText) {
            listedText = submittedQuery
            resultsListState.requestScrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            // 다 접히면 바탕도 투명해져서, 밑에서 다시 나타나는 탐색 화면과 버튼 원 하나만 겹친다
            .drawBehind { drawRect(colors.background, alpha = progress.value) },
    ) {
        SearchBar(
            query = query,
            onQueryChange = onQueryChange,
            onClear = {
                if (!closing) {
                    onClear()
                    focusRequester.requestFocus()
                }
            },
            onSubmit = {
                if (!closing) {
                    if (onSubmit()) {
                        focusManager.clearFocus()
                    } else {
                        // 빈 검색창에서 돋보기를 누르면 입력하라는 뜻으로 받아 키보드를 띄운다
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                }
            },
            onCancel = close,
            focusRequester = focusRequester,
            progress = { progress.value },
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = spacing.s16, start = spacing.gutter, end = spacing.s16),
        )
        Spacer(Modifier.height(spacing.s12))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .graphicsLayer { alpha = fadeAfter(progress.value, BODY_FADE_START) },
        ) {
            when (val content = state.content) {
                SearchContent.Starting -> Unit
                is SearchContent.Recent -> RecentSearches(
                    queries = content.queries,
                    onPick = { recent ->
                        if (!closing) {
                            // 포커스를 먼저 놓는다. 놓는 순간 입력창이 조합 중이던 옛 글자를 확정해 보내므로, 새 검색어를 그 뒤에 넣어야 덮이지 않는다
                            focusManager.clearFocus()
                            onRecentClick(recent)
                        }
                    },
                    onRemove = { recent -> if (!closing) onRemoveRecent(recent) },
                )
                SearchContent.Loading -> {
                    val loadingLabel = stringResource(R.string.explore_loading)
                    CircularProgressIndicator(
                        color = colors.ink,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = bottomSpace)
                            .semantics { contentDescription = loadingLabel },
                    )
                }
                is SearchContent.Failed -> ExploreErrorMessage(
                    error = content.error,
                    bottomSpace = bottomSpace,
                    onRetry = { if (!closing) onRetry() },
                )
                is SearchContent.Results -> if (content.cards.isEmpty()) {
                    NoResults(
                        query = content.query,
                        bottomSpace = bottomSpace,
                        onClear = {
                            if (!closing) {
                                onClear()
                                focusRequester.requestFocus()
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = resultsListState,
                        contentPadding = PaddingValues(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            bottom = bottomSpace,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.s12),
                    ) {
                        item(key = RESULT_COUNT_KEY) { ResultCount(count = content.cards.size) }
                        items(content.cards, key = { it.logId }) { card ->
                            LogCard(
                                title = card.title,
                                minutes = card.minutes,
                                distanceText = card.distanceText,
                                likeCount = card.likeCount,
                                coverUrl = card.photoUrl,
                                routeSegments = card.routeSegments,
                                isMine = card.isMine,
                                onClick = { if (!closing) onResultClick(card.logId) },
                                authorHandle = card.handle,
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val RESULT_COUNT_KEY = "result-count"

private fun fadeAfter(progress: Float, start: Float): Float = ((progress - start) / (1f - start)).coerceIn(0f, 1f)

/**
 * 검색창 + '취소'. 검색창은 progress 0 에서 오른쪽 끝 48 원만 보이고, '취소' 자리만큼 오른쪽으로 밀려
 * 탐색 헤더의 검색 버튼과 겹친다. progress 1 이면 다 펴진 검색창이다.
 * 두 칸 크기는 매 프레임 그대로이고, 움직임은 그리기 단계(레이어)에서만 바꾼다.
 */
@Composable
private fun SearchBar(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    focusRequester: FocusRequester,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    Layout(
        content = {
            SearchField(
                value = query,
                onValueChange = onQueryChange,
                onClear = onClear,
                onSubmit = onSubmit,
                focusRequester = focusRequester,
                progress = progress,
            )
            CancelButton(onClick = onCancel)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.iconButton),
    ) { measurables, constraints ->
        val height = constraints.maxHeight
        val gap = spacing.s4.roundToPx()
        val circle = sizes.iconButton.toPx()
        val cancel = measurables[1].measure(Constraints(maxWidth = constraints.maxWidth, minHeight = height, maxHeight = height))
        val fieldWidth = (constraints.maxWidth - cancel.width - gap).coerceAtLeast(0)
        val field = measurables[0].measure(Constraints.fixed(fieldWidth, height))
        val travel = (cancel.width + gap).toFloat()

        layout(constraints.maxWidth, height) {
            field.placeWithLayer(0, 0) {
                val p = progress()
                translationX = travel * (1f - p)
                shape = StartInsetPillShape(collapsedInset(size.width, circle, p))
                clip = true
            }
            cancel.placeWithLayer(fieldWidth + gap, 0) { alpha = fadeAfter(progress(), CANCEL_FADE_START) }
        }
    }
}

/** 검색창 왼쪽에서 가릴 너비. 다 접히면(progress 0) 오른쪽 끝 원 하나만 남는다. */
private fun collapsedInset(width: Float, circle: Float, progress: Float): Float =
    (width - circle).coerceAtLeast(0f) * (1f - progress)

private class StartInsetPillShape(private val insetStart: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(
            RoundRect(
                left = insetStart,
                top = 0f,
                right = size.width,
                bottom = size.height,
                cornerRadius = CornerRadius(size.height / 2),
            ),
        )
}

@Composable
private fun SearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    progress: () -> Float,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .drawWithContent {
                drawContent()
                val inset = collapsedInset(size.width, sizes.iconButton.toPx(), progress())
                val stroke = sizes.hairline.toPx()
                // 원일 때도 탐색 헤더의 검색 버튼(CircleIconButtonStyle.LINE)처럼 얇은 테두리를 두른다
                drawRoundRect(
                    color = colors.hairline,
                    topLeft = Offset(inset + stroke / 2, stroke / 2),
                    size = Size(size.width - inset - stroke, size.height - stroke),
                    cornerRadius = CornerRadius((size.height - stroke) / 2),
                    style = Stroke(stroke),
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 돋보기 자리. 돋보기는 아래에서 검색창 왼쪽 끝을 따라 움직이도록 따로 그린다
            Spacer(Modifier.width(sizes.icon + spacing.s8))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .graphicsLayer { alpha = fadeAfter(progress(), CANCEL_FADE_START) },
                textStyle = typography.body.copy(color = colors.ink),
                singleLine = true,
                cursorBrush = SolidColor(colors.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_field_hint),
                                style = typography.body,
                                color = colors.inkTertiary,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (value.text.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(sizes.iconButton)
                        .graphicsLayer { alpha = fadeAfter(progress(), CANCEL_FADE_START) }
                        .clip(WalkLogTheme.shapes.pill)
                        .clickable(role = Role.Button, onClick = onClear),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = WalkLogIcons.ClearFilled,
                        contentDescription = stringResource(R.string.search_clear),
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(sizes.iconSmall),
                    )
                }
            } else {
                Spacer(Modifier.width(spacing.s12))
            }
        }
        // 누르는 칸 48 의 가운데가 예전 돋보기 자리(왼쪽 여백 12 + 아이콘 24 의 가운데)와 같아서 모양은 그대로다
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .layout { measurable, constraints ->
                    val fieldWidth = constraints.maxWidth.toFloat()
                    val circle = sizes.iconButton.toPx()
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.placeWithLayer(0, 0) { translationX = collapsedInset(fieldWidth, circle, progress()) }
                    }
                }
                .size(sizes.iconButton)
                .clip(WalkLogTheme.shapes.pill)
                .clickable(role = Role.Button, onClick = onSubmit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = WalkLogIcons.Search,
                contentDescription = stringResource(R.string.search_submit),
                tint = colors.ink,
                modifier = Modifier.size(sizes.icon),
            )
        }
    }
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(WalkLogTheme.shapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = WalkLogTheme.spacing.s12),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.search_cancel),
            style = WalkLogTheme.typography.bodyBold,
            color = WalkLogTheme.colors.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentSearches(
    queries: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val typography = WalkLogTheme.typography

    if (queries.isEmpty()) {
        Text(
            text = stringResource(R.string.search_recent_empty),
            style = typography.label,
            color = colors.inkTertiary,
            modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.s16),
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.gutter),
    ) {
        queries.forEach { recent ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(sizes.iconButton)
                        .clickable(role = Role.Button) { onPick(recent) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                ) {
                    Icon(
                        imageVector = WalkLogIcons.History,
                        contentDescription = null,
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(sizes.iconSmall),
                    )
                    Text(
                        text = recent,
                        style = typography.body,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 누르는 칸은 48 로 두고, X 는 화면 여백 쪽으로 붙인다 (프로토타입 margin-right: -14px)
                Box(
                    modifier = Modifier
                        .offset(x = spacing.s12)
                        .size(sizes.iconButton)
                        .clip(WalkLogTheme.shapes.pill)
                        .clickable(role = Role.Button) { onRemove(recent) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = WalkLogIcons.Close,
                        contentDescription = stringResource(R.string.search_recent_remove, recent),
                        tint = colors.inkTertiary,
                        modifier = Modifier.size(sizes.iconSmall),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultCount(count: Int) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography

    Row(
        modifier = Modifier.padding(top = spacing.s4),
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
    ) {
        // 영어는 "1 log" / "12 logs" 처럼 숫자 자리가 언어마다 달라서, 문구 하나로 받고 숫자에만 숫자 글꼴을 입힌다
        val label = pluralStringResource(R.plurals.search_count, count, count)
        val number = count.toString()
        val numberStart = label.indexOf(number)
        val numberStyle = typography.numberMeta.toSpanStyle()
        val text = remember(label, numberStyle) {
            buildAnnotatedString {
                append(label)
                if (numberStart >= 0) addStyle(numberStyle, numberStart, numberStart + number.length)
            }
        }
        Text(text, style = typography.label, color = colors.inkTertiary, modifier = Modifier.alignByBaseline())
        Text(stringResource(R.string.meta_separator), style = typography.label, color = colors.inkTertiary, modifier = Modifier.alignByBaseline())
        Text(stringResource(R.string.search_sort_recent), style = typography.label, color = colors.inkTertiary, modifier = Modifier.alignByBaseline())
    }
}

@Composable
private fun NoResults(
    query: String,
    bottomSpace: Dp,
    onClear: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = spacing.gutter)
            .padding(bottom = bottomSpace),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyCourseArt(
            modifier = Modifier
                .width(WalkLogTheme.sizes.emptyArtWidth)
                .aspectRatio(ART_VIEWPORT_WIDTH / ART_VIEWPORT_HEIGHT),
        )
        Spacer(Modifier.height(spacing.s24))
        Text(
            text = stringResource(R.string.search_empty_title, query),
            style = typography.subhead,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.s6))
        Text(
            text = stringResource(R.string.search_empty_hint),
            style = typography.label,
            color = colors.inkTertiary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.s24))
        PillButton(
            text = stringResource(R.string.search_clear),
            onClick = onClear,
            size = PillSize.SMALL,
            style = PillStyle.LINE,
        )
    }
}

/** 출발점에서 점선으로 이어지다 끊긴 코스. 찾는 길이 없다는 뜻의 장식이라 읽어 주지 않는다. */
@Composable
private fun EmptyCourseArt(modifier: Modifier = Modifier) {
    val line = WalkLogTheme.colors.inkTertiary
    val fill = WalkLogTheme.colors.background

    Canvas(modifier = modifier) {
        val scale = size.width / ART_VIEWPORT_WIDTH
        val dotted = Stroke(
            width = ART_LINE_WIDTH * scale,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(ART_DOT_LENGTH, ART_DOT_GAP * scale)),
        )
        drawPath(polyline(ART_ROUTE, scale), color = line, style = dotted)
        drawPath(polyline(ART_ROUTE_FADED, scale), color = line, alpha = ART_FADED_ALPHA, style = dotted)
        val start = Offset(ART_START_X * scale, ART_START_Y * scale)
        drawCircle(color = fill, radius = ART_START_RADIUS * scale, center = start)
        drawCircle(color = line, radius = ART_START_RADIUS * scale, center = start, style = Stroke(ART_START_STROKE * scale))
    }
}

private fun polyline(points: FloatArray, scale: Float): Path = Path().apply {
    moveTo(points[0] * scale, points[1] * scale)
    for (i in 2 until points.size step 2) lineTo(points[i] * scale, points[i + 1] * scale)
}

private val PreviewResults = listOf(
    ExploreCardUi("l1", "u1", "망원시장 지나 강까지", "@mangwon_cat", null, 42, "2.4", 128, listOf(PreviewCardRoute), isMine = false),
    ExploreCardUi("l2", "u2", "망원 한강 해질녘", "@riverside.j", null, 35, "1.8", 64, listOf(PreviewCardRoute), isMine = false),
)

@Composable
private fun SearchPreview(query: String, content: SearchContent) {
    WalkLogTheme {
        SearchLayout(
            query = TextFieldValue(query),
            submittedQuery = query,
            state = SearchUiState(content),
            onQueryChange = {},
            onClear = {},
            onSubmit = { false },
            onRecentClick = {},
            onRemoveRecent = {},
            onRetry = {},
            onResultClick = {},
            onClose = {},
            startOpen = true,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun SearchRecentPreview() {
    SearchPreview("", SearchContent.Recent(listOf("망원 한강", "연남동", "단풍")))
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun SearchResultsPreview() {
    SearchPreview("망원", SearchContent.Results("망원", PreviewResults))
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun SearchEmptyPreview() {
    SearchPreview("망원 벚꽃길", SearchContent.Results("망원 벚꽃길", emptyList()))
}
