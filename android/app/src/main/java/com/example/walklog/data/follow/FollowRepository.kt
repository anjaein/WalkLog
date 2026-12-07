package com.example.walklog.data.follow

import com.example.walklog.data.model.WalkLog
import com.example.walklog.domain.CourseProgress
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.remainingWalkMinutes
import kotlinx.coroutines.flow.StateFlow

enum class FollowStatus { LOADING, READY, MISSING, FAILED }

/** 지금 따라 걷는 코스 하나. [courseId]는 코스를 만든 로그 id 다. */
data class FollowSession(
    val courseId: String,
    val status: FollowStatus = FollowStatus.LOADING,
    val log: WalkLog? = null,
    val course: SharedCourse? = null,
    val mine: Boolean = false,
    val authorHandle: String? = null,
    val position: GeoPoint? = null,
    val progress: CourseProgress? = null,
) {
    val coveredMeters: Double get() = progress?.coveredDistanceMeters ?: 0.0
    val arrived: Boolean get() = progress?.hasArrived() == true
    val remainingMinutes: Int get() {
        val course = course ?: return 0
        return remainingWalkMinutes(log?.minutes ?: 0, course.distanceMeters, coveredMeters)
    }

    /** 코스를 불러오는 중이거나 걷는 중. 못 불러왔거나 도착했으면 false. */
    val walking: Boolean get() = (status == FollowStatus.LOADING || status == FollowStatus.READY) && !arrived
}

/**
 * 앱 전체에 하나뿐인 따라 걷기. 따라 걷기 화면을 떠나 다른 탭에 가도 이어지고, 홈 위젯 · 냅바 점도 이것을 본다.
 * 위치는 [allowLocation] 뒤, 앱이 앞에 있는 동안만 받는다. 도착하면 위치 받기를 멈추고, [end] 까지 도착한 채로 남는다.
 * 로그아웃하거나 다른 계정으로 바뀌면 [end] 없이도 끝난다.
 */
interface FollowRepository {
    /** 따라 걷지 않으면 null. */
    val session: StateFlow<FollowSession?>

    /** 이 코스를 따라 걷는다. 같은 코스를 걷는 중이면 그대로 이어 가고, 다른 코스면 그 따라 걷기를 끝내고 새로 시작한다. */
    fun open(courseId: String)

    /** 위치 권한을 받은 뒤 부른다. 코스를 아직 불러오는 중이면 다 불러온 뒤 위치를 받기 시작한다. */
    fun allowLocation()

    /** 앱이 화면 앞에 나오면 true, 뒤로 가면 false. 뒤에 있는 동안은 위치를 받지 않는다. */
    fun setForeground(foreground: Boolean)

    /** 그 코스를 따라 걷는 중일 때만 끝낸다. 다른 코스로 바뀐 뒤 남은 화면이 새 따라 걷기를 끝내지 않게 한다. */
    fun end(courseId: String)
}
