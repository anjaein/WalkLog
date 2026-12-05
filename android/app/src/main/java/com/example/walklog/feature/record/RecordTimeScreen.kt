package com.example.walklog.feature.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.ui.theme.WalkRecordDimensions
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun RecordTimeScreen(viewModel: RecordViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.startRecording() }
    val start = rememberLocationPermissionRequest(onGranted = {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            notification.launch(Manifest.permission.POST_NOTIFICATIONS)
        else viewModel.startRecording()
    }, onDenied = viewModel::locationDenied)
    RecordTimeContent(state, onBack, onNext, start, viewModel::stopRecording) { from, to -> viewModel.selectHours(from, to) }
}

@Composable
internal fun RecordTimeContent(state: RecordUiState, onBack: () -> Unit, onNext: () -> Unit,
    onStart: () -> Unit, onStop: () -> Unit, onSelectHours: (Long, Long) -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val selecting = !state.recording && !state.recordingStarting
    val hasRoute = state.route.elapsedMillis > 0
    val now = remember(state.recordingSessionId) { System.currentTimeMillis() }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { WalkRecordDimensions.dismissDrag.toPx() }
    BackHandler(onBack = onBack)
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.mapLand)) {
        val maxSheetHeight = maxHeight * WalkRecordDimensions.timeSheetMaxFraction
        WalkRouteMap(state.route.segments.map { it.map(RoutePoint::position) }, Modifier.fillMaxSize()
            .padding(bottom = if (selecting) WalkRecordDimensions.timeSheetSpace else WalkRecordDimensions.recordingSheetSpace),
            rounded = false, showEmpty = false)
        if (selecting) Box(Modifier.matchParentSize().background(colors.dim).clickable(onClick = onBack))
        IconButton(onBack, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(spacing.s12)) {
            Icon(WalkLogIcons.Back, stringResource(R.string.action_back), tint = colors.ink)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxSheetHeight).graphicsLayer { translationY = drag }
                .shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
                .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
                .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = spacing.gutter).padding(bottom = spacing.s24),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Box(Modifier.fillMaxWidth().height(spacing.s24).pointerInput(selecting) {
                detectVerticalDragGestures(onDragEnd = {
                    if (drag > threshold) { if (selecting) onBack() else expanded = false }
                    else if (drag < -threshold) expanded = true
                    drag = 0f
                }, onDragCancel = { drag = 0f }) { change, amount -> change.consume(); drag += amount }
            }.clickable { if (selecting) onBack() else expanded = !expanded }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(WalkMapDimensions.sheetHandleWidth, WalkLogTheme.sizes.sheetHandleHeight)
                    .clip(WalkLogTheme.shapes.pill).background(colors.hairline))
            }
            if (selecting) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.walk_record_when), style = type.title)
                    RecordStep(1)
                }
                val from = state.route.startMillis ?: now
                val to = state.route.endMillis ?: now
                val startHour = state.selectedStartedAt ?: hourFloor(from)
                val endHour = state.selectedEndedAt ?: hourCeiling(maxOf(to, from + 1))
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                    HourWheel(R.string.walk_time_start, state.route, startHour, { hasRoute && it < endHour && it < to }, Modifier.weight(1f)) {
                        onSelectHours(it, endHour)
                    }
                    HourWheel(R.string.walk_time_end, state.route, endHour, { hasRoute && it > startHour && it > from }, Modifier.weight(1f)) {
                        onSelectHours(startHour, it)
                    }
                }
                Text(stringResource(if (hasRoute) R.string.walk_record_hour_hint else R.string.walk_record_no_route_hint), Modifier.fillMaxWidth().clip(WalkLogTheme.shapes.chip)
                    .background(colors.background).padding(spacing.s12), style = type.caption, color = colors.inkSecondary)
                state.message?.let { Text(stringResource(it), style = type.caption, color = colors.danger) }
                PillButton(stringResource(R.string.link_next), {
                    onSelectHours(startHour, endHour); onNext()
                }, Modifier.fillMaxWidth(), enabled = hasRoute)
                PillButton(stringResource(if (hasRoute) R.string.walk_record_resume else R.string.walk_record_start), onStart,
                    Modifier.fillMaxWidth(), size = PillSize.SMALL, style = PillStyle.GHOST)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.s4)) {
                        Text(stringResource(if (state.recording) R.string.walk_home_recording else R.string.walk_record_ready_title), style = type.title)
                        Text(stringResource(R.string.walk_record_summary, state.route.distanceMeters / 1000,
                            state.recordingElapsedMillis / 60_000, state.recordingElapsedMillis / 1000 % 60), style = type.numberMeta)
                    }
                    if (state.recordingStarting) CircularProgressIndicator()
                    else PillButton(stringResource(if (state.recording) R.string.walk_record_stop else R.string.walk_record_start),
                        if (state.recording) onStop else onStart, size = PillSize.SMALL)
                }
                if (expanded) Text(stringResource(R.string.recording_background_hint), style = type.caption, color = colors.inkSecondary)
                state.message?.let { Text(stringResource(it), style = type.caption, color = colors.danger) }
                Text(stringResource(R.string.walk_record_go_home), Modifier.fillMaxWidth().clickable(onClick = onBack).padding(spacing.s8),
                    style = type.labelBold, color = colors.inkSecondary)
            }
        }
    }
}

@Composable
private fun HourWheel(label: Int, route: WalkRoute, selected: Long, enabled: (Long) -> Boolean, modifier: Modifier, onSelect: (Long) -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val hours = remember(route.startMillis, route.endMillis, if (route.startMillis == null) selected else null) {
        val from = java.util.Calendar.getInstance().apply {
            timeInMillis = route.startMillis ?: selected; set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val to = java.util.Calendar.getInstance().apply {
            timeInMillis = route.endMillis ?: selected; set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        generateSequence(from) { it + 3_600_000L }.takeWhile { it <= to }.toList()
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val row = WalkRecordDimensions.hourRowHeight
    val offset = 0
    val latestSelect by rememberUpdatedState(onSelect)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestSelected by rememberUpdatedState(selected)
    LaunchedEffect(selected, hours) { if (!list.isScrollInProgress) list.scrollToItem(hours.indexOf(selected).coerceAtLeast(0), -offset) }
    LaunchedEffect(list, hours) {
        var moved = false
        snapshotFlow { list.isScrollInProgress }.distinctUntilChanged().collect { moving ->
            if (moving) moved = true else if (moved) {
                moved = false
                val layout = list.layoutInfo
                val index = layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - (layout.viewportEndOffset + layout.viewportStartOffset) / 2) }?.index
                val value = hours.getOrNull(index ?: -1)
                if (value != null && latestEnabled(value)) latestSelect(value)
                else list.animateScrollToItem(hours.indexOf(latestSelected).coerceAtLeast(0))
            }
        }
    }
    Column(modifier.clip(WalkLogTheme.shapes.modal).background(colors.background).padding(spacing.s8)) {
        Text(stringResource(label), Modifier.padding(spacing.s8), style = type.caption, color = colors.inkTertiary)
        LazyColumn(state = list, flingBehavior = rememberSnapFlingBehavior(list),
            modifier = Modifier.fillMaxWidth().height(row * 5), contentPadding = PaddingValues(vertical = row * 2)) {
            itemsIndexed(hours, key = { _, time -> time }) { index, time ->
                val active = time == selected
                Row(Modifier.fillMaxWidth().height(row).clip(WalkLogTheme.shapes.chip)
                    .then(if (active) Modifier.background(colors.surface) else Modifier)
                    .clickable(enabled = enabled(time)) { latestSelect(time); scope.launch { list.animateScrollToItem(index, -offset) } },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.walk_record_hour, java.util.Calendar.getInstance().apply { timeInMillis = time }.get(java.util.Calendar.HOUR_OF_DAY)),
                        style = if (active) type.dotStat else type.numberMeta,
                        color = if (enabled(time) && active) colors.ink else colors.inkTertiary)
                    if (route.segments.any { points -> points.any { it.timestampMillis in time until time + 3_600_000 } })
                        Box(Modifier.padding(start = spacing.s4).size(spacing.s4).clip(WalkLogTheme.shapes.pill).background(colors.tomato))
                }
            }
        }
    }
}
