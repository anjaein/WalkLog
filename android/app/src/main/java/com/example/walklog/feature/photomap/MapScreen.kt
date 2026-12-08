package com.example.walklog.feature.photomap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.domain.SharedCourse
import com.example.walklog.feature.record.RecordPanel
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.rememberStopRecordingConfirm
import com.example.walklog.feature.record.rememberTodayLogSource
import com.example.walklog.ui.components.*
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
    val confirmStop = rememberStopRecordingConfirm(viewModel::stopRecording)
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
        val photoPins = selected?.let { rememberCoursePins(it.course, it.log.photos, activePin) }.orEmpty()
        WalkRouteMap(
            selected?.course?.routeSegments.orEmpty(),
            Modifier.fillMaxSize().padding(bottom = if (expanded) WalkMapDimensions.expandedSheetSpace else WalkMapDimensions.collapsedSheetSpace),
            pins = photoPins, position = location.position, focusPosition = location.position,
            topInset = WalkMapDimensions.overlayTopInset,
            bottomInset = if (expanded) WalkMapDimensions.expandedRouteInset else WalkMapDimensions.collapsedRouteInset,
            rounded = false, showEmpty = false, onPinClick = { activePin = it; expanded = true },
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = spacing.gutter).padding(top = spacing.s12),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (onBack != null) CircleIconButton(WalkLogIcons.Back, stringResource(R.string.action_back), onBack, style = CircleIconButtonStyle.LINE)
            else Spacer(Modifier.size(WalkLogTheme.sizes.iconButton))
            MapViewToggle(true) { if (!fixedLog || it) onToggleMap(it) else onBack?.invoke() }
        }
        MapBottomSheet(Modifier.align(Alignment.BottomCenter), onHandle = { expanded = !expanded }) {
            MapTodayRow(
                if (recording.walkedToday) todaySummary(recording) else stringResource(R.string.walk_map_today_empty),
                empty = !recording.walkedToday,
            ) {
                TodayLogPill(recording.action, onTodayAction)
            }
            val pinPhotos = selected?.course?.pins?.getOrNull(activePin ?: -1)?.photos.orEmpty()
            if (expanded) {
                if (pinPhotos.isNotEmpty()) {
                    LazyRow(contentPadding = PaddingValues(horizontal = spacing.gutter), horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
                        items(pinPhotos) { photo ->
                            selected?.log?.photos?.getOrNull(photo.id.toIntOrNull() ?: -1)?.let { logPhoto ->
                                Column(Modifier.width(WalkMapDimensions.pinCardWidth)) {
                                    WalkPhotoThumbnail(logPhoto.url.toUri(), photo.title.orEmpty(), Modifier.fillMaxWidth().height(WalkMapDimensions.pinCardPhotoHeight))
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
                                        WalkPhotoThumbnail(it.url.toUri(), "", Modifier.size(WalkLogTheme.sizes.pillLarge))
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
internal fun MapBottomSheet(modifier: Modifier = Modifier, onHandle: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Column(
        modifier.fillMaxWidth().shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
            .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
            .navigationBarsPadding().padding(bottom = mapNavClearance()),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(
            Modifier.fillMaxWidth().height(spacing.s20).then(
                if (onHandle == null) Modifier else Modifier.clickable(
                    onClickLabel = stringResource(R.string.walk_map_toggle_sheet), onClick = onHandle,
                ),
            ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.padding(top = WalkMapDimensions.sheetHandleTop)
                .size(WalkMapDimensions.sheetHandleWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill).background(colors.hairline))
        }
        content()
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
internal fun rememberCoursePins(course: SharedCourse, photos: List<LogPhoto>, selected: Int?): List<WalkMapPin> =
    course.pins.mapIndexed { index, pin ->
        val source = pin.photos.firstOrNull()?.id?.toIntOrNull()?.let(photos::getOrNull)?.url?.toUri()
        key(index, source) {
            val bitmap = rememberWalkPhotoBitmap(source)
            WalkMapPin(index, pin.position, pin.photoCount, bitmap, selected == index)
        }
    }
