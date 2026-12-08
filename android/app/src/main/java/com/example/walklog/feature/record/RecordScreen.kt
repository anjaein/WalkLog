package com.example.walklog.feature.record

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.onClick
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.walklog.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import com.example.walklog.ui.theme.RecordPlaceDimensions
import kotlin.math.roundToInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.ui.theme.WalkRecordDimensions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.data.model.LogTag
import com.example.walklog.data.model.Visibility
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
internal fun RecordTimeScreen(viewModel: RecordViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(colors.mapLand)) {
        WalkRouteMap(state.dayRoute.segments.map { it.map(RoutePoint::position) },
            Modifier.fillMaxSize().padding(bottom = WalkRecordDimensions.timeSheetSpace), rounded = false, showEmpty = false)
        Box(Modifier.matchParentSize().background(colors.dim)
            .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.action_back), onClick = onBack))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
                .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
                .navigationBarsPadding().padding(start = spacing.gutter, end = spacing.gutter, top = WalkRecordDimensions.timeSheetTop, bottom = spacing.s24),
        ) {
            Box(Modifier.size(WalkMapDimensions.sheetHandleWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill).background(colors.hairline).align(Alignment.CenterHorizontally))
            Row(Modifier.fillMaxWidth().padding(top = WalkRecordDimensions.timeSheetHandleGap), horizontalArrangement = Arrangement.spacedBy(spacing.s12), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.walk_record_when), Modifier.weight(1f), style = WalkLogTheme.typography.title, color = colors.ink)
                RecordStep(1)
            }
            Row(Modifier.fillMaxWidth().padding(top = spacing.s20), horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                HourWheel(R.string.walk_time_start, 0 until DAY_HOURS, state.hours.start, state.walkedHours, Modifier.weight(1f), viewModel::setStartHour)
                HourWheel(R.string.walk_time_end, 1..DAY_HOURS, state.hours.end, state.walkedHours, Modifier.weight(1f), viewModel::setEndHour)
            }
            PillButton(stringResource(R.string.link_next), { if (viewModel.confirmHours()) onNext() },
                Modifier.fillMaxWidth().padding(top = spacing.s24), enabled = state.canConfirmHours)
        }
    }
}

/** 프로토타입 makeWheel. 가운데 칸에 멈춘 시를 고르고, 걸은 시간에는 토마토 점을 찍는다. */
@Composable
private fun HourWheel(
    label: Int, hours: IntRange, value: Int, walked: Set<Int>,
    modifier: Modifier = Modifier, onSettle: (Int) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val values = remember(hours) { hours.toList() }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = values.indexOf(value).coerceAtLeast(0))
    val rowPx = with(LocalDensity.current) { WalkRecordDimensions.wheelRowHeight.toPx() }
    val centered by remember(listState, values) {
        derivedStateOf {
            val next = if (listState.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0
            (listState.firstVisibleItemIndex + next).coerceIn(0, values.lastIndex)
        }
    }
    val currentValue by rememberUpdatedState(value)
    val settle by rememberUpdatedState(onSettle)
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && values[centered] != currentValue) settle(values[centered])
    }
    LaunchedEffect(value) {
        val index = values.indexOf(value)
        if (index >= 0 && index != centered && !listState.isScrollInProgress) listState.animateScrollToItem(index)
    }
    val scope = rememberCoroutineScope()
    val labelText = stringResource(label)
    val valueText = stringResource(R.string.walk_time_hour, values[centered])
    val unit = stringResource(R.string.walk_time_hour_unit)
    val rowHeight = WalkRecordDimensions.wheelRowHeight
    Box(modifier.height(WalkRecordDimensions.wheelHeight).clip(WalkLogTheme.shapes.modal).background(colors.background)) {
        Box(Modifier.padding(top = WalkRecordDimensions.wheelCenter - WalkRecordDimensions.wheelBandHeight / 2)
            .padding(horizontal = spacing.s8).fillMaxWidth().height(WalkRecordDimensions.wheelBandHeight)
            .clip(WalkLogTheme.shapes.chip).background(colors.surface))
        LazyColumn(
            Modifier.fillMaxSize().semantics { contentDescription = labelText; stateDescription = valueText },
            state = listState,
            contentPadding = PaddingValues(
                top = WalkRecordDimensions.wheelCenter - rowHeight / 2,
                bottom = WalkRecordDimensions.wheelHeight - WalkRecordDimensions.wheelCenter - rowHeight / 2,
            ),
            flingBehavior = rememberSnapFlingBehavior(listState),
        ) {
            itemsIndexed(values) { index, hour ->
                Row(
                    Modifier.fillMaxWidth().height(rowHeight)
                        .graphicsLayer {
                            val offset = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset
                            val distance = offset?.let { abs(it) / rowPx } ?: WHEEL_HIDDEN_DISTANCE
                            val scale = wheelScale(distance)
                            scaleX = scale
                            scaleY = scale
                            alpha = wheelAlpha(distance)
                        }
                        .clickable(interactionSource = null, indication = null) { scope.launch { listState.animateScrollToItem(index) } },
                    horizontalArrangement = Arrangement.spacedBy(spacing.s2, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(hour.toString(), style = type.dotWheel, color = colors.ink)
                    Text(unit, style = type.wheelUnit, color = colors.ink)
                    if (hour in walked) Box(Modifier.padding(start = spacing.s6).size(WalkLogTheme.sizes.dot).clip(WalkLogTheme.shapes.pill).background(colors.tomato))
                }
            }
        }
        Text(labelText, Modifier.padding(start = spacing.s16, top = spacing.s12), style = type.caption, color = colors.inkSecondary)
    }
}

// 가운데에서 한 칸 멀어질수록 작고 흐려진다 (프로토타입 makeWheel 의 layout 값)
private const val WHEEL_HIDDEN_DISTANCE = 4f

private fun wheelScale(distance: Float) = if (distance < 1f) 1f - .4f * distance else .6f

private fun wheelAlpha(distance: Float) = when {
    distance < 1f -> 1f - .5f * distance
    distance < 2f -> .5f - .2f * (distance - 1f)
    else -> (.3f * (1f - (distance - 2f) / .6f)).coerceAtLeast(0f)
}

@Composable
internal fun RecordCourseScreen(viewModel: RecordViewModel, editing: Boolean, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val route = state.route
    val placement = remember(route, state.photos) { state.placement() }
    val logged = remember(state.photos, placement, editing) { logPhotos(state.photos, placement, editing) }
    val loggedIds = remember(logged) { logged.mapTo(HashSet(), RecordPhotoDraft::id) }
    // ② 사진 · ③ 글쓰기는 한 화면이다. '다음'이면 지도가 접히며 ③, 접힌 지도 · 뒤로면 다시 ② (record.js toWrite · toEdit)
    var writing by rememberSaveable { mutableStateOf(editing) }
    // 로그 수정에서 고른 사진(제목 · 설명을 고친다)
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // ②에서 고른 사진들(핀 하나에 여러 장일 수 있다)
    var picked by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var panel by rememberSaveable { mutableStateOf(RecordPanel.NONE) }
    var placeTime by rememberSaveable { mutableStateOf<Long?>(null) }
    var reveal by remember { mutableStateOf<CardReveal?>(null) }
    val strip = rememberLazyListState()
    val scroll = rememberScrollState()
    val toast = rememberWalkLogToastState()
    val resources = LocalResources.current
    val selectedPin = if (writing) placement.pins.indexOfFirst { pin -> pin.photos.any { it.id == selectedId } }
        else placement.pins.indexOfFirst { pin -> pin.photos.any { it.id in picked } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_WALK_PHOTOS)) {
        viewModel.addPhotos(it)
    }
    val addPhotos = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val openPlace = {
        placeTime = route.initialPlaceTime()
        panel = RecordPanel.PLACE
    }
    val select: (List<String>, Boolean) -> Unit = { ids, scroll ->
        picked = if (ids.toSet() == picked.toSet()) emptyList() else ids
        if (scroll && picked.isNotEmpty()) reveal = CardReveal(ids.first(), center = true)
    }
    val canReturnToCourse = writing && !editing && !state.saving && !state.pendingRetry
    val toWrite = {
        writing = true
        picked = emptyList()
        selectedId = null
    }
    val toCourse = {
        if (canReturnToCourse) {
            writing = false
            selectedId = null
        }
    }
    val leave: () -> Unit = {
        if (!state.saving) {
            if (canReturnToCourse) toCourse() else onBack()
        }
    }
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    BackHandler(onBack = leave)
    RevealPhotoCard(strip, state.photos, reveal)

    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val shapes = WalkLogTheme.shapes
    val density = LocalDensity.current
    val motion = WalkLogTheme.motion
    val reduceMotion = rememberReduceMotion()
    // 0 이면 ② 지도, 1 이면 ③ 접힌 미리보기
    val collapse = remember { Animatable(if (writing) 1f else 0f) }
    LaunchedEffect(writing) {
        scroll.scrollTo(0)
        val target = if (writing) 1f else 0f
        if (reduceMotion) collapse.snapTo(target)
        else collapse.animateTo(target, tween(motion.recordMapCollapse, easing = motion.easeOut))
    }
    // 접히는 동안 매 프레임 화면 전체를 다시 그리지 않게, 다 접히거나 펴졌는지만 본다
    val settledCourse by remember { derivedStateOf { !writing && !collapse.isRunning && collapse.value == 0f } }
    val settledPreview by remember { derivedStateOf { writing && !collapse.isRunning && collapse.value == 1f } }
    // 다 펴진 ② 지도 칸 자리(root 기준, 시트에 덮이는 아래 24 포함)
    var mapBounds by remember { mutableStateOf<Rect?>(null) }
    var screenOrigin by remember { mutableStateOf(Offset.Zero) }
    var screenSize by remember { mutableStateOf(IntSize.Zero) }
    // ② 아래 사진 시트 높이. 접히고 펴지는 동안 ② 지도 크기를 이것으로 셈해서, 화면을 돌린 뒤에도 남겨 둔다
    var sheetHeight by rememberSaveable { mutableIntStateOf(0) }
    val placing = panel != RecordPanel.NONE
    val course = rememberRecordCourseState(placing)
    val placeShown = course.shown
    val mapExtended = course.extended
    // ②의 넓힌 지도는 ③으로 다 접힐 때 칸 크기로 돌린다
    LaunchedEffect(settledPreview) { if (settledPreview) course.keepBleed = false }
    val mapBleed = course.bleed(mapBounds?.takeIf { !settledPreview }?.translate(-screenOrigin),
        screenSize.takeIf { it != IntSize.Zero }?.toSize())
    val underPanel = Modifier.graphicsLayer { alpha = 1f - placeShown.value }
    Box(Modifier.fillMaxSize().onGloballyPositioned {
        screenOrigin = it.positionInRoot()
        screenSize = it.size
    }) {
    val statusBar = WindowInsets.statusBars.getTop(density)
    val navigationBar = WindowInsets.navigationBars.getBottom(density)
    Column(
        Modifier.fillMaxSize()
            // 상태 · 내비게이션 막대 자리도 바탕색이라, 넓힌 지도가 판과 같이 흐리게 드러나도록 그 위를 덮는다
            .drawWithContent {
                drawContent()
                if (mapExtended) {
                    val cover = 1f - placeShown.value
                    drawRect(colors.background, size = Size(size.width, statusBar.toFloat()), alpha = cover)
                    drawRect(colors.background, Offset(0f, size.height - navigationBar), Size(size.width, navigationBar.toFloat()), alpha = cover)
                }
            }
            .background(colors.background).statusBarsPadding().navigationBarsPadding()
            // 판이 열린 동안 주소로 찾기 키보드가 지도 칸을 줄이면 넓힌 지도의 축척 · 가운데가 바뀐다. 판에서는 키보드를 비킬 글 칸이 없다
            .then(if (placing) Modifier else Modifier.imePadding()),
    ) {
        // 판이 열린 동안 화면 전체로 보이는 지도가 머리를 지우지 않게 지도보다 나중에(위에) 그린다
        RecordHeader(if (writing) 3 else 2, editing, leave, Modifier.zIndex(1f).then(underPanel).background(colors.background))
        if (state.loading || !state.canEditLog) {
            if (state.loading) CircularProgressIndicator(Modifier.padding(spacing.gutter))
            state.message?.let { Text(stringResource(it), Modifier.padding(spacing.gutter), color = colors.danger, style = type.label) }
            return@Column
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val previewHeight = ((maxWidth - spacing.gutter * 2) * WalkRecordDimensions.previewHeightRatio)
                .coerceIn(WalkRecordDimensions.previewMinHeight, WalkRecordDimensions.previewMaxHeight)
            val overlap = WalkRecordDimensions.sheetOverlap
            val courseHeight = (maxHeight - with(density) { sheetHeight.toDp() } + overlap).coerceAtLeast(previewHeight)
            val courseWidth = maxWidth
            Column(Modifier.fillMaxSize().then(if (settledCourse) Modifier else Modifier.verticalScroll(scroll))) {
                val previewPinReach = with(density) { (WalkRecordDimensions.previewPinSize / 2 + RecordPlaceDimensions.pinGrabSlop).toPx() }
                // ③ 미리보기를 누르면: 로그 수정은 그 자리 핀의 사진을 고르고, 새 로그는 ②로 돌아간다
                val tapPreview by rememberUpdatedState { at: Offset ->
                    val hit = course.projection?.let { map ->
                        placement.pins.mapNotNull { pin -> map.toScreen(pin.position)?.let { pin to (it - at).getDistance() } }
                            .filter { it.second <= previewPinReach }.minByOrNull { it.second }?.first
                    }
                    if (editing) hit?.photos?.firstOrNull()?.id?.let { id -> selectedId = if (selectedId == id) null else id }
                    else toCourse()
                }
                val mapBox = if (settledCourse) Modifier.weight(1f) else with(density) {
                    val gutter = spacing.gutter.toPx()
                    val top = spacing.s4.toPx()
                    val from = courseHeight.toPx()
                    val to = previewHeight.toPx()
                    Modifier.layout { measurable, constraints ->
                        val p = collapse.value
                        val inset = (gutter * p).roundToInt()
                        val height = (from + (to - from) * p).roundToInt()
                        val placeable = measurable.measure(Constraints.fixed((constraints.maxWidth - inset * 2).coerceAtLeast(0), height))
                        val offsetTop = (top * p).roundToInt()
                        layout(constraints.maxWidth, height + offsetTop) { placeable.place(inset, offsetTop) }
                    }
                }
                // 지도 SDK 는 칸 크기가 바뀌어도 길을 다시 맞추지 않는다. 접히고 펴지는 동안은 ② 크기 그대로 두고 칸에 잘리게 하고,
                // 다 접히거나 펴지는 순간 칸 크기로 바꾸며 fitKey 로 길을 다시 맞춘다
                val mapSize = if (settledCourse || settledPreview || sheetHeight == 0) Modifier.fillMaxSize()
                    else Modifier.requiredSize(courseWidth, courseHeight)
                RecordCourseMap(
                    course, route, placement, state.photos, selectedPin,
                    onPinClick = { select(it, true) },
                    onMapClick = { if (picked.isNotEmpty()) picked = emptyList() },
                    onMove = viewModel::movePhotos,
                    modifier = Modifier.fillMaxWidth().then(mapBox)
                        // 지도 SDK 는 SurfaceView 라 둥근 clip 이 기기마다 안 먹을 수 있어서, 모서리 밖을 바탕색으로 한 번 더 덮는다
                        .drawWithContent {
                            drawContent()
                            val radius = shapes.widget.topStart.toPx(size, this) * collapse.value
                            if (radius > 0f) drawPath(Path().apply {
                                fillType = PathFillType.EvenOdd
                                addRect(Rect(Offset.Zero, size))
                                addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius)))
                            }, colors.background)
                        }
                        .graphicsLayer {
                            clip = !mapExtended
                            shape = RoundedCornerShape(shapes.widget.topStart.toPx(size, this) * collapse.value)
                        }
                        .background(colors.mapLand)
                        .onGloballyPositioned {
                            // 판이 열린 동안에는 넓힌 크기가 바뀌지 않게 처음 자리를 지킨다
                            if (settledCourse && (!placing || mapBounds == null)) mapBounds = it.boundsInRoot()
                        },
                    mapModifier = mapSize,
                    dimOthers = !writing && picked.isNotEmpty(),
                    dragEnabled = settledCourse,
                    accent = colors.tomato,
                    pinSize = if (writing) WalkRecordDimensions.previewPinSize else WalkMapDimensions.photoPinSize,
                    previewMapOffset = WalkMapDimensions.recordArtworkTop,
                    fitKey = settledPreview,
                    bleed = mapBleed,
                ) {
                    // ③에서는 지도를 끌거나 키우지 못하게 이 층이 손가락을 모두 받는다 (.rc-course.is-write .rc-map pointer-events none)
                    if (writing) {
                        val returnLabel = stringResource(R.string.walk_record_fix_hours)
                        Box(Modifier.matchParentSize()
                            .then(if (canReturnToCourse) Modifier.semantics { onClick(returnLabel) { toCourse(); true } } else Modifier)
                            .pointerInput(Unit) { detectTapGestures { tapPreview(it) } })
                    }
                    // 위치 정하기 판이 지도 칸을 비워 두므로 그동안 'N시 – M시'를 빼고, 판이 흐려지며 닫힐 때 같이 나타난다.
                    // 바깥 Column 의 ColumnScope 판이 잡히지 않게 패키지 이름으로 부른다
                    androidx.compose.animation.AnimatedVisibility(
                        !placing && !writing, Modifier.padding(start = spacing.gutter, top = spacing.s12),
                        enter = fadeIn(tween(motion.overlayExit, easing = motion.easeOut)), exit = ExitTransition.None,
                    ) {
                        Box(
                            Modifier.height(RecordPlaceDimensions.rangeHeight)
                                .shadow(WalkLogTheme.elevation.float, WalkLogTheme.shapes.pill)
                                .clip(WalkLogTheme.shapes.pill).background(colors.surface).padding(horizontal = spacing.s12),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.walk_record_range,
                                stringResource(R.string.walk_time_hour, state.hours.start), stringResource(R.string.walk_time_hour, state.hours.end)),
                                style = type.labelBold, color = colors.ink, maxLines = 1)
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        !editing && writing, Modifier.align(Alignment.BottomEnd).padding(spacing.s12),
                        enter = fadeIn(if (reduceMotion) snap() else tween(motion.duration, easing = motion.easeOut)),
                        exit = fadeOut(if (reduceMotion) snap() else tween(motion.duration, easing = motion.easeOut)),
                    ) {
                        PillButton(stringResource(R.string.walk_record_fix_hours), toCourse, size = PillSize.SMALL, style = PillStyle.LINE)
                    }
                }
                if (!writing) Column(
                    Modifier.fillMaxWidth().then(underPanel)
                        // 시트가 지도 아래 24를 덮는다 (.rc-sheet margin-top -24px)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val up = overlap.roundToPx().coerceAtMost(placeable.height)
                            layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
                        }
                        .onSizeChanged { sheetHeight = it.height }
                        .shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
                        .clip(WalkLogTheme.shapes.sheet).background(colors.surface).padding(top = WalkRecordDimensions.sheetTop),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).height(WalkRecordDimensions.tabRowHeight),
                        horizontalArrangement = Arrangement.spacedBy(spacing.s8), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PhotosTab(stringResource(R.string.walk_record_photos_tab, logged.size), Modifier.weight(1f))
                        RouteMeta(route, color = colors.ink)
                    }
                    HorizontalDivider(color = colors.hairline)
                    Column(Modifier.heightIn(min = WalkRecordDimensions.photoPaneMinHeight)) {
                        RecordPhotoStrip(
                            state.photos, picked.toSet(), { select(listOf(it), false) },
                            onRemove = if (state.canEditDraft) ({ viewModel.removePhoto(it.id) }) else null,
                            onAdd = { if (state.dayStartMillis != null) openPlace() },
                            canAdd = state.canEditDraft, adding = state.importingPhotos,
                            contentPadding = recordStripPadding(), logged = loggedIds, listState = strip,
                        )
                        state.message?.let { Text(stringResource(it), Modifier.padding(horizontal = spacing.gutter), color = colors.danger, style = type.label) }
                    }
                } else RecordWriteSection(
                    state, route, editing, animate = !editing && !reduceMotion,
                    selectedId = selectedId, onSelect = { id -> selectedId = if (selectedId == id) null else id },
                    viewModel = viewModel, addPhotos = addPhotos, logged = logged, loggedIds = loggedIds,
                )
            }
        }
        Column(Modifier.fillMaxWidth().then(underPanel).background(if (writing) colors.background else colors.surface)
            .padding(horizontal = spacing.gutter).padding(top = spacing.s16, bottom = spacing.s24)) {
            if (writing && state.saving) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(bottom = spacing.s12))
            val action = when {
                !writing -> R.string.link_next
                state.pendingRetry -> R.string.walk_retry
                editing -> R.string.link_save
                else -> R.string.link_register
            }
            PillButton(
                stringResource(action), if (writing) viewModel::save else toWrite, Modifier.fillMaxWidth(),
                enabled = if (!writing) route.hasWalk() && !state.importingPhotos
                    else !state.saving && !state.importingPhotos && state.title.isNotBlank() &&
                        (editing || route.distanceMeters > 0) && state.signedIn && state.hasEdits,
            )
        }
    }
    val sizes = WalkLogTheme.sizes
    // 아래 '다음' 칸(16 + 버튼 + 24) 바로 위 (프로토타입 toast bottom 96)
    WalkLogToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
        .padding(bottom = sizes.pillLarge + spacing.s16 + spacing.s24))
    RecordPlaceFlow(
        panel, { panel = it }, route, course.projection, course.camera, mapBounds?.topLeft?.minus(screenOrigin) ?: Offset.Zero,
        placeTime, { placeTime = it }, state.dayStartMillis, state.isYesterday,
        excluded = state.photos.map(RecordPhotoDraft::uri).toSet(),
        remaining = (MAX_WALK_PHOTOS - state.photos.size).coerceAtLeast(0),
        onPicked = { uris, at ->
            val ids = viewModel.addPlacedPhotos(uris, at)
            if (ids.isNotEmpty()) {
                picked = ids
                reveal = CardReveal(ids.first(), center = false)
                toast.show(resources.getString(R.string.walk_record_photos_added, ids.size))
            }
        },
    )
    }
}

/**
 * ③ 글쓰기: 요약 · 작은 사진 · 제목 · 설명 · 태그 · 공개 범위 (record.js fillWrite). [animate]면 ②에서 넘어올 때 차례로 올라온다.
 * 로그 수정에서는 작은 사진을 눌러 사진 제목 · 설명을 고치고, 장소와 사진 목록도 고친다.
 */
@Composable
private fun RecordWriteSection(
    state: RecordUiState, route: WalkRoute, editing: Boolean, animate: Boolean,
    selectedId: String?, onSelect: (String) -> Unit,
    viewModel: RecordViewModel, addPhotos: () -> Unit, logged: List<RecordPhotoDraft>, loggedIds: Set<String>,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val delays = WalkRecordDimensions.writeEnterDelays
    val fieldTop = spacing.s24
    val inset = Modifier.padding(horizontal = spacing.gutter)
    Column(Modifier.fillMaxWidth().padding(top = spacing.s12, bottom = spacing.s8)) {
        Box(inset.enterRise(animate, delays[0])) { RouteMeta(route, logged.size) }
        if (logged.isNotEmpty()) LazyRow(
            Modifier.padding(top = spacing.s12).enterRise(animate, delays[1]),
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(spacing.s4),
        ) {
            itemsIndexed(logged, key = { _, photo -> photo.id }) { index, photo ->
                WalkPhotoThumbnail(photo.uri, photo.title.ifBlank { stringResource(R.string.walk_photo) },
                    Modifier.size(WalkRecordDimensions.miniPhotoSize).miniEnter(animate, index)
                        .then(if (editing) Modifier.clip(WalkLogTheme.shapes.thumb).clickable { onSelect(photo.id) } else Modifier),
                    WalkLogTheme.shapes.thumb)
            }
        }
        val selectedPhoto = if (editing) state.photos.find { it.id == selectedId } else null
        if (selectedPhoto != null) {
            RecordField(R.string.walk_record_photo_title, selectedPhoto.title, state.canEditDraft,
                { viewModel.renamePhoto(selectedPhoto.id, it) }, inset.padding(top = fieldTop), singleLine = true)
            RecordField(R.string.walk_record_photo_note, selectedPhoto.note, state.canEditDraft,
                { viewModel.changePhotoNote(selectedPhoto.id, it) }, inset.padding(top = fieldTop))
        }
        RecordField(R.string.walk_record_title, state.title, state.canEditDraft, viewModel::setTitle,
            inset.padding(top = fieldTop).enterRise(animate, delays[2]), singleLine = true)
        RecordField(R.string.walk_record_text, state.text, state.canEditDraft, viewModel::setText,
            inset.padding(top = fieldTop).enterRise(animate, delays[3]), height = WalkRecordDimensions.descriptionFieldHeight)
        Box(inset.padding(top = fieldTop).enterRise(animate, delays[4])) {
            TagPicker(state.tags, state.canEditDraft, viewModel::toggleTag)
        }
        Box(inset.padding(top = fieldTop).enterRise(animate, delays[4])) {
            VisibilityPicker(state.visibility, state.canEditDraft, viewModel::setVisibility)
        }
        if (editing) {
            var editPlace by rememberSaveable { mutableStateOf(state.place.isNotBlank()) }
            if (editPlace) RecordField(R.string.walk_record_place, state.place, state.canEditDraft, viewModel::setPlace,
                inset.padding(top = fieldTop), singleLine = true)
            else if (state.canEditDraft) Text(stringResource(R.string.walk_record_add_place),
                inset.padding(top = fieldTop).clickable { editPlace = true }.padding(vertical = spacing.s8),
                style = type.labelBold, color = colors.inkSecondary)
            RecordPhotoStrip(
                state.photos, setOfNotNull(selectedId), onSelect,
                onRemove = if (state.canEditDraft) ({ viewModel.removePhoto(it.id) }) else null,
                onAdd = addPhotos, canAdd = state.canEditDraft, adding = state.importingPhotos,
                contentPadding = recordStripPadding(), logged = loggedIds,
            )
        }
        state.message?.let { Text(stringResource(it), inset.padding(top = spacing.s16), color = colors.danger, style = type.label) }
        if (!state.signedIn) Text(stringResource(R.string.walk_record_sign_in), inset.padding(top = spacing.s16), style = type.label, color = colors.inkSecondary)
    }
}

/** [delayMillis] 뒤에 아래에서 12 올라오며 나타난다 (@keyframes rc-up). 처음 그려질 때 한 번만. */
@Composable
private fun Modifier.enterRise(animate: Boolean, delayMillis: Int): Modifier {
    val progress = rememberEntry(animate, delayMillis)
    val rise = with(LocalDensity.current) { WalkRecordDimensions.writeEnterRise.toPx() }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * rise
    }
}

/** 작은 사진은 크게 위에서 내려앉는다 (@keyframes rc-mini-in). */
@Composable
private fun Modifier.miniEnter(animate: Boolean, index: Int): Modifier {
    val progress = rememberEntry(animate, WalkRecordDimensions.miniEnterDelay + index * WalkRecordDimensions.miniEnterStep)
    val rise = with(LocalDensity.current) { WalkRecordDimensions.writeEnterRise.toPx() }
    return graphicsLayer {
        val t = progress.value
        val scale = WalkRecordDimensions.miniEnterScale + (1f - WalkRecordDimensions.miniEnterScale) * t
        alpha = t
        scaleX = scale
        scaleY = scale
        translationY = -(1f - t) * rise * scale
    }
}

@Composable
private fun rememberEntry(animate: Boolean, delayMillis: Int): Animatable<Float, AnimationVector1D> {
    val motion = WalkLogTheme.motion
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(progress) {
        if (progress.value < 1f) {
            delay(delayMillis.toLong())
            progress.animateTo(1f, tween(motion.durationSlow, easing = motion.easeOut))
        }
    }
    return progress
}

@Composable
private fun RecordHeader(step: Int, editing: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = WalkLogTheme.spacing
    Row(modifier.fillMaxWidth().height(WalkRecordDimensions.headerHeight).padding(end = spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack, Modifier.padding(start = spacing.s8)) {
            Icon(WalkLogIcons.Back, stringResource(R.string.action_back), tint = WalkLogTheme.colors.ink)
        }
        Text(stringResource(if (editing) R.string.screen_record_edit else R.string.screen_record_time),
            Modifier.weight(1f), style = WalkLogTheme.typography.title, color = WalkLogTheme.colors.ink)
        if (!editing) RecordStep(step)
    }
}

@Composable
private fun RecordStep(step: Int) {
    val colors = WalkLogTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WalkRecordDimensions.stageMarkSpacing)) {
        Text(stringResource(R.string.walk_record_step, step), style = WalkLogTheme.typography.numberMeta, color = colors.ink)
        for (index in 1..3) {
            Box(Modifier.size(WalkRecordDimensions.stageMarkWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill)
                .background(if (index <= step) colors.ink else colors.hairline))
        }
    }
}

/** 사진 탭 이름(한 개뿐이라 늘 켜진 모양): 글자 폭만큼 아래 먹색 밑줄, 장수는 Bricolage (프로토타입 .rc-tab.is-on). */
@Composable
private fun PhotosTab(label: String, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    Box(modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxHeight().width(IntrinsicSize.Max), contentAlignment = Alignment.Center) {
            Text(label.withStyledNumbers(type.numberMeta.toSpanStyle()), style = type.subhead, color = colors.ink, maxLines = 1)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(WalkRecordDimensions.tabUnderline)
                .clip(WalkLogTheme.shapes.pill).background(colors.ink))
        }
    }
}

/** ② 사진 줄 여백: 선 아래 16 + 4, 사진 아래 8 (.rc-pane · .rc-cards). */
@Composable
private fun recordStripPadding(): PaddingValues {
    val spacing = WalkLogTheme.spacing
    return PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.s20, bottom = spacing.s8)
}

@Composable
private fun TagPicker(selected: List<String>, enabled: Boolean, onToggle: (String) -> Unit) {
    val spacing = WalkLogTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(R.string.walk_record_tags), style = WalkLogTheme.typography.labelBold, color = WalkLogTheme.colors.inkSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.s8), verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
            LogTag.entries.forEach { tag ->
                WalkLogChip(stringResource(tag.labelRes), tag.value in selected, { onToggle(tag.value) },
                    enabled = enabled, multiSelect = true)
            }
        }
    }
}

/** 공개 · 나만 보기. 먹색 판이 고른 쪽으로 미끄러진다 (.rc-seg::before). */
@Composable
private fun VisibilityPicker(value: Visibility, enabled: Boolean, onChange: (Visibility) -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val motion = WalkLogTheme.motion
    val shape = WalkLogTheme.shapes.pill
    val reduceMotion = rememberReduceMotion()
    val slide = animateFloatAsState(Visibility.entries.indexOf(value).toFloat(),
        if (reduceMotion) snap() else tween(motion.segmentSlide, easing = motion.easeOut), label = "visibilitySlide")
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(R.string.walk_record_visibility), style = type.labelBold, color = colors.inkSecondary)
        Box(Modifier.fillMaxWidth().height(WalkRecordDimensions.visibilityHeight).clip(shape).background(colors.hairline).padding(spacing.s4)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(1f / Visibility.entries.size)
                .graphicsLayer { translationX = size.width * slide.value }
                .clip(shape).background(colors.ink))
            Row(Modifier.fillMaxSize()) {
                Visibility.entries.forEach { option ->
                    val selected = option == value
                    val public = option == Visibility.PUBLIC
                    val tint by animateColorAsState(if (selected) colors.onDark else colors.inkSecondary,
                        if (reduceMotion) snap() else tween(motion.durationFast, easing = motion.easeOut), label = "visibilityTint")
                    Row(
                        Modifier.weight(1f).fillMaxHeight().clip(shape)
                            .selectable(selected, enabled, role = Role.RadioButton) { onChange(option) },
                        horizontalArrangement = Arrangement.spacedBy(spacing.s6, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(if (public) R.drawable.walk_record_globe else R.drawable.walk_record_lock), null,
                            Modifier.size(WalkRecordDimensions.visibilityIconSize), tint = tint)
                        Text(stringResource(if (public) R.string.walk_record_public else R.string.walk_record_private), style = type.labelBold, color = tint)
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecordDoneScreen(viewModel: RecordViewModel?, onClose: () -> Unit, onViewLog: (() -> Unit)?) {
    BackHandler(onBack = onClose)
    val current = viewModel?.state?.collectAsStateWithLifecycle()?.value
    val route = current?.route
    val placement = current?.placement()
    val photos = placement?.let { logPhotos(current.photos, it, editing = false) }.orEmpty()
    val pins = placement?.let { rememberRecordPins(it, photos, -1) }.orEmpty()
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    Column(
        Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = spacing.gutter).padding(top = spacing.s12, bottom = spacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(onClose, Modifier.align(Alignment.End)) {
            Icon(WalkLogIcons.Close, stringResource(R.string.action_close), tint = colors.ink)
        }
        WalkRouteMap(route?.segments.orEmpty().map { it.map(RoutePoint::position) },
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = spacing.s24),
            pins = pins, accent = colors.tomato, preview = true, showEmpty = false, previewBackground = colors.background)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
            Text(stringResource(R.string.walk_record_saved), style = type.title, color = colors.ink, textAlign = TextAlign.Center)
            current?.title?.let { Text(it, style = type.subhead, color = colors.inkSecondary) }
            if (route != null) RouteMeta(route, photos.size)
        }
        Spacer(Modifier.weight(.35f))
        PillButton(stringResource(if (onViewLog == null) R.string.action_close else R.string.link_view_log),
            onViewLog ?: onClose, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecordField(label: Int, value: String, enabled: Boolean, onChange: (String) -> Unit,
    modifier: Modifier = Modifier, singleLine: Boolean = false, height: Dp = WalkRecordDimensions.titleFieldHeight) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(label), style = type.labelBold, color = colors.inkSecondary)
        BasicTextField(value, onChange, enabled = enabled, singleLine = singleLine,
            modifier = Modifier.fillMaxWidth().heightIn(min = height)
                .clip(WalkLogTheme.shapes.card).background(colors.surface).padding(spacing.s16),
            cursorBrush = SolidColor(colors.ink), textStyle = type.body.copy(color = colors.ink))
    }
}

/** 프로토타입 rc-sum · rc-wmeta. 사진 수를 주면 끝에 붙인다. */
@Composable
private fun RouteMeta(route: WalkRoute, photos: Int? = null, color: Color = WalkLogTheme.colors.inkSecondary) {
    val began = route.startMillis
    val ended = route.endMillis
    val type = WalkLogTheme.typography
    val stats = stringResource(R.string.walk_record_stats, (route.recordedMillis / 60_000).toInt(), route.distanceMeters / 1000)
    val text = if (photos == null) stats else stringResource(R.string.walk_record_write_summary, stats, photos)
    Row(horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8), verticalAlignment = Alignment.CenterVertically) {
        if (began != null && ended != null) Text(stringResource(R.string.walk_record_range, formatClock(began), formatClock(ended)),
            style = type.dotStamp, color = WalkLogTheme.colors.inkTertiary, maxLines = 1)
        Text(text.withStyledNumbers(type.numberMeta.toSpanStyle().copy(color = WalkLogTheme.colors.ink)),
            style = type.caption, color = color, maxLines = 1)
    }
}

internal fun formatClock(epochMillis: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMillis))
