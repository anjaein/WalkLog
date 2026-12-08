package com.example.walklog.feature.photomap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.follow.FollowRepository
import com.example.walklog.data.follow.FollowSession
import com.example.walklog.data.follow.FollowStatus
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.photoFor
import com.example.walklog.domain.CourseProgress
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.roundToTenMeters
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

internal data class FollowPhoto(val url: String, val timeText: String?, val distanceMeters: Double, val pin: Int)

internal data class FollowUiState(
    val loading: Boolean = true,
    val message: Int? = null,
    val course: SharedCourse? = null,
    val mine: Boolean = false,
    val remainingMinutes: Int = 0,
    val photos: List<FollowPhoto> = emptyList(),
    val pinPhotoUrls: List<String?> = emptyList(),
    val position: GeoPoint? = null,
    val progress: CourseProgress? = null,
    // 이 코스의 따라 걷기가 화면 밖에서 끝났거나 다른 코스로 바뀌었다. 화면은 지도 탭 첫 화면으로 빠진다
    val ended: Boolean = false,
) {
    val coveredMeters: Double get() = progress?.coveredDistanceMeters ?: 0.0
    val remainingMeters: Double get() = (course?.distanceMeters ?: 0.0) - coveredMeters
    val arrived: Boolean get() = progress?.hasArrived() == true

    /** 코스에서 벗어나 있으면 코스까지 거리. 벗어난 동안은 진행 거리가 멈추므로 다음 사진까지 대신 이것을 보여 준다. */
    val metersToCourse: Double? get() = progress?.takeIf { it.isOffCourse }?.distanceToCourseMeters

    fun isPassed(photo: FollowPhoto): Boolean = course?.hasPassed(photo.distanceMeters, coveredMeters) == true

    /** 아직 지나지 않은 첫 사진. 다 지났으면 -1. */
    val nextPhoto: Int get() = photos.indexOfFirst { !isPassed(it) }

    fun metersAhead(photo: FollowPhoto): Int = roundToTenMeters(photo.distanceMeters - coveredMeters).coerceAtLeast(MIN_AHEAD_METERS)

    val metersToFinish: Int get() = roundToTenMeters(remainingMeters)
}

// 사진 바로 앞이어도 '0 m 앞'이 아니라 10 m 앞으로 보여 준다(프로토타입과 같음)
private const val MIN_AHEAD_METERS = 10

/** 따라 걷기 자체(코스 불러오기 · 위치 받기)는 [FollowRepository]가 앱 범위에서 하고, 여기서는 화면 모양으로만 바꾼다. */
internal class FollowViewModel(private val follow: FollowRepository, private val courseId: String) : ViewModel() {
    init {
        follow.open(courseId)
    }

    val state: StateFlow<FollowUiState> = follow.session
        .scan(FollowUiState()) { last, session ->
            if (session?.courseId == courseId) session.toFollowState(last) else last.copy(ended = true)
        }
        .drop(1)
        .stateIn(viewModelScope, SharingStarted.Eagerly, follow.session.value.let { session ->
            if (session?.courseId == courseId) session.toFollowState(FollowUiState()) else FollowUiState(ended = true)
        })

    /** 위치 권한을 받은 뒤 부른다. */
    fun start() = follow.allowLocation()

    /** 그만 걷기. */
    fun stop() = follow.end(courseId)
}

// 사진 목록은 코스가 바뀔 때만 다시 만든다. 위치가 들어올 때마다 만들지 않는다
private fun FollowSession.toFollowState(last: FollowUiState): FollowUiState {
    val log = log
    val course = course
    val base = when {
        status == FollowStatus.MISSING -> FollowUiState(loading = false, message = R.string.walk_course_empty)
        status == FollowStatus.FAILED -> FollowUiState(loading = false, message = R.string.walk_course_load_failed)
        log == null || course == null -> FollowUiState()
        last.course === course -> last.copy(ended = false)
        else -> log.toFollowState(course)
    }
    return base.copy(mine = mine, remainingMinutes = remainingMinutes, position = position, progress = progress)
}

private fun WalkLog.toFollowState(course: SharedCourse): FollowUiState {
    val timeZone = TimeZone.getDefault()
    val photos = course.pins.flatMapIndexed { index, pin ->
        pin.photos.mapNotNull { photoFor(it) }.map { photo ->
            FollowPhoto(photo.url, photo.takenAt?.let { clockText(it, timeZone) }, course.pinDistancesMeters[index], index)
        }
    }.sortedBy(FollowPhoto::distanceMeters)
    return FollowUiState(
        loading = false,
        course = course,
        photos = photos,
        pinPhotoUrls = course.pins.map { pin -> pin.photos.firstNotNullOfOrNull { photoFor(it) }?.url },
    )
}

private fun clockText(millis: Long, timeZone: TimeZone): String {
    val calendar = Calendar.getInstance(timeZone, Locale.ROOT).apply { timeInMillis = millis }
    return String.format(Locale.ROOT, "%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
}
