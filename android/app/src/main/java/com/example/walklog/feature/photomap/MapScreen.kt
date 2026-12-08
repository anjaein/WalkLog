package com.example.walklog.feature.photomap

import androidx.compose.foundation.background
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.photoFor
import com.example.walklog.domain.SharedCourse
import com.example.walklog.feature.record.RecordPanel
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.rememberStopRecordingConfirm
import com.example.walklog.feature.record.rememberTodayLogSource
import com.example.walklog.ui.components.*
import com.example.walklog.feature.discover.detail.sheetSettleTarget
import com.example.walklog.ui.components.SheetHandle
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
internal fun MapScreen(
    viewModel: MapViewModel,
    showMap: Boolean,
    fixedLog: Boolean,
    onBack: (() -> Unit)?,
    onToggleMap: (Boolean) -> Unit,
    onOpenTodayLog: () -> Unit,
    onFollow: (String) -> Unit,
    onViewLog: (MapCourse) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val groups = MapCourseGroup.entries.filter { state.groups[it].orEmpty().isNotEmpty() ||
        (state.signedIn && it != MapCourseGroup.PUBLIC) }.sortedBy { it != MapCourseGroup.SAVED }
    val candidates = groups.flatMap { group -> state.groups[group].orEmpty().map { group to it } }
    val groupItems = state.groups[selection.group].orEmpty()
    val selected = if (fixedLog) state.selectedCourse else {
        groupItems.find { it.log.id == selection.logId } ?: groupItems.firstOrNull()
            ?: candidates.firstOrNull()?.second
    }
    val candidateGroup = if (selected in groupItems) selection.group
        else candidates.find { it.second == selected }?.first ?: selection.group
    val index = candidates.indexOfFirst { it.first == candidateGroup && it.second == selected }
    var activePin by rememberSaveable(selected?.log?.id) { mutableStateOf<Int?>(null) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    val locate = rememberLocationPermissionRequest(
        precise = false, onGranted = viewModel::locate, onDenied = { viewModel.locationDenied() },
    )
    val confirmStop = rememberStopRecordingConfirm(recording.stopOutcome, viewModel::stopRecording)
    val onTodayAction: () -> Unit = {
        when (recording.action) {
            RecordingAction.STOP -> confirmStop()
            RecordingAction.TODAY_LOG -> onOpenTodayLog()
        }
    }
    val error = when {
        state.loadFailed -> R.string.walk_course_load_failed
        selected == null && !state.loading -> R.string.walk_course_empty
        else -> null
    }
    // 기록 중 지도는 기록할 때만 그려서, 그 안에 두면 프로세스가 다시 살아난 뒤 다음 기록에서 예전 판이 혼자 열린다
    var placePanel by rememberSaveable { mutableStateOf(RecordPanel.NONE) }
    var placeTime by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(recording.recording) {
        if (!recording.recording) {
            placePanel = RecordPanel.NONE
            placeTime = null
        }
    }
    if (recording.recording && !fixedLog) {
        MapRecordingScreen(
            recording, confirmStop, viewModel::addRecordedPhotos, viewModel::addPlacedPhotos, viewModel::removeRecordedPhoto,
            viewModel::moveRecordedPhotos, placePanel, { placePanel = it }, placeTime, { placeTime = it },
        )
        return
    }
    if (!showMap) {
        MapDialScreen(
            state, candidates, index, error, onToggleMap, viewModel::selectCourse, viewModel::retry,
            onOpenTodayLog, onFollow,
        )
        return
    }

    Box(Modifier.fillMaxSize().background(colors.mapLand)) {
        val photoPins = selected?.let { rememberCoursePins(it.course, it.log, activePin) }.orEmpty()
        WalkRouteMap(
            selected?.course?.routeSegments.orEmpty(),
            // 시트를 여닫아도 지도가 뚝 움직이지 않게 접힌 시트 기준으로 고정한다(프로토타입도 지도는 그대로 둔다)
            Modifier.fillMaxSize().padding(bottom = WalkMapDimensions.collapsedSheetSpace),
            pins = photoPins, position = location.position, focusPosition = location.position,
            topInset = WalkMapDimensions.overlayTopInset,
            bottomInset = WalkMapDimensions.collapsedRouteInset,
            rounded = false, showEmpty = false, onPinClick = { activePin = it; expanded = true },
            look = WalkMapLook.FOLLOW,
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = spacing.gutter).padding(top = spacing.s12),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (onBack != null) CircleIconButton(WalkLogIcons.Back, stringResource(R.string.action_back), onBack, style = CircleIconButtonStyle.LINE)
            else Spacer(Modifier.size(WalkLogTheme.sizes.iconButton))
            MapViewToggle(true) { if (!fixedLog || it) onToggleMap(it) else onBack?.invoke() }
        }
        CollapsibleMapSheet(
            expanded, { expanded = it }, R.string.walk_map_sheet_label, Modifier.align(Alignment.BottomCenter),
            head = {
                MapTodayRow(
                    if (recording.walkedToday) todaySummary(recording) else stringResource(R.string.walk_map_today_empty),
                    empty = !recording.walkedToday,
                ) {
                    TodayLogPill(recording.action, onTodayAction)
                }
            },
        ) {
            val pinPhotos = selected?.course?.pins?.getOrNull(activePin ?: -1)?.photos.orEmpty()
            Column(Modifier.padding(top = spacing.s12), verticalArrangement = Arrangement.spacedBy(spacing.s12)) {
                if (pinPhotos.isNotEmpty()) {
                    LazyRow(contentPadding = PaddingValues(horizontal = spacing.gutter), horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
                        items(pinPhotos) { photo ->
                            selected?.log?.photoFor(photo)?.let { logPhoto ->
                                Column(Modifier.width(WalkMapDimensions.pinCardWidth)) {
                                    WalkLogPhoto(logPhoto.url, photo.title.orEmpty(),
                                        Modifier.fillMaxWidth().height(WalkMapDimensions.pinCardPhotoHeight).clip(WalkLogTheme.shapes.card))
                                    photo.title?.let { Text(it, style = type.labelBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    photo.description?.let { Text(it, style = type.caption, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                } else if (selected != null) {
                    val cards = if (fixedLog) listOf(candidateGroup to selected)
                        else (listOf(candidateGroup to selected) + candidates.filterNot { it.second.log.id == selected.log.id })
                    LazyRow(contentPadding = PaddingValues(horizontal = spacing.gutter), horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                        items(cards) { (group, item) ->
                            Column(
                                Modifier.width(WalkMapDimensions.courseCardWidth).clip(WalkLogTheme.shapes.modal).background(colors.background).padding(spacing.s12),
                                verticalArrangement = Arrangement.spacedBy(spacing.s12),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        if (fixedLog || item.log.id == selected.log.id) onViewLog(item)
                                        else viewModel.selectCourse(group, item.log.id)
                                    }, verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.s12),
                                ) {
                                    item.log.photos.firstOrNull()?.let {
                                        WalkLogPhoto(it.url, null, Modifier.size(WalkLogTheme.sizes.pillLarge).clip(WalkLogTheme.shapes.card))
                                    }
                                    Column {
                                        Text(item.log.title, style = type.subhead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.metadata(), style = type.caption, color = colors.inkSecondary)
                                    }
                                }
                                DirectionButton(stringResource(R.string.link_follow), { onFollow(item.log.id) },
                                    Modifier.fillMaxWidth(), size = PillSize.MEDIUM)
                            }
                        }
                    }
                }
                if (state.loading) CircularProgressIndicator(Modifier.padding(horizontal = spacing.gutter))
                error?.let { Text(stringResource(it), Modifier.padding(horizontal = spacing.gutter), style = type.label) }
                if (state.loadFailed) PillButton(stringResource(R.string.walk_retry), viewModel::retry)
                location.message?.let { Text(stringResource(it), Modifier.padding(horizontal = spacing.gutter), style = type.caption) }
            }
        }
        if (!fixedLog) {
            Box(
                Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = spacing.gutter, top = spacing.s12)
                    .size(WalkLogTheme.sizes.iconButton).clip(WalkLogTheme.shapes.pill).background(colors.surface)
                    .clickable(onClick = locate),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.walk_course_direction), stringResource(R.string.walk_map_my_location),
                    Modifier.size(WalkLogTheme.sizes.iconSmall), tint = colors.ink)
            }
        }
    }
}

/** 시트 첫 줄: 오늘 걸은 요약과 오른쪽 알약. [empty]면 요약 대신 '아직 걸은 기록이 없어요'를 조금 크게 쓴다 (.mp-today-sub t-label). */
@Composable
internal fun MapTodayRow(summary: String, empty: Boolean = false, action: @Composable () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(spacing.s12), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s6)) {
            Text(stringResource(R.string.walk_map_today), style = type.subhead, color = colors.ink)
            if (empty) Text(summary, style = type.label, color = colors.inkSecondary)
            else Text(summary.withStyledNumbers(type.numberMeta.toSpanStyle().copy(color = colors.ink)),
                style = type.caption, color = colors.inkSecondary)
        }
        action()
    }
}

@Composable
internal fun TodayLogPill(action: RecordingAction, onClick: () -> Unit) {
    val todayLog = rememberTodayLogSource()
    when (action) {
        RecordingAction.STOP -> PillButton(stringResource(R.string.walk_record_stop), onClick, size = PillSize.SMALL, style = PillStyle.INK)
        RecordingAction.TODAY_LOG -> PillButton(stringResource(R.string.walk_map_today_log), { todayLog.mark(); onClick() }, todayLog.modifier, size = PillSize.SMALL,
            style = PillStyle.TOMATO, trailingIcon = WalkLogIcons.ChevronRight, iconSize = WalkLogTheme.sizes.iconXSmall,
            iconGap = WalkLogTheme.spacing.s2, endPadding = WalkLogTheme.spacing.s12)
    }
}

@Composable
private fun MapCourse.metadata(): String {
    val summary = stringResource(R.string.walk_course_summary, course.distanceMeters / 1000, log.minutes)
    return listOf(log.place, summary).filter(String::isNotBlank).joinToString(" · ")
}

@Composable
internal fun MapViewToggle(map: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = WalkLogTheme.colors
    val shape = WalkLogTheme.shapes.pill
    Row(
        Modifier.shadow(if (map) WalkLogTheme.elevation.float else Dp.Hairline, shape)
            .clip(shape).background(if (map) colors.ink else colors.background).padding(WalkLogTheme.spacing.s4),
    ) {
        listOf(false, true).forEach { showMap ->
            val selected = showMap == map
            val icon = when {
                map && showMap -> R.drawable.walk_view_map_on
                map -> R.drawable.walk_view_cards_off
                showMap -> R.drawable.walk_view_map_off
                else -> R.drawable.walk_view_cards_on
            }
            Box(
                Modifier.size(WalkMapDimensions.toggleItemWidth, WalkMapDimensions.toggleItemHeight).clip(shape)
                    .background(if (selected) { if (map) colors.background else colors.mapBackground } else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { onToggle(showMap) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), stringResource(if (showMap) R.string.walk_map_all else R.string.walk_map_cards),
                    Modifier.size(WalkLogTheme.sizes.iconSmall), tint = if (map == selected) colors.ink else colors.onDark)
            }
        }
    }
}

@Composable
internal fun MapBottomSheet(
    modifier: Modifier = Modifier,
    onHandle: (() -> Unit)? = null,
    onHandleDragStart: (() -> Unit)? = null,
    onHandleDrag: ((delta: Float) -> Unit)? = null,
    onHandleDragEnd: ((velocity: Float) -> Unit)? = null,
    @StringRes handleLabel: Int = R.string.walk_map_toggle_sheet,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val latestDrag by rememberUpdatedState(onHandleDrag)
    val dragState = rememberDraggableState { latestDrag?.invoke(it) }
    Column(
        modifier.fillMaxWidth()
            .then(
                if (onHandleDrag == null) Modifier else Modifier.draggable(
                    dragState, Orientation.Vertical,
                    onDragStarted = { onHandleDragStart?.invoke() },
                    onDragStopped = { velocity -> onHandleDragEnd?.invoke(velocity) },
                ),
            )
            .shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
            .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
            .navigationBarsPadding().padding(bottom = mapNavClearance()),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(
            Modifier.fillMaxWidth().height(spacing.s20).then(
                if (onHandle == null) Modifier else Modifier.clickable(
                    interactionSource = null, indication = null,
                    onClickLabel = stringResource(handleLabel), onClick = onHandle,
                ),
            ),
            contentAlignment = Alignment.TopCenter,
        ) {
            SheetHandle(Modifier.padding(top = WalkMapDimensions.sheetHandleTop))
        }
        content()
    }
}

/**
 * 시트를 끌다 놓았을 때 펼칠지. 로그 상세 시트와 같은 규칙([sheetSettleTarget])을 쓰려고, 내려간 거리(접힘 = [moreHeight])를
 * 올라온 거리(펼침 = dock)로 뒤집어 넘긴다. 끝까지 간 채 놓으면 그 끝 쪽으로 정한다.
 */
internal fun sheetOpensAfterDrag(
    startDrop: Float,
    drop: Float,
    moreHeight: Int,
    velocity: Float,
    flingThreshold: Float,
    moveThreshold: Float,
): Boolean {
    val dock = moreHeight.toFloat()
    val target = sheetSettleTarget(dock - startDrop, dock - drop, dock, velocity, flingThreshold, moveThreshold)
    return (target ?: (dock - drop)) >= dock / 2f
}

/** 아래 칸은 시트가 내려간 만큼 흐려져서, 끄는 동안에도 손가락을 따라 함께 보였다 사라진다 */
internal fun sheetMoreAlpha(drop: Float, moreHeight: Int, expanded: Boolean): Float =
    if (moreHeight > 0) (1f - drop / moreHeight).coerceIn(0f, 1f) else if (expanded) 1f else 0f

/**
 * 접히는 지도 시트(프로토타입 bindSheet · .mp-sheet.is-low). 내용을 빼지 않고 아래 칸([more]) 높이만큼 시트를 내리고,
 * 아래 칸은 흐리게 감춘 뒤 누르기 · 화면 읽기를 막는다. 핸들은 눌러서 여닫고, 시트 어디든 끄는 동안은 손가락을 따라오다 놓으면 튕긴 쪽(느리면 가까운 쪽)으로 붙는다.
 * [onPeekHeight]는 접혔을 때 보이는 높이(px)다. 지도는 이 높이를 피해 코스를 놓아서, 여닫을 때 지도가 뚝 움직이지 않는다.
 */
@Composable
internal fun CollapsibleMapSheet(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    @StringRes handleLabel: Int = R.string.walk_map_toggle_sheet,
    ready: Boolean = true,
    onPeekHeight: (Int) -> Unit = {},
    head: @Composable ColumnScope.() -> Unit,
    more: @Composable ColumnScope.() -> Unit,
) {
    val motion = WalkLogTheme.motion
    var sheetHeight by remember { mutableIntStateOf(0) }
    var moreHeight by remember { mutableIntStateOf(-1) }
    val drop = remember { Animatable(0f) }
    // 처음에는 접힌 자리에 바로 놓고, 그 뒤 여닫을 때만 움직인다. 자리를 잡기 전에는 시트를 숨긴다
    var placed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var lastExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded, moreHeight, ready) {
        if (moreHeight < 0 || !ready) return@LaunchedEffect
        val target = if (expanded) 0f else moreHeight.toFloat()
        // 접힌 채 아래 칸 내용만 바뀌면 위 줄이 움직이지 않게 바로 옮긴다.
        // 다만 움직이는 도중에 아래 칸 높이가 바뀌면(핀을 눌러 펼치며 사진 줄로 바뀔 때) 끊지 않고 이어서 움직인다
        if (placed && (lastExpanded != expanded || drop.value != drop.targetValue)) {
            lastExpanded = expanded
            drop.animateTo(target, tween(motion.sheetSettle, easing = motion.sheetSettleEasing))
            dragging = false
        } else {
            lastExpanded = expanded
            drop.snapTo(target)
            placed = true
        }
    }
    val latestPeek by rememberUpdatedState(onPeekHeight)
    LaunchedEffect(sheetHeight, moreHeight) {
        if (moreHeight >= 0) latestPeek((sheetHeight - moreHeight).coerceAtLeast(0))
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val flingPx = with(density) { WalkLogTheme.sizes.logSheetFlingVelocity.toPx() }
    val movePx = with(density) { WalkLogTheme.sizes.logRevealScroll.toPx() }
    var dragStart by remember { mutableFloatStateOf(0f) }
    // 끄는 위치는 snapTo 가 늦게 반영돼도 놓는 순간 판정에 빠지지 않게 따로 들고 있는다
    var dragPos by remember { mutableFloatStateOf(0f) }
    val sheetLabel = stringResource(label)
    MapBottomSheet(
        modifier
            .offset { IntOffset(0, drop.value.roundToInt()) }
            .graphicsLayer { alpha = if (placed) 1f else 0f }
            .onSizeChanged { sheetHeight = it.height }
            .semantics { paneTitle = sheetLabel },
        onHandle = { onExpandedChange(!expanded) },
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
                onExpandedChange(up)
            } else {
                scope.launch {
                    drop.animateTo(if (expanded) 0f else moreHeight.toFloat(), tween(motion.sheetSettle, easing = motion.sheetSettleEasing))
                    dragging = false
                }
            }
        },
        handleLabel = handleLabel,
    ) {
        Column(Modifier.fillMaxWidth()) {
            head()
            Box(Modifier.onSizeChanged { moreHeight = it.height }) {
                Column(
                    Modifier.graphicsLayer { alpha = if (expanded || dragging || drop.isRunning) sheetMoreAlpha(drop.value, moreHeight, expanded) else 0f }
                        .then(if (expanded) Modifier else Modifier.clearAndSetSemantics {}),
                    content = more,
                )
                // 접힌 아래 칸 일부가 냅바 둘레에 걸쳐 있어서, 보이지 않는 카드가 눌리지 않게 위에 덮는다.
                // 이벤트를 먹지는 않아서 이 자리를 잡고 끌어도 시트가 따라온다
                if (!expanded) {
                    Box(Modifier.matchParentSize().pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent() }
                    })
                }
            }
            Spacer(Modifier.height(WalkLogTheme.spacing.s16))
        }
    }
}

@Composable
internal fun mapNavClearance() = WalkLogTheme.sizes.run { navBarItemHeight + navBarPadding * 2 + navBarBottom }

@Composable
private fun DirectionButton(text: String, onClick: () -> Unit, modifier: Modifier, size: PillSize = PillSize.LARGE, enabled: Boolean = true) {
    PillButton(text, onClick, modifier, size = size, style = PillStyle.COBALT, enabled = enabled,
        leadingPainter = painterResource(R.drawable.walk_course_direction))
}

@Composable
internal fun rememberCoursePins(course: SharedCourse, log: WalkLog, selected: Int?): List<WalkMapPin> {
    val pinSize = with(LocalDensity.current) { WalkMapDimensions.followPhotoPin.roundToPx() }
    return course.pins.mapIndexed { index, pin ->
        val url = pin.photos.firstNotNullOfOrNull { log.photoFor(it) }?.url
        key(index, url) {
            WalkMapPin(index, pin.position, pin.photoCount, rememberPhotoBitmap(url, pinSize), selected == index)
        }
    }
}
