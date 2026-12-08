package com.example.walklog.feature.photomap

import com.example.walklog.data.recording.RecordingState
import com.example.walklog.data.recording.RecordingStopOutcome
import com.example.walklog.data.recording.stopOutcome
import com.example.walklog.data.recording.walkedRoute
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.PhotoPlacement
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.placePhotos
import com.example.walklog.feature.record.RecordPhotoDraft
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.byTime
import com.example.walklog.feature.record.recordingAction
import com.example.walklog.feature.record.toDraft

/**
 * 지도 탭의 직접 기록. 걸은 시간 · 사진은 기록 중이 아니어도 오늘 기록에서 채워 시트 '오늘' 줄에 쓴다.
 * 길 · 사진 자리는 기록 화면에서만 그리므로 기록 중일 때만 채운다.
 */
internal data class MapRecordingUiState(
    val action: RecordingAction = RecordingAction.TODAY_LOG,
    val route: WalkRoute = cleanGpsRoute(emptyList()),
    /** 로그 남기기 ②와 같은 사진 칸. 보이는 시각 순이고, 시각을 모르는 사진은 뒤로. */
    val photos: List<RecordPhotoDraft> = emptyList(),
    val placement: PhotoPlacement = PhotoPlacement(emptyList(), emptyList()),
    val walkedMillis: Long = 0,
    /** 오늘 0시. 위치 정하기의 사진 고르기가 오늘 사진을 보여 줄 때 쓴다. 오늘 기록이 아직 없으면 null. */
    val dayStartMillis: Long? = null,
    /** 오늘 걸러서 남는 길이나 사진이 있는지(홈 · 오늘의 로그와 같은 기준). */
    val walkedToday: Boolean = false,
    val addingPhotos: Boolean = false,
    val message: Int? = null,
    val stopOutcome: RecordingStopOutcome = RecordingStopOutcome.DROPS_NO_WALK,
) {
    val recording: Boolean get() = action == RecordingAction.STOP
    val position: GeoPoint? get() = route.segments.lastOrNull()?.lastOrNull()?.position
}

/** 오늘 걸은 기록이 있는지: 거리가 있거나 사진만 붙어 있어도 걸은 날로 본다. */
internal fun walkedToday(distanceMeters: Double, photoCount: Int): Boolean = distanceMeters > 0.0 || photoCount > 0

internal fun RecordingState.toMapRecording(addingPhotos: Boolean, message: Int?): MapRecordingUiState {
    val action = recordingAction()
    val stopOutcome = stopOutcome()
    val day = today ?: return MapRecordingUiState(action = action, addingPhotos = addingPhotos, message = message, stopOutcome = stopOutcome)
    val route = day.walkedRoute()
    val photos = day.photos.map { it.toDraft() }.byTime()
    val walked = MapRecordingUiState(
        action = action,
        photos = photos,
        walkedMillis = route.recordedMillis,
        dayStartMillis = day.dayStartMillis,
        walkedToday = walkedToday(route.distanceMeters, photos.size),
        addingPhotos = addingPhotos,
        message = message,
        stopOutcome = stopOutcome,
    )
    if (action != RecordingAction.STOP) return walked
    // 로그 남기기 ②와 같은 규칙: 코스 위에 놓은 시각이 있으면 그 시각의 코스 위 자리, 없으면 찍은 시각 · 위치로 핀을 꽂는다
    return walked.copy(route = route, placement = placePhotos(route, photos.map(RecordPhotoDraft::domainPhoto)))
}
