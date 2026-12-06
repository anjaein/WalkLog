package com.example.walklog.feature.photomap

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput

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
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
internal fun MapScreen(
    viewModel: MapViewModel,
    showMap: Boolean,
    fixedLog: Boolean,
    onBack: (() -> Unit)?,
    onToggleMap: (Boolean) -> Unit,
    onStartRecord: () -> Unit,
    onFollow: (String) -> Unit,
    onViewLog: (MapCourse) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
        precise = false, onGranted = viewModel::locate, onDenied = viewModel::locationDenied,
    )
    val error = when {
        state.loadFailed -> R.string.walk_course_load_failed
        selected == null && !state.loading -> R.string.walk_course_empty
        else -> null
    }
    if (!showMap) {
        MapDialScreen(
            state, candidates, index, error, onToggleMap, viewModel::selectCourse, viewModel::retry, onStartRecord, onFollow,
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
            Row(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s4)) {
                    Text(stringResource(R.string.walk_map_today), style = type.subhead)
                    Text(stringResource(R.string.walk_map_today_summary, state.todayMinutes, state.todayPhotos),
                        style = type.caption, color = colors.inkSecondary)
                }
                PillButton(stringResource(R.string.walk_map_today_log), onStartRecord, size = PillSize.SMALL,
                    style = PillStyle.TODAY_LOG, trailingIcon = WalkLogIcons.ChevronRight)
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
internal fun MapBottomSheet(modifier: Modifier = Modifier, onHandle: (() -> Unit)? = null, onExpand: ((Boolean) -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Column(
        modifier.fillMaxWidth().animateContentSize().shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
            .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
            .navigationBarsPadding().padding(bottom = mapNavClearance()),
        verticalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Box(
            Modifier.fillMaxWidth().height(spacing.s20).pointerInput(onExpand) {
                var dragged = 0f
                detectVerticalDragGestures(onDragStart = { dragged = 0f }, onDragEnd = {
                    if (kotlin.math.abs(dragged) > viewConfiguration.touchSlop) onExpand?.invoke(dragged < 0)
                }) { change, amount -> change.consume(); dragged += amount }
            }.then(
                if (onHandle == null) Modifier else Modifier.clickable(
                    onClickLabel = stringResource(R.string.walk_map_toggle_sheet), onClick = onHandle,
                ),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(WalkMapDimensions.sheetHandleWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill).background(colors.hairline))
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
