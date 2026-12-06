package com.example.walklog.feature.photomap

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.example.walklog.ui.theme.WalkMapDimensions
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
internal fun FollowScreen(viewModel: FollowViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val requestLocation = rememberLocationPermissionRequest(onGranted = viewModel::start, onDenied = viewModel::locationDenied)
    FollowContent(state, onBack, requestLocation, viewModel::pause, viewModel::reload)
}

@Composable
internal fun FollowContent(state: FollowUiState, onBack: () -> Unit, onStart: () -> Unit, onPause: () -> Unit, onRetry: () -> Unit) {
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    val spacing = WalkLogTheme.spacing
    val mapDescription = stringResource(R.string.walk_follow_map)
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectedPin by rememberSaveable { mutableStateOf<Int?>(null) }
    val course = state.course
    val progress = state.progress
    val fraction = progress?.fraction ?: 0.0
    val covered = progress?.coveredDistanceMeters ?: 0.0
    val nextPhoto = remember(course, covered) {
        course?.pins?.mapNotNull { pin ->
            val distance = course.geometry.project(pin.position)?.distanceAlongRouteMeters ?: return@mapNotNull null
            if (distance < covered) null else pin to distance
        }?.minByOrNull { it.second }
    }
    val focusedPin = course?.pins?.getOrNull(selectedPin ?: -1) ?: nextPhoto?.first
    val focusedPhoto = focusedPin?.photos?.firstOrNull()
    val photo = focusedPhoto?.id?.toIntOrNull()?.let(state.photos::getOrNull)
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.mapLand)) {
        val sheetMaxHeight = maxHeight * WalkMapDimensions.followSheetMaxFraction
        val pins = course?.let { rememberCoursePins(it, state.photos, selectedPin) }.orEmpty()
        WalkRouteMap(
            course?.routeSegments.orEmpty(),
            Modifier.fillMaxSize().padding(bottom = if (expanded) WalkMapDimensions.followExpandedSheetSpace else WalkMapDimensions.followCollapsedSheetSpace)
                .semantics { contentDescription = mapDescription },
            pins = pins, rounded = false, showEmpty = false,
            previewMapOffset = WalkMapDimensions.followArtworkTop,
            topInset = WalkMapDimensions.overlayTopInset, bottomInset = WalkMapDimensions.followRouteInset,
            coveredMeters = covered, onPinClick = { selectedPin = it; expanded = true },
        )
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = spacing.s12, end = spacing.gutter)) {
            MapViewToggle(true) { if (!it) onBack() }
        }
        MapBottomSheet(Modifier.align(Alignment.BottomCenter).heightIn(max = sheetMaxHeight), onHandle = { expanded = !expanded }, onExpand = { expanded = it }) {
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
                if (state.loading) CircularProgressIndicator()
                state.message?.let { Text(stringResource(it), color = colors.danger, style = type.label) }
                if (course == null) {
                    if (!state.loading) PillButton(stringResource(R.string.walk_retry), onRetry)
                    PillButton(stringResource(R.string.action_back), onBack, style = PillStyle.LINE)
                } else {
                    Text(course.title, style = type.caption, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                            val remaining = progress?.remainingDistanceMeters ?: course.distanceMeters
                            Text(stringResource(R.string.walk_follow_km, remaining / 1000), style = type.numberBig, color = colors.ink)
                            val eta = ceil(state.minutes * (1 - fraction)).toInt()
                            Text(stringResource(R.string.walk_follow_remaining, eta), Modifier.padding(bottom = spacing.s2),
                                style = type.labelBold, color = colors.ink)
                        }
                        if (state.tracking) {
                            PillButton(stringResource(R.string.link_stop_walking), { onPause(); onBack() }, size = PillSize.MEDIUM, style = PillStyle.MUTED)
                        } else {
                            PillButton(stringResource(R.string.link_start), onStart, size = PillSize.MEDIUM)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
                        photo?.let { WalkPhotoThumbnail(it.url.toUri(), it.title.orEmpty(), Modifier.size(WalkMapDimensions.followPhotoThumbnail), WalkLogTheme.shapes.pill) }
                        val status = when {
                            progress?.isOffCourse == true -> stringResource(R.string.walk_follow_distance_to_route, progress.distanceToCourseMeters.roundToInt())
                            state.rejoined -> stringResource(R.string.walk_follow_rejoined)
                            fraction >= 1 -> stringResource(R.string.walk_follow_arrived)
                            nextPhoto != null -> stringResource(R.string.walk_follow_next_photo, (nextPhoto.second - covered).roundToInt())
                            state.tracking && progress == null -> stringResource(R.string.walk_follow_waiting)
                            !state.tracking && progress == null -> stringResource(R.string.walk_follow_ready)
                            !state.tracking -> stringResource(R.string.walk_follow_paused)
                            else -> stringResource(R.string.walk_follow_percentage, (fraction * 100).roundToInt())
                        }
                        Text(status, style = type.caption, color = if (progress?.isOffCourse == true) colors.danger else colors.inkSecondary)
                    }
                    if (progress != null) Text(
                        stringResource(R.string.walk_follow_progress, (fraction * 100).roundToInt(), progress.remainingDistanceMeters.roundToInt()),
                        style = type.caption, color = colors.inkSecondary,
                    )
                    if (expanded && focusedPin != null) key(focusedPin) {
                        val photos = focusedPin.photos.mapNotNull { it.id.toIntOrNull()?.let(state.photos::getOrNull) }
                        if (photos.isNotEmpty()) {
                            val pager = rememberPagerState { photos.size }
                            HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = spacing.s8) { page ->
                                val item = photos[page]
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
                                    WalkPhotoThumbnail(item.url.toUri(), stringResource(R.string.walk_follow_photo_description, page + 1, photos.size, item.title.orEmpty()),
                                        Modifier.fillMaxWidth().height(WalkMapDimensions.followPhotoHeight),
                                        resolution = WalkMapDimensions.followPhotoResolution)
                                    item.title?.let { Text(it, style = type.subhead) }
                                    item.note?.let { Text(it, style = type.label, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                            Text(stringResource(R.string.walk_follow_photo_page, pager.currentPage + 1, photos.size),
                                style = type.labelBold, color = colors.inkSecondary)
                        }
                    }
                }
            }
        }
    }
}
