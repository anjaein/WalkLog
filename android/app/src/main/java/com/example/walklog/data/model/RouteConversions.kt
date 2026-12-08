package com.example.walklog.data.model

import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint as GpsPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.SharedCoursePhoto
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.buildSharedCourse

fun RoutePoint.toGeoPoint(): GeoPoint? = coordinates(lat, lng)

fun RoutePoint.toGpsPoint(): GpsPoint? =
    toGeoPoint()?.takeIf { recordedAt >= 0 }?.let { GpsPoint(it, recordedAt, accuracyMeters) }

fun WalkLog.toWalkRoute(): WalkRoute = WalkRoute(
    route.groupBy(RoutePoint::segment).toSortedMap().values.mapNotNull { segment ->
        segment.mapNotNull(RoutePoint::toGpsPoint)
            .sortedBy(GpsPoint::timestampMillis)
            .distinctBy(GpsPoint::timestampMillis)
            .takeIf { it.isNotEmpty() }
    },
)

/** 카드에 그릴 길. segment 값 순서로 구간을 나누고 좌표가 잘못된 점은 뺀다. 점이 하나도 안 남은 구간은 없앤다. */
fun List<RoutePoint>.toGeoSegments(): List<List<GeoPoint>> =
    groupBy(RoutePoint::segment).toSortedMap().values
        .map { segment -> segment.mapNotNull(RoutePoint::toGeoPoint) }
        .filter { it.isNotEmpty() }

/** segment 값 순서로 구간을 나눈다. 좌표 · 시각이 잘못된 점은 뺀다. 튐은 거르지 않는다. */
fun List<RoutePoint>.toGpsSegments(): List<List<GpsPoint>> =
    groupBy(RoutePoint::segment).toSortedMap().values.map { segment -> segment.mapNotNull(RoutePoint::toGpsPoint) }

fun WalkRoute.toLogRoute(): List<RoutePoint> = segments.flatMapIndexed { index, segment ->
    segment.map { RoutePoint(it.position.latitude, it.position.longitude, it.timestampMillis, index) }
}

fun LogPhoto.toWalkPhoto(id: String): WalkPhoto = WalkPhoto(
    id = id,
    capturedAtMillis = takenAt?.takeIf { it >= 0 },
    position = coordinates(lat, lng),
    title = title,
    description = note,
)

/** 코스 사진 id는 이 로그 photos 의 순번이다. 코스 핀의 사진을 원래 사진으로 되찾을 때는 [photoFor]를 쓴다. */
fun WalkLog.toSharedCourse(): SharedCourse? {
    if (id.isBlank() || title.isBlank()) return null
    return buildSharedCourse(id, title, toWalkRoute(), photos.mapIndexed { index, photo ->
        photo.toWalkPhoto(index.toString())
    })
}

fun WalkLog.photoFor(photo: SharedCoursePhoto): LogPhoto? = photo.id.toIntOrNull()?.let(photos::getOrNull)

fun coordinates(lat: Double?, lng: Double?): GeoPoint? {
    if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return GeoPoint(lat, lng)
}
