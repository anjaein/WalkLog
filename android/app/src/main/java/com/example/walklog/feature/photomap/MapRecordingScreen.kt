package com.example.walklog.feature.photomap

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import com.example.walklog.R
import com.example.walklog.data.recording.walkedHoursAndMinutes
import com.example.walklog.feature.record.CardReveal
import com.example.walklog.feature.record.MAX_WALK_PHOTOS
import com.example.walklog.feature.record.RecordCourseMap
import com.example.walklog.feature.record.RecordPanel
import com.example.walklog.feature.record.RecordPhotoDraft
import com.example.walklog.feature.record.RecordPhotoStrip
import com.example.walklog.feature.record.RecordPlaceFlow
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.RevealPhotoCard
import com.example.walklog.feature.record.initialPlaceTime
import com.example.walklog.feature.record.rememberRecordCourseState
import com.example.walklog.ui.components.HideNavBar
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkMapDimensions

/**
 * 기록 중인 지도 탭: 코스 다이얼 · 보기 전환 없이 오늘 기록만. 시트 아래에는 코스 카드 대신 미리 넣은 사진 줄.
 * 지도 · 핀 고르기 · 핀 끌기 · 위치 정하기 판 · 사진 줄은 로그 남기기 ②와 같은 것을 쓰고, 시트 머리 · 버튼만 다르다.
 */
@Composable
internal fun MapRecordingScreen(
    state: MapRecordingUiState,
    onStop: () -> Unit,
    onAddPhotos: (List<Uri>) -> Unit,
    onAddPlacedPhotos: (List<Uri>, Long) -> Unit,
    onRemovePhoto: (Uri) -> Unit,
    onMovePhotos: (List<Uri>, Long) -> Unit,
    panel: RecordPanel,
    onPanel: (RecordPanel) -> Unit,
    placeTime: Long?,
    onPlaceTime: (Long) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val route = state.route
    var expanded by rememberSaveable { mutableStateOf(true) }
    // 고른 사진들(핀 하나에 여러 장일 수 있다)
    var picked by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var reveal by remember { mutableStateOf<CardReveal?>(null) }
    val strip = rememberLazyListState()
    RevealPhotoCard(strip, state.photos, reveal)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_WALK_PHOTOS)) {
        onAddPhotos(it)
    }
    // 첫 위치를 받기 전에는 핀을 놓을 길이 없어서, 예전처럼 사진만 골라 붙이고 핀은 찍은 시각 · 위치로 꽂는다
    val addPhotos = {
        val time = route.initialPlaceTime()
        if (time == null) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            onPlaceTime(time)
            onPanel(RecordPanel.PLACE)
        }
    }
    val select: (List<String>, Boolean) -> Unit = { ids, scroll ->
        picked = if (ids.toSet() == picked.toSet()) emptyList() else ids
        if (scroll && picked.isNotEmpty()) reveal = CardReveal(ids.first(), center = true)
    }
    val placing = panel != RecordPanel.NONE
    HideNavBar(placing)
    val course = rememberRecordCourseState(placing)
    var screenBounds by remember { mutableStateOf<Rect?>(null) }
    var mapBounds by remember { mutableStateOf<Rect?>(null) }
    val box = mapBounds?.let { map -> screenBounds?.let { map.translate(-it.topLeft) } }
    val selectedPin = state.placement.pins.indexOfFirst { pin -> pin.photos.any { it.id in picked } }

    Box(Modifier.fillMaxSize().background(colors.mapLand).onGloballyPositioned { screenBounds = it.boundsInRoot() }) {
        RecordCourseMap(
            course, route, state.placement, state.photos, selectedPin,
            onPinClick = { ids ->
                expanded = true
                select(ids, true)
            },
            onMapClick = { if (picked.isNotEmpty()) picked = emptyList() },
            onMove = { ids, at -> onMovePhotos(state.photos.filter { it.id in ids }.map(RecordPhotoDraft::uri), at) },
            modifier = Modifier.fillMaxSize()
                .padding(bottom = if (expanded) WalkMapDimensions.expandedSheetSpace else WalkMapDimensions.collapsedSheetSpace)
                .onGloballyPositioned { mapBounds = it.boundsInRoot() },
            dimOthers = picked.isNotEmpty(),
            dragEnabled = !placing,
            position = state.position,
            topInset = WalkMapDimensions.overlayTopInset,
            bottomInset = if (expanded) WalkMapDimensions.expandedRouteInset else WalkMapDimensions.collapsedRouteInset,
            bleed = course.bleed(box, screenBounds?.size),
        )
        MapBottomSheet(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = 1f - course.shown.value }, onHandle = { expanded = !expanded }) {
            MapTodayRow(todaySummary(state)) { TodayLogPill(RecordingAction.STOP, onStop) }
            if (expanded) {
                HorizontalDivider(Modifier.padding(horizontal = spacing.gutter).padding(top = spacing.s4), color = colors.hairline)
                // 위는 선 아래 16 + 4 (.mp-rphotos · .rc-cards), 아래는 8 + 냅바 위 16 (.nav-space)
                RecordPhotoStrip(
                    state.photos, picked.toSet(), { select(listOf(it), false) },
                    onRemove = { onRemovePhoto(it.uri) }, onAdd = addPhotos,
                    canAdd = true, adding = state.addingPhotos,
                    contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.s8, bottom = spacing.s8 + spacing.s16),
                    listState = strip,
                )
                state.message?.let {
                    Text(stringResource(it), Modifier.padding(horizontal = spacing.gutter), color = colors.danger,
                        style = WalkLogTheme.typography.label)
                }
            }
        }
        RecordPlaceFlow(
            panel, onPanel, route, course.projection, course.camera,
            mapOrigin = box?.topLeft ?: Offset.Zero,
            placeTime = placeTime, onPlaceTime = onPlaceTime,
            dayStartMillis = state.dayStartMillis, isYesterday = false,
            excluded = state.photos.map(RecordPhotoDraft::uri).toSet(),
            remaining = (MAX_WALK_PHOTOS - state.photos.size).coerceAtLeast(0),
            onPicked = onAddPlacedPhotos,
        )
    }
}

/** 시트 '오늘' 줄 요약: '38분 걸음 · 사진 3', 한 시간을 넘으면 '1시간 12분 걸음 · 사진 3'. */
@Composable
internal fun todaySummary(state: MapRecordingUiState): String {
    val (hours, minutes) = walkedHoursAndMinutes(state.walkedMillis)
    return if (hours > 0) stringResource(R.string.walk_map_today_summary_hours, hours, minutes, state.photos.size)
    else stringResource(R.string.walk_map_today_summary, minutes, state.photos.size)
}
