package com.example.walklog.data.recording

import android.net.Uri
import com.example.walklog.data.DataException
import com.example.walklog.data.model.RoutePoint
import kotlinx.coroutines.flow.StateFlow

/** 폰 안에만 두는 하루치 직접 기록. 원본 경로는 서버에 올리지 않고, 로그를 등록할 때 고른 구간만 올린다. */
data class DayRecording(
    /** 그날 0시(기기 시간대)의 epoch 밀리초. */
    val dayStartMillis: Long,
    /** GPS가 준 그대로의 점. "기록하기"를 누를 때마다 segment가 하나씩 늘어난다. 튐 거르기는 domain에서 한다. */
    val points: List<RoutePoint>,
    val photos: List<RecordedPhoto>,
    /** 걸러서 남는 점이 있는지. 사진만 있는 날은 false 다. */
    val hasWalk: Boolean = summarizeRecordedDay(points) != null,
)

/** 기록 중에 미리 넣은 사진. 사진을 복사하지 않고 갤러리 사진을 가리킨다. 시각 · 위치는 고를 때 읽어 둔다. */
data class RecordedPhoto(
    val uri: Uri,
    val takenAt: Long?,
    val lat: Double?,
    val lng: Double?,
    /** 기록 중 지도의 위치 정하기에서 코스 위에 놓은 시각. 있으면 찍은 시각 · 위치 대신 이 시각의 코스 위 자리에 핀을 꽂는다. */
    val placedAt: Long? = null,
)

data class RecordingState(
    val recording: Boolean = false,
    /** 점도 사진도 없으면 null. 점이 있어도 걸러서 남는 것이 없을 수 있으니 길은 [DayRecording.hasWalk]로 본다. */
    val today: DayRecording? = null,
    val yesterday: DayRecording? = null,
    /** 기록 중일 때 지금 있는 동 이름(예: 망원동). 못 받으면 null. */
    val placeName: String? = null,
)

/**
 * 직접 기록. "기록하기"로 시작하고 "기록 멈추기"나 자정에 끝난다. 앱을 나가도 알림을 띄운 채 계속 기록한다.
 * 오늘 · 어제 기록만 보관하고, 그 전 것은 지운다. 어제 기록은 등록해도 남는다.
 * 실패는 모두 [DataException]이다.
 */
interface WalkRecordingRepository {
    val state: StateFlow<RecordingState>

    /**
     * 정확한 위치 권한은 화면에서 먼저 받아야 한다. 이미 기록 중이면 아무것도 하지 않는다. 오늘 기록이 있으면 새 조각으로 이어 붙인다.
     * 기록 중이 됐는지 돌려준다(이미 기록 중이었으면 true). 권한이 없거나 서비스를 못 띄우면 false 다.
     */
    fun start(): Boolean

    /**
     * 기록을 멈춘다. 그날 조각을 모두 걸러도 걸은 길이 없으면(0m, [RecordingStopOutcome]) 그날 점과 붙인 사진 연결을 지운다.
     * 갤러리 원본 사진은 지우지 않는다. [discardIfNoWalk]가 false 면 지우지 않는다(기록을 시작하다 실패해 멈출 때).
     * 자정에 저절로 멈출 때도 끝난 그날을 같은 기준으로 지운다.
     */
    fun stop(discardIfNoWalk: Boolean = true)

    /**
     * 로그아웃 · 계정 삭제 때 부른다. 기록 중이면 멈추고(알림도 내려간다) 이 기기에 남은 오늘 · 어제 기록(점 · 사진)을 모두 지운다.
     * 기록은 계정 구분 없이 기기에 하나라서, 지우지 않으면 다음에 로그인한 계정에 앞 계정 기록이 보인다.
     * [state]는 바로 빈 상태가 되고, 파일 지우기는 뒤에서 이어서 한다. 그 사이에 읽던 사진은 지운 뒤 기록에 붙이지 않는다.
     */
    fun stopAndClear()

    /**
     * 오늘 기록에 사진을 붙인다. 앱이 꺼져도 읽을 수 있게 계속 읽기 권한을 받아 둔다. 못 읽어서 빠진 장수를 돌려준다(이미 있던 사진은 빼지 않는다).
     * [placedAt]을 주면 새로 붙인 사진 모두에 코스 위에 놓은 시각으로 적는다. 그 시각이 오늘이 아니면(붙이는 사이 자정이 지남) 아무것도 붙이지 않는다.
     */
    suspend fun addPhotos(uris: List<Uri>, placedAt: Long? = null): Result<Int>

    /**
     * 로그 남기기 ②에서 코스 위에 놓은 자리를 그날 기록에도 적어, 기록 중 지도와 다음 ②가 같은 자리에 핀을 꽂게 한다.
     * [dayStartMillis] 날(오늘 · 어제) 기록에 같은 사진이 있으면 놓은 시각만 바꾸고, 없으면 [attach]일 때만 [addPhotos]처럼 붙인다.
     * 그날 기록이 없거나(지워짐) [placedAt]이 그날이 아니면 아무것도 하지 않는다.
     */
    suspend fun placePhotos(dayStartMillis: Long, uris: List<Uri>, placedAt: Long, attach: Boolean): Result<Unit>

    suspend fun removePhoto(uri: Uri): Result<Unit>
}
