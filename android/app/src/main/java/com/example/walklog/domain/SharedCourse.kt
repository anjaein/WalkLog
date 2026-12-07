package com.example.walklog.domain

import kotlin.math.roundToInt

data class SharedCoursePhoto(val id: String, val title: String?, val description: String?)

data class SharedCoursePin(val position: GeoPoint, val photos: List<SharedCoursePhoto>) {
    val photoCount: Int get() = photos.size
}

class SharedCourse internal constructor(
    val sourceLogId: String,
    val title: String,
    val routeSegments: List<List<GeoPoint>>,
    val pins: List<SharedCoursePin>,
) {
    internal val geometry = RouteGeometry(routeSegments)
    val distanceMeters: Double get() = geometry.distanceMeters

    val pinDistancesMeters: List<Double> by lazy {
        pins.map { geometry.project(it.position)?.distanceAlongRouteMeters ?: 0.0 }
    }

    /** 길을 따라 [distanceAlongMeters] 지점을 지났는지. 그 지점 바로 앞(코스 길이의 0.2%)에 선 것도 지난 것으로 본다. */
    fun hasPassed(distanceAlongMeters: Double, coveredMeters: Double): Boolean =
        distanceAlongMeters <= coveredMeters + distanceMeters * PASSED_MARGIN_FRACTION
}

private const val PASSED_MARGIN_FRACTION = 0.002

fun roundToTenMeters(meters: Double): Int = (meters.coerceAtLeast(0.0) / 10.0).roundToInt() * 10

fun buildSharedCourse(
    sourceLogId: String,
    title: String,
    route: WalkRoute,
    photos: List<WalkPhoto> = emptyList(),
    photoSettings: PhotoPlacementSettings = PhotoPlacementSettings(),
): SharedCourse? {
    require(sourceLogId.isNotBlank())
    require(title.isNotBlank())
    if (route.distanceMeters <= 0.0) return null

    val pins = placePhotos(route, photos, photoSettings).pins.map { pin ->
        SharedCoursePin(
            position = pin.position,
            photos = pin.photos.map { SharedCoursePhoto(it.id, it.title, it.description) },
        )
    }
    return SharedCourse(
        sourceLogId = sourceLogId,
        title = title,
        routeSegments = route.segments.map { segment -> segment.map(RoutePoint::position) },
        pins = pins,
    )
}

data class CourseFollowSettings(
    val leaveDistanceMeters: Double = 35.0,
    val rejoinDistanceMeters: Double = 25.0,
    // GPS 오차 때문에 끝점에 딱 맞게 투영되는 일은 드물어서, 이만큼 남으면 도착으로 본다
    val arrivalDistanceMeters: Double = 10.0,
) {
    init {
        require(leaveDistanceMeters.isFinite() && leaveDistanceMeters > 0.0)
        require(rejoinDistanceMeters.isFinite() && rejoinDistanceMeters in 0.0..leaveDistanceMeters)
        require(arrivalDistanceMeters.isFinite() && arrivalDistanceMeters >= 0.0)
    }
}

@ConsistentCopyVisibility
data class CourseProgress internal constructor(
    val fraction: Double,
    val coveredDistanceMeters: Double,
    val remainingDistanceMeters: Double,
    val distanceToCourseMeters: Double,
    val isOffCourse: Boolean,
    // 처음 코스 위에 잡힌 지점. 그 뒤로 걸은 만큼이 있어야 도착으로 본다
    internal val startDistanceMeters: Double? = null,
) {
    // 끝 근처에서 따라 걷기를 열었다고 바로 도착 처리하지 않는다
    fun hasArrived(settings: CourseFollowSettings = CourseFollowSettings()): Boolean {
        val start = startDistanceMeters ?: return false
        return !isOffCourse && remainingDistanceMeters <= settings.arrivalDistanceMeters &&
            coveredDistanceMeters - start >= settings.arrivalDistanceMeters
    }
}

fun updateCourseProgress(
    course: SharedCourse,
    currentPosition: GeoPoint,
    previous: CourseProgress? = null,
    settings: CourseFollowSettings = CourseFollowSettings(),
): CourseProgress {
    // 첫 위치는 비슷하게 가까운 구간 중 코스 앞쪽에 붙인다. 시작점과 끝점이 같은 원형 코스에서 출발하자마자 끝에 붙지 않게 한다
    val match = checkNotNull(
        course.geometry.project(
            currentPosition, previous?.coveredDistanceMeters,
            earliestWithinMeters = if (previous == null) settings.rejoinDistanceMeters else 0.0,
        ),
    )
    val limit = if (previous?.isOffCourse == true) settings.rejoinDistanceMeters else settings.leaveDistanceMeters
    val isOffCourse = match.distanceToRouteMeters > limit
    val distance = if (isOffCourse) previous?.coveredDistanceMeters ?: 0.0 else match.distanceAlongRouteMeters
    val covered = distance.coerceIn(0.0, course.distanceMeters)
    return CourseProgress(
        fraction = covered / course.distanceMeters,
        coveredDistanceMeters = covered,
        remainingDistanceMeters = course.distanceMeters - covered,
        distanceToCourseMeters = match.distanceToRouteMeters,
        isOffCourse = isOffCourse,
        startDistanceMeters = previous?.startDistanceMeters ?: covered.takeUnless { isOffCourse },
    )
}
