package com.example.walklog.feature.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.placePhotos
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkRecordDimensions
import kotlinx.coroutines.launch

@Composable
internal fun RecordCourseScreen(viewModel: RecordViewModel, editing: Boolean, onBack: () -> Unit, onSaved: (String) -> Unit,
    onSignIn: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val route = remember(state.route, state.range) { state.route.cutToFraction(state.range) }
    val placement = remember(route, state.photos) { placePhotos(route, state.photos.map(RecordPhotoDraft::domainPhoto)) }
    val unplaced = placement.unplacedPhotos.map { it.id }.toSet()
    var writing by rememberSaveable { mutableStateOf(editing) }
    var photosTab by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingPosition by rememberSaveable { mutableStateOf(false) }
    var choosingPhotos by rememberSaveable { mutableStateOf(false) }
    var movingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPoint by remember { mutableStateOf<RoutePoint?>(null) }
    var inspected by remember(route) { mutableStateOf<RoutePoint?>(null) }
    var selectImported by remember { mutableStateOf(false) }
    val selectedPin = placement.pins.indexOfFirst { pin -> pin.photos.any { it.id == selectedId } }
    val pins = rememberRecordPins(placement, state.photos, selectedPin, selectedId)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_WALK_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) { selectImported = true; viewModel.addPhotos(uris, pendingPoint) }
        choosingPhotos = false
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.loadPhotos() }
    val showLibrary = {
        choosingPosition = false
        choosingPhotos = true
        val media = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        val permissions = buildList {
            add(media)
            if (Build.VERSION.SDK_INT >= 29) add(Manifest.permission.ACCESS_MEDIA_LOCATION)
            if (Build.VERSION.SDK_INT >= 34) add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }
        if (permissions.any { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }) permission.launch(permissions.toTypedArray())
        else viewModel.loadPhotos()
    }
    val leave: () -> Unit = {
        when {
            state.saving -> Unit
            choosingPhotos -> choosingPhotos = false
            choosingPosition -> choosingPosition = false
            writing && !editing && !state.pendingRetry -> { writing = false; scope.launch { scroll.animateScrollTo(0) } }
            else -> onBack()
        }
    }
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    LaunchedEffect(state.importingPhotos, state.photos.size) {
        if (selectImported && !state.importingPhotos) {
            state.photos.lastOrNull()?.let { selectedId = it.id }; photosTab = true; selectImported = false
        }
    }
    BackHandler(onBack = leave)
    if (choosingPosition) {
        RecordPhotoPosition(viewModel, route, pendingPoint, leave) { point ->
            pendingPoint = point
            val existing = movingId
            if (existing != null) { viewModel.movePhoto(existing, point.position); choosingPosition = false; movingId = null }
            else showLibrary()
        }
        return
    }
    if (choosingPhotos) {
        RecordPhotoLibrary(state, pendingPoint, leave,
            onSystemPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onAdd = { photos -> selectImported = true; viewModel.addPhotos(photos, pendingPoint); choosingPhotos = false })
        return
    }
    val editCourse: () -> Unit = { if (route.startMillis != null) { writing = false; scope.launch { scroll.animateScrollTo(0) } } }
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        val expandedHeight = (maxHeight - WalkRecordDimensions.headerHeight - WalkRecordDimensions.editorFooterHeight -
            (if (photosTab) WalkRecordDimensions.photoPanelHeight else WalkRecordDimensions.coursePanelHeight))
            .coerceIn(WalkRecordDimensions.minMapHeight, WalkRecordDimensions.courseMapHeight)
        val mapHeight by animateDpAsState(if (writing) WalkRecordDimensions.routePreviewHeight else expandedHeight, label = "recordMap")
        Column(Modifier.fillMaxSize()) {
            RecordHeader(if (writing) 3 else 2, editing, leave)
            if (state.recording || state.recordingStarting) PillButton(stringResource(R.string.walk_record_pause_to_edit), viewModel::stopRecording,
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter), size = PillSize.SMALL, style = PillStyle.LINE)
            if (state.loading || !state.canEditLog) {
                if (state.loading) CircularProgressIndicator(Modifier.padding(spacing.gutter))
                state.message?.let { Text(stringResource(it), Modifier.padding(spacing.gutter), color = colors.danger) }
                if (!state.signedIn) PillButton(stringResource(R.string.walk_record_sign_in_action), onSignIn, Modifier.padding(spacing.gutter), style = PillStyle.LINE)
                return@Column
            }
            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                Box(Modifier.fillMaxWidth().height(mapHeight).then(if (writing) Modifier.padding(horizontal = spacing.gutter) else Modifier)) {
                    WalkRouteMap(route.segments.map { it.map(RoutePoint::position) }, Modifier.fillMaxSize(), pins = pins,
                        accent = colors.tomato, rounded = writing, showEmpty = false,
                        position = inspected?.position, preview = writing,
                        onMapClick = { point ->
                            inspected = route.pointNear(point)
                            if (photosTab) selectedId?.let { viewModel.movePhoto(it, point) }
                        }, onPinClick = { index ->
                            selectedId = placement.pins.getOrNull(index)?.photos?.firstOrNull()?.id; photosTab = true
                        }, onPinDrag = if (writing) null else { index, point ->
                            val group = placement.pins.getOrNull(index)?.photos.orEmpty()
                            val id = group.firstOrNull { it.id == selectedId }?.id ?: group.firstOrNull()?.id
                            id?.let { selectedId = it; photosTab = true; viewModel.movePhoto(it, point) }
                        })
                    if (writing) {
                        Box(Modifier.matchParentSize().clickable(onClick = editCourse))
                        PillButton(stringResource(R.string.walk_record_edit_course), editCourse,
                            Modifier.align(Alignment.BottomEnd).padding(spacing.s12), size = PillSize.SMALL, style = PillStyle.MUTED)
                    } else {
                        val time = inspected?.let { stringResource(R.string.walk_record_route_time, formatTime(it.timestampMillis)) }
                            ?: stringResource(R.string.walk_record_hour_range,
                                hourLabel(state.selectedStartedAt ?: hourFloor(checkNotNull(state.route.startMillis))),
                                hourLabel(state.selectedEndedAt ?: hourCeiling(checkNotNull(state.route.endMillis))))
                        Text(time, Modifier.padding(spacing.gutter).clip(WalkLogTheme.shapes.pill).background(colors.surface)
                            .padding(horizontal = spacing.s12, vertical = spacing.s6), style = type.labelBold)
                    }
                }
                AnimatedVisibility(!writing) {
                    Column(Modifier.fillMaxWidth().clip(WalkLogTheme.shapes.sheet).background(colors.surface)) {
                        Row(Modifier.fillMaxWidth().height(WalkRecordDimensions.tabRowHeight).padding(horizontal = spacing.gutter),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s20)) {
                            RecordTab(stringResource(R.string.walk_record_course_tab), !photosTab) { photosTab = false }
                            RecordTab(stringResource(R.string.walk_record_photos_tab, state.photos.size), photosTab) { photosTab = true }
                            Spacer(Modifier.weight(1f))
                            Text(routeSummary(route), style = type.caption, maxLines = 1)
                        }
                        HorizontalDivider(Modifier.padding(horizontal = spacing.gutter), color = colors.hairline)
                        if (photosTab) {
                            PhotoStrip(state, selectedId, { selectedId = it }, viewModel::removePhoto, {
                                movingId = null; pendingPoint = null; choosingPosition = true
                            }, unplaced)
                            if (selectedId != null) Text(stringResource(R.string.walk_record_move_photo),
                                Modifier.clickable {
                                    movingId = selectedId
                                    pendingPoint = state.photos.find { it.id == selectedId }?.placement
                                    choosingPosition = true
                                }.padding(horizontal = spacing.gutter, vertical = spacing.s8), style = type.labelBold)
                            Text(stringResource(R.string.walk_record_drag_hint), Modifier.padding(horizontal = spacing.gutter), style = type.caption, color = colors.inkSecondary)
                        } else {
                            RecordTimeline(state, viewModel, onPhoto = { selectedId = it; photosTab = true })
                        }
                        UnplacedPhotoNotice(placement, Modifier.padding(horizontal = spacing.gutter))
                    }
                }
                AnimatedVisibility(writing) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s16),
                        verticalArrangement = Arrangement.spacedBy(spacing.s16)) {
                        Text(stringResource(R.string.walk_record_write_summary, routeSummary(route), state.photos.size), style = type.caption, color = colors.inkSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                            items(state.photos, key = { it.id }) { photo ->
                                WalkPhotoThumbnail(photo.uri, photo.title, Modifier.size(WalkLogTheme.sizes.pillSmall)
                                    .clip(WalkLogTheme.shapes.chip).clickable { selectedId = if (selectedId == photo.id) null else photo.id })
                            }
                        }
                        state.photos.find { it.id == selectedId }?.let { photo ->
                            RecordField(R.string.walk_record_photo_title, photo.title, state.canEditDraft, { viewModel.renamePhoto(photo.id, it) }, singleLine = true)
                            RecordField(R.string.walk_record_photo_note, photo.note, state.canEditDraft, { viewModel.changePhotoNote(photo.id, it) })
                        }
                        RecordField(R.string.walk_record_title, state.title, state.canEditDraft, viewModel::setTitle, singleLine = true)
                        RecordField(R.string.walk_record_text, state.text, state.canEditDraft, viewModel::setText, height = WalkRecordDimensions.descriptionFieldHeight)
                        VisibilityPicker(state.visibility, state.canEditDraft, viewModel::setVisibility)
                        var editPlace by rememberSaveable { mutableStateOf(state.place.isNotBlank()) }
                        if (editPlace) RecordField(R.string.walk_record_place, state.place, state.canEditDraft, viewModel::setPlace, singleLine = true)
                        else Text(stringResource(R.string.walk_record_add_place), Modifier.clickable { editPlace = true }, style = type.labelBold)
                        if (!state.signedIn) PillButton(stringResource(R.string.walk_record_sign_in_action), onSignIn, Modifier.fillMaxWidth(), style = PillStyle.LINE)
                    }
                }
                state.message?.let { Text(stringResource(it), Modifier.padding(spacing.gutter), color = colors.danger, style = type.caption) }
            }
            if (state.saving) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            PillButton(stringResource(if (!writing) R.string.link_next else if (state.pendingRetry) R.string.walk_retry else if (editing) R.string.link_save else R.string.link_register),
                { if (writing) viewModel.save() else { writing = true; scope.launch { scroll.animateScrollTo(0) } } },
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = spacing.s12, bottom = spacing.s24),
                enabled = !state.saving && !state.importingPhotos && !state.recording && !state.recordingStarting && (editing || route.distanceMeters > 0) &&
                    (!writing || (state.title.isNotBlank() && state.signedIn)))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordTimeline(state: RecordUiState, model: RecordViewModel, onPhoto: (String) -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val route = state.route
    val start = route.startMillis ?: return
    if (route.elapsedMillis <= 0) return
    val windowStart = state.selectedStartedAt ?: hourFloor(start)
    val windowEnd = state.selectedEndedAt ?: hourCeiling(checkNotNull(route.endMillis))
    val windowLength = (windowEnd - windowStart).coerceAtLeast(1).toFloat()
    fun windowFraction(time: Long) = ((time - windowStart) / windowLength).coerceIn(0f, 1f)
    val from = start + (route.elapsedMillis * state.range.start).toLong()
    val to = start + (route.elapsedMillis * state.range.endInclusive).toLong()
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s12), verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(WalkRecordDimensions.timelinePhoto + spacing.s8)) {
            val density = LocalDensity.current
            val diameter = WalkRecordDimensions.timelinePhoto
            val width = with(density) { (maxWidth - diameter).toPx() }
            val groups = state.photos.filter { it.domainPhoto().capturedAtMillis?.let { time -> time in windowStart..windowEnd } == true }
                .sortedBy { it.domainPhoto().capturedAtMillis }.fold(mutableListOf<MutableList<RecordPhotoDraft>>()) { groups, photo ->
                    val last = groups.lastOrNull()
                    val previous = last?.firstOrNull()?.domainPhoto()?.capturedAtMillis
                    if (previous != null && kotlin.math.abs(windowFraction(previous) - windowFraction(checkNotNull(photo.domainPhoto().capturedAtMillis))) < .08f)
                        last.add(photo)
                    else groups.add(mutableListOf(photo))
                    groups
                }
            groups.forEach { group ->
                val photo = group.first()
                Box(Modifier.offset { IntOffset((width * windowFraction(checkNotNull(photo.domainPhoto().capturedAtMillis))).toInt(), 0) }
                    .size(diameter).clickable { onPhoto(photo.id) }) {
                    WalkPhotoThumbnail(photo.uri, photo.title, Modifier.fillMaxSize().clip(WalkLogTheme.shapes.pill))
                    if (group.size > 1) Text(stringResource(R.string.walk_record_more_photos, group.size - 1), Modifier.align(Alignment.TopEnd).clip(WalkLogTheme.shapes.pill).background(colors.ink),
                        color = colors.onDark, style = WalkLogTheme.typography.caption)
                }
            }
        }
        RangeSlider(value = windowFraction(from)..windowFraction(to),
            onValueChange = { value -> model.setRange((((windowStart - start).toDouble() + value.start.toDouble() * windowLength) / route.elapsedMillis).toFloat()..
                (((windowStart - start).toDouble() + value.endInclusive.toDouble() * windowLength) / route.elapsedMillis).toFloat()) }, valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = colors.ink, activeTrackColor = colors.tomato, inactiveTrackColor = colors.hairline))
        val selected = route.cutToFraction(state.range)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(selected.startMillis?.let(::formatTime).orEmpty(), style = WalkLogTheme.typography.numberMeta)
            Text(selected.endMillis?.let(::formatTime).orEmpty(), style = WalkLogTheme.typography.numberMeta)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(windowStart), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
            Text(formatTime(windowEnd), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
            PillButton(stringResource(R.string.walk_record_recommend), model::recommendRange, size = PillSize.SMALL)
            PillButton(stringResource(R.string.walk_record_first_photo), { model.photoBoundary(true) }, size = PillSize.SMALL, style = PillStyle.LINE, enabled = state.photos.isNotEmpty())
            PillButton(stringResource(R.string.walk_record_last_photo), { model.photoBoundary(false) }, size = PillSize.SMALL, style = PillStyle.LINE, enabled = state.photos.isNotEmpty())
        }
    }
}

@Composable
private fun RecordPhotoPosition(model: RecordViewModel, route: WalkRoute, initial: RoutePoint?, onBack: () -> Unit, onChoose: (RoutePoint) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var point by remember { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        RecordHeader(2, false, onBack)
        BasicTextField(query, { query = it; model.findAddress(it) }, Modifier.fillMaxWidth().padding(horizontal = spacing.gutter)
            .clip(WalkLogTheme.shapes.pill).background(colors.surface).padding(spacing.s16), singleLine = true,
            textStyle = WalkLogTheme.typography.body.copy(color = colors.ink), decorationBox = { input ->
                if (query.isBlank()) Text(stringResource(R.string.walk_record_search_address), style = WalkLogTheme.typography.body, color = colors.inkTertiary)
                input()
            })
        if (state.addressLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (query.isNotBlank()) {
            Column(Modifier.heightIn(max = WalkRecordDimensions.addressResultsHeight).verticalScroll(rememberScrollState())) {
                if (!state.addressLoading && state.addresses.isEmpty()) Text(stringResource(R.string.walk_record_address_empty), Modifier.padding(spacing.gutter))
                state.addresses.forEach { address ->
                    Column(Modifier.fillMaxWidth().clickable { point = route.pointNear(address.position, Double.MAX_VALUE); query = "" }
                        .padding(horizontal = spacing.gutter, vertical = spacing.s12)) {
                        Text(address.title, style = WalkLogTheme.typography.labelBold)
                        Text(address.address, style = WalkLogTheme.typography.caption, color = colors.inkSecondary)
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            val mapDescription = stringResource(R.string.walk_record_position_map)
            WalkRouteMap(route.segments.map { it.map(RoutePoint::position) }, Modifier.fillMaxSize().semantics { contentDescription = mapDescription }, rounded = false,
                position = point?.position, accent = colors.tomato, showEmpty = false,
                onMapClick = { point = route.pointNear(it, Double.MAX_VALUE) })
            point?.let { Text(formatTime(it.timestampMillis), Modifier.align(Alignment.TopCenter).padding(spacing.s16)
                .clip(WalkLogTheme.shapes.pill).background(colors.surface).padding(spacing.s8), style = WalkLogTheme.typography.numberMeta) }
        }
        Text(stringResource(R.string.walk_record_choose_position), Modifier.padding(spacing.gutter), style = WalkLogTheme.typography.label)
        PillButton(stringResource(R.string.walk_record_insert_here), { point?.let(onChoose) }, Modifier.fillMaxWidth().padding(spacing.gutter), enabled = point != null)
    }
}

@Composable
private fun RecordPhotoLibrary(state: RecordUiState, point: RoutePoint?, onBack: () -> Unit, onSystemPicker: () -> Unit, onAdd: (List<android.net.Uri>) -> Unit) {
    var selected by remember { mutableStateOf(listOf<Long>()) }
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val near = state.library.filter { point != null && kotlin.math.abs(it.takenAt - point.timestampMillis) <= 600_000 }
    val ordered = near + state.library.filterNot { it in near }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(WalkLogIcons.Back, stringResource(R.string.action_back)) }
            Text(stringResource(R.string.walk_record_pick_photos), style = WalkLogTheme.typography.title)
        }
        Text(stringResource(R.string.walk_record_near_time, point?.timestampMillis?.let(::formatTime).orEmpty()), Modifier.padding(spacing.gutter), style = WalkLogTheme.typography.labelBold)
        if (state.libraryLoading) CircularProgressIndicator(Modifier.padding(spacing.gutter))
        if (ordered.isEmpty() && !state.libraryLoading) Text(stringResource(R.string.walk_record_library_empty), Modifier.padding(spacing.gutter))
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.weight(1f).padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(WalkRecordDimensions.photoGridGap), verticalArrangement = Arrangement.spacedBy(WalkRecordDimensions.photoGridGap)) {
            items(ordered, key = { it.id }) { photo ->
                val index = selected.indexOf(photo.id)
                Box(Modifier.aspectRatio(1f).clip(WalkLogTheme.shapes.chip).clickable {
                    selected = if (index >= 0) selected - photo.id else if (selected.size < MAX_WALK_PHOTOS - state.photos.size) selected + photo.id else selected
                }) {
                    WalkPhotoThumbnail(photo.uri, stringResource(R.string.walk_photo), Modifier.fillMaxSize())
                    Text(formatTime(photo.takenAt), Modifier.align(Alignment.BottomStart).background(colors.ink).padding(spacing.s4),
                        color = colors.onDark, style = WalkLogTheme.typography.caption)
                    if (index >= 0) Text((index + 1).toString(), Modifier.align(Alignment.TopEnd).padding(spacing.s4)
                        .clip(WalkLogTheme.shapes.pill).background(colors.ink).padding(spacing.s8), color = colors.onDark, style = WalkLogTheme.typography.labelBold)
                }
            }
        }
        PillButton(stringResource(R.string.walk_record_system_picker), onSystemPicker, Modifier.fillMaxWidth().padding(horizontal = spacing.gutter), size = PillSize.SMALL, style = PillStyle.GHOST)
        PillButton(stringResource(R.string.walk_record_add_count, selected.size), { onAdd(selected.mapNotNull { id -> state.library.find { it.id == id }?.uri }) },
            Modifier.fillMaxWidth().padding(spacing.gutter), enabled = selected.isNotEmpty())
    }
}

private fun hourLabel(time: Long): String = java.text.SimpleDateFormat("H", java.util.Locale.KOREA).format(java.util.Date(time))
