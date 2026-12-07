package com.example.walklog.feature.record

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.ui.theme.WalkRecordDimensions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.model.LogTag
import com.example.walklog.data.model.Visibility
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.PhotoPlacement
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.placePhotos
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun RecordTimeScreen(viewModel: RecordViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected = remember(state.route, state.range) { state.route.cutToFraction(state.range) }
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val start = rememberLocationPermissionRequest(onGranted = viewModel::startRecording, onDenied = viewModel::locationDenied)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.stopRecording() }
    val leave: () -> Unit = { viewModel.stopRecording(); onBack() }
    BackHandler(onBack = leave)
    Box(Modifier.fillMaxSize().background(colors.mapLand)) {
        WalkRouteMap(selected.segments.map { it.map(RoutePoint::position) },
            Modifier.fillMaxSize().padding(bottom = WalkRecordDimensions.timeSheetSpace), rounded = false, showEmpty = false)
        Box(Modifier.matchParentSize().background(colors.dim))
        IconButton(leave, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(spacing.s12)) {
            Icon(WalkLogIcons.Back, stringResource(R.string.action_back), tint = colors.ink)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(WalkRecordDimensions.timeSheetFraction)
                .shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
                .clip(WalkLogTheme.shapes.sheet).background(colors.surface)
                .navigationBarsPadding().padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s8, bottom = spacing.s24),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            Box(Modifier.size(WalkMapDimensions.sheetHandleWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill).background(colors.hairline).align(Alignment.CenterHorizontally))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.walk_record_when), style = type.title, color = colors.ink)
                RecordStep(1)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(spacing.s12)) {
                if (state.route.elapsedMillis > 0 && !state.recording) {
                    val startMillis = checkNotNull(state.route.startMillis)
                    val openRange = state.range
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                        TimeWheel(R.string.walk_time_start, state.route, openRange.start, 0f, openRange.endInclusive,
                            Modifier.weight(1f)) { viewModel.setRange(it..openRange.endInclusive) }
                        TimeWheel(R.string.walk_time_end, state.route, openRange.endInclusive, openRange.start, 1f,
                            Modifier.weight(1f)) { viewModel.setRange(openRange.start..it) }
                    }
                    Text(
                        stringResource(R.string.walk_record_trim_prompt),
                        Modifier.fillMaxWidth().clip(WalkLogTheme.shapes.chip).background(colors.background).padding(spacing.s12),
                        style = type.label, color = colors.inkSecondary,
                    )
                    if (selected.startMillis != null) {
                        Text(routeSummary(selected), style = type.caption, color = colors.inkSecondary)
                        if (selected.startMillis != startMillis) Text(formatTime(checkNotNull(selected.startMillis)), style = type.numberMeta)
                    }
                } else {
                    val message = when {
                        state.recording && state.route.startMillis == null -> R.string.walk_record_waiting
                        state.recording -> R.string.walk_record_active
                        else -> R.string.walk_record_start_prompt
                    }
                    Text(stringResource(message), color = colors.inkSecondary, style = type.body)
                    if (selected.startMillis != null) Text(routeSummary(selected), style = type.caption)
                }
                state.message?.let { Text(stringResource(it), color = colors.danger, style = type.label) }
            }
            when {
                state.recording ->
                    PillButton(stringResource(R.string.walk_record_stop), viewModel::stopRecording, Modifier.fillMaxWidth())
                selected.distanceMeters > 0 -> {
                    PillButton(stringResource(R.string.walk_record_resume), start, Modifier.fillMaxWidth(), size = PillSize.SMALL, style = PillStyle.GHOST)
                    PillButton(stringResource(R.string.link_next), onNext, Modifier.fillMaxWidth())
                }
                else -> {
                    val label = if (state.route.startMillis == null) R.string.walk_record_start else R.string.walk_record_resume
                    PillButton(stringResource(label), start, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TimeWheel(
    label: Int, route: WalkRoute, current: Float, min: Float, max: Float,
    modifier: Modifier = Modifier, onSelect: (Float) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val start = checkNotNull(route.startMillis)
    val step = (15_000f / route.elapsedMillis).coerceIn(.02f, .25f)
    Column(modifier.clip(WalkLogTheme.shapes.modal).background(colors.background).padding(spacing.s8),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(label), Modifier.fillMaxWidth().padding(horizontal = spacing.s8), style = type.caption, color = colors.inkTertiary)
        for (delta in -2..2) {
            val value = current + delta * step
            val enabled = value in min..max
            Box(
                Modifier.fillMaxWidth().height(if (delta == 0) WalkRecordDimensions.selectedTimeHeight else WalkRecordDimensions.timeOptionHeight)
                    .clip(WalkLogTheme.shapes.chip)
                    .then(if (delta == 0) Modifier.background(colors.surface) else Modifier)
                    .clickable(enabled = enabled && delta != 0) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                if (enabled) Text(
                    formatTime(start + (value * route.elapsedMillis).toLong()),
                    style = if (delta == 0) type.dotStat else type.numberMeta,
                    color = if (delta == 0) colors.ink else colors.inkTertiary,
                )
            }
        }
    }
}

@Composable
internal fun RecordCourseScreen(viewModel: RecordViewModel, editing: Boolean, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val route = remember(state.route, state.range) { state.route.cutToFraction(state.range) }
    val placement = remember(route, state.photos) { placePhotos(route, state.photos.map(RecordPhotoDraft::domainPhoto)) }
    var writing by rememberSaveable { mutableStateOf(editing) }
    var photosTab by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectedPoint by remember(route) { mutableStateOf<RoutePoint?>(null) }
    val inspectRoute: (GeoPoint) -> Unit = { point ->
        inspectedPoint = route.pointNear(point)
    }
    val unplacedIds = remember(placement) { placement.unplacedPhotos.map { it.id }.toSet() }
    val selectedPin = placement.pins.indexOfFirst { pin -> pin.photos.any { it.id == selectedId } }
    val pins = rememberRecordPins(placement, state.photos, selectedPin)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_WALK_PHOTOS)) {
        viewModel.addPhotos(it)
    }
    val addPhotos = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val leave: () -> Unit = {
        if (!state.saving) {
            if (writing && !editing && !state.pendingRetry) {
                writing = false
                selectedId = null
            } else onBack()
        }
    }
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    BackHandler(onBack = leave)

    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        RecordHeader(if (writing) 3 else 2, editing, leave)
        if (state.loading || !state.canEditLog) {
            if (state.loading) CircularProgressIndicator(Modifier.padding(spacing.gutter))
            state.message?.let { Text(stringResource(it), Modifier.padding(spacing.gutter), color = colors.danger, style = type.label) }
            return@Column
        }
        if (!writing) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                WalkRouteMap(
                    route.segments.map { it.map(RoutePoint::position) }, Modifier.fillMaxSize(), pins = pins,
                    accent = colors.tomato, rounded = false, showEmpty = false, previewMapOffset = WalkMapDimensions.recordArtworkTop,
                    position = inspectedPoint?.position, onMapClick = inspectRoute,
                    onPinClick = { pin -> selectedId = placement.pins.getOrNull(pin)?.photos?.firstOrNull()?.id; photosTab = true },
                )
                val began = route.startMillis
                val ended = route.endMillis
                if (began != null && ended != null) {
                    val time = inspectedPoint?.let { stringResource(R.string.walk_record_route_time, formatTime(it.timestampMillis)) }
                        ?: stringResource(R.string.walk_record_range, formatTime(began), formatTime(ended))
                    Text(time,
                        Modifier.padding(start = spacing.gutter, top = spacing.s16).clip(WalkLogTheme.shapes.pill)
                            .background(colors.surface).padding(horizontal = spacing.s12, vertical = spacing.s6),
                        style = type.labelBold, color = colors.ink)
                }
            }
            Column(
                Modifier.fillMaxWidth().shadow(WalkLogTheme.elevation.sheet, WalkLogTheme.shapes.sheet)
                    .clip(WalkLogTheme.shapes.sheet).background(colors.surface),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).height(WalkRecordDimensions.tabRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s20), verticalAlignment = Alignment.CenterVertically,
                ) {
                    RecordTab(stringResource(R.string.walk_record_course_tab), !photosTab) { photosTab = false }
                    RecordTab(stringResource(R.string.walk_record_photos_tab, state.photos.size), photosTab) { photosTab = true }
                    Spacer(Modifier.weight(1f))
                    Text(routeSummary(route), style = type.caption, color = colors.inkSecondary, maxLines = 1)
                }
                HorizontalDivider(Modifier.padding(horizontal = spacing.gutter), color = colors.hairline)
                if (photosTab) {
                    PhotoStrip(state, selectedId, { selectedId = it }, viewModel::removePhoto, addPhotos, unplacedIds)
                } else {
                    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s12),
                        verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
                        Text(stringResource(R.string.walk_record_inspect_route), style = type.label, color = colors.inkSecondary)
                        Text(routeSummary(route), style = type.numberMeta, color = colors.ink)
                    }
                }
                UnplacedPhotoNotice(placement, Modifier.padding(horizontal = spacing.gutter))
                state.message?.let { Text(stringResource(it), Modifier.padding(horizontal = spacing.gutter), color = colors.danger, style = type.label) }
                PillButton(stringResource(R.string.link_next), { writing = true; selectedId = null },
                    Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = spacing.s20, bottom = spacing.s24),
                    enabled = route.distanceMeters > 0 && !state.importingPhotos)
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(spacing.s16),
            ) {
                Box(Modifier.fillMaxWidth().height(WalkRecordDimensions.routePreviewHeight)) {
                    WalkRouteMap(route.segments.map { it.map(RoutePoint::position) }, Modifier.fillMaxSize(),
                        pins = pins, accent = colors.tomato, showEmpty = false,
                        position = inspectedPoint?.position, onMapClick = inspectRoute,
                        onPinClick = { pin -> selectedId = placement.pins.getOrNull(pin)?.photos?.firstOrNull()?.id })
                    inspectedPoint?.let { point ->
                        Text(stringResource(R.string.walk_record_route_time, formatTime(point.timestampMillis)),
                            Modifier.align(Alignment.TopStart).padding(spacing.s8).clip(WalkLogTheme.shapes.pill)
                                .background(colors.surface).padding(horizontal = spacing.s12, vertical = spacing.s6),
                            style = type.labelBold, color = colors.ink)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
                    val began = route.startMillis
                    val ended = route.endMillis
                    if (began != null && ended != null) {
                        Text(stringResource(R.string.walk_record_range, formatTime(began), formatTime(ended)),
                            style = type.labelBold, color = colors.ink)
                    }
                    Text(stringResource(R.string.walk_record_write_summary, routeSummary(route), state.photos.size),
                        style = type.caption, color = colors.inkSecondary)
                    Text(stringResource(R.string.walk_record_inspect_route), style = type.caption, color = colors.inkSecondary)
                    UnplacedPhotoNotice(placement)
                    if (state.photos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                            items(state.photos, key = { it.id }) { photo ->
                                WalkPhotoThumbnail(photo.uri, photo.title.ifBlank { stringResource(R.string.walk_photo) },
                                    Modifier.size(WalkLogTheme.sizes.pillSmall).clip(WalkLogTheme.shapes.chip).clickable {
                                        selectedId = if (selectedId == photo.id) null else photo.id
                                    }, WalkLogTheme.shapes.chip)
                            }
                        }
                    }
                }
                val selectedPhoto = state.photos.find { it.id == selectedId }
                if (selectedPhoto != null) {
                    RecordField(R.string.walk_record_photo_title, selectedPhoto.title, state.canEditDraft,
                        { viewModel.renamePhoto(selectedPhoto.id, it) }, singleLine = true)
                    RecordField(R.string.walk_record_photo_note, selectedPhoto.note, state.canEditDraft,
                        { viewModel.changePhotoNote(selectedPhoto.id, it) })
                    if (editing) PhotoStrip(state, selectedId, { selectedId = it }, viewModel::removePhoto, addPhotos, unplacedIds)
                }
                RecordField(R.string.walk_record_title, state.title, state.canEditDraft, viewModel::setTitle, singleLine = true)
                RecordField(R.string.walk_record_text, state.text, state.canEditDraft, viewModel::setText, height = WalkRecordDimensions.descriptionFieldHeight)
                TagPicker(state.tags, state.canEditDraft, viewModel::toggleTag)
                VisibilityPicker(state.visibility, state.canEditDraft, viewModel::setVisibility)
                var editPlace by rememberSaveable { mutableStateOf(state.place.isNotBlank()) }
                if (editPlace) RecordField(R.string.walk_record_place, state.place, state.canEditDraft, viewModel::setPlace, singleLine = true)
                else if (state.canEditDraft) Text(stringResource(R.string.walk_record_add_place),
                    Modifier.clickable { editPlace = true }.padding(vertical = spacing.s8), style = type.labelBold, color = colors.inkSecondary)
                if (editing && selectedPhoto == null) PhotoStrip(state, selectedId, { selectedId = it }, viewModel::removePhoto, addPhotos, unplacedIds)
                state.message?.let { Text(stringResource(it), color = colors.danger, style = type.label) }
                if (!state.signedIn) Text(stringResource(R.string.walk_record_sign_in), style = type.label, color = colors.inkSecondary)
            }
            val action = when {
                state.pendingRetry -> R.string.walk_retry
                editing -> R.string.link_save
                else -> R.string.link_register
            }
            if (state.saving) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            PillButton(
                stringResource(action), viewModel::save,
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = spacing.s12, bottom = spacing.s24),
                enabled = !state.saving && !state.importingPhotos && state.title.isNotBlank() &&
                    (editing || route.distanceMeters > 0) && state.signedIn,
            )
        }
    }
}

@Composable
private fun RecordHeader(step: Int, editing: Boolean, onBack: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    Row(Modifier.fillMaxWidth().height(WalkRecordDimensions.headerHeight).padding(end = spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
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

@Composable
private fun RecordTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    Box(Modifier.fillMaxHeight().selectable(selected, role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = WalkLogTheme.typography.labelBold, color = if (selected) colors.ink else colors.inkTertiary)
        if (selected) Box(Modifier.align(Alignment.BottomCenter).width(WalkRecordDimensions.tabUnderlineWidth).height(WalkLogTheme.spacing.s2).background(colors.ink))
    }
}

@Composable
private fun PhotoStrip(
    state: RecordUiState, selected: String?, select: (String) -> Unit,
    remove: (String) -> Unit, add: () -> Unit, unplacedIds: Set<String>,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val shapes = WalkLogTheme.shapes
    LazyRow(
        contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.s16, bottom = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
    ) {
        item {
            Column(
                Modifier.size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight).clip(shapes.chip).background(colors.hairline)
                    .border(WalkLogTheme.sizes.hairline, colors.inkTertiary, shapes.chip)
                    .clickable(enabled = state.canEditDraft && !state.importingPhotos && state.photos.size < MAX_WALK_PHOTOS, onClick = add),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.importingPhotos) CircularProgressIndicator(Modifier.size(WalkLogTheme.sizes.icon))
                else Icon(WalkLogIcons.Plus, null, Modifier.size(WalkRecordDimensions.addPhotoIconSize), tint = colors.ink)
                Text(stringResource(R.string.walk_record_add), style = WalkLogTheme.typography.labelBold, color = colors.ink)
            }
        }
        items(state.photos, key = { it.id }) { photo ->
            Box(
                Modifier.size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight).clip(shapes.chip).clickable { select(photo.id) }
                    .then(if (selected == photo.id) Modifier.border(WalkRecordDimensions.selectedPhotoBorder, colors.ink, shapes.chip) else Modifier),
            ) {
                WalkPhotoThumbnail(photo.uri, photo.title.ifBlank { stringResource(R.string.walk_photo) }, Modifier.fillMaxSize(), shapes.chip)
                if (photo.id in unplacedIds) {
                    Text(stringResource(R.string.walk_record_no_pin),
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(colors.ink).padding(spacing.s4),
                        color = colors.onDark, style = WalkLogTheme.typography.caption, textAlign = TextAlign.Center)
                }
                if (state.canEditDraft) {
                    IconButton({ remove(photo.id) }, Modifier.align(Alignment.TopEnd).size(WalkLogTheme.sizes.pillSmall)) {
                        Box(Modifier.size(WalkLogTheme.sizes.iconSmall).clip(shapes.pill).background(colors.ink), contentAlignment = Alignment.Center) {
                            Icon(WalkLogIcons.Close, stringResource(R.string.walk_record_remove_photo), Modifier.size(WalkRecordDimensions.removePhotoIconSize), tint = colors.onDark)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnplacedPhotoNotice(placement: PhotoPlacement, modifier: Modifier = Modifier) {
    if (placement.unplacedPhotos.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
        Text(stringResource(R.string.walk_record_unplaced_photos, placement.unplacedPhotos.size),
            style = WalkLogTheme.typography.labelBold, color = WalkLogTheme.colors.ink)
        Text(stringResource(R.string.walk_record_unplaced_reason),
            style = WalkLogTheme.typography.caption, color = WalkLogTheme.colors.inkSecondary)
    }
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

@Composable
private fun VisibilityPicker(value: Visibility, enabled: Boolean, onChange: (Visibility) -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val shape = WalkLogTheme.shapes.pill
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(R.string.walk_record_visibility), style = type.labelBold, color = colors.inkSecondary)
        Row(Modifier.fillMaxWidth().height(WalkRecordDimensions.visibilityHeight).clip(shape).background(colors.hairline).padding(WalkLogTheme.spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
            Visibility.entries.forEach { option ->
                val selected = option == value
                val public = option == Visibility.PUBLIC
                val tint = if (selected) colors.onDark else colors.inkSecondary
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .then(if (selected) Modifier.background(colors.ink) else Modifier)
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

@Composable
internal fun RecordDoneScreen(viewModel: RecordViewModel?, onClose: () -> Unit, onViewLog: (() -> Unit)?) {
    BackHandler(onBack = onClose)
    val current = viewModel?.state?.collectAsStateWithLifecycle()?.value
    val route = current?.route?.cutToFraction(current.range)
    val photos = current?.photos.orEmpty()
    val placement = route?.let { placePhotos(it, photos.map(RecordPhotoDraft::domainPhoto)) }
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
            if (route != null) Text(stringResource(R.string.walk_record_write_summary, routeSummary(route), photos.size),
                style = type.caption, color = colors.inkSecondary)
        }
        Spacer(Modifier.weight(.35f))
        PillButton(stringResource(if (onViewLog == null) R.string.action_close else R.string.link_view_log),
            onViewLog ?: onClose, Modifier.fillMaxWidth())
    }
}

@Composable
private fun rememberRecordPins(placement: PhotoPlacement, photos: List<RecordPhotoDraft>, selected: Int): List<WalkMapPin> =
    placement.pins.mapIndexed { index, pin ->
        val photo = photos.find { it.id == pin.photos.firstOrNull()?.id }
        key(index, photo?.uri) {
            WalkMapPin(index, pin.position, pin.photoCount, rememberWalkPhotoBitmap(photo?.uri), index == selected)
        }
    }

@Composable
private fun RecordField(label: Int, value: String, enabled: Boolean, onChange: (String) -> Unit,
    singleLine: Boolean = false, height: Dp = WalkRecordDimensions.titleFieldHeight) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(label), style = type.labelBold, color = colors.inkSecondary)
        BasicTextField(value, onChange, enabled = enabled, singleLine = singleLine,
            modifier = Modifier.fillMaxWidth().heightIn(min = height)
                .clip(WalkLogTheme.shapes.card).background(colors.surface).padding(spacing.s16),
            cursorBrush = SolidColor(colors.ink), textStyle = type.body.copy(color = colors.ink))
    }
}

@Composable
private fun routeSummary(route: WalkRoute): String =
    stringResource(R.string.walk_record_summary, route.distanceMeters / 1000, route.recordedMillis / 60_000, route.recordedMillis / 1000 % 60)

private fun formatTime(epochMillis: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
