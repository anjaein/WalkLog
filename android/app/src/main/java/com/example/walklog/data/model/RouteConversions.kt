package com.example.walklog.data.model

import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint as GpsPoint
import com.example.walklog.domain.SharedCourse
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

fun WalkRoute.toLogRoute(): List<RoutePoint> = segments.flatMapIndexed { index, segment ->
    segment.map { RoutePoint(it.position.latitude, it.position.longitude, it.timestampMillis, index) }
}

fun LogPhoto.toWalkPhoto(id: String): WalkPhoto = WalkPhoto(
    id = id,
    capturedAtMillis = (placedAt ?: takenAt)?.takeIf { it >= 0 },
    position = coordinates(placedLat, placedLng) ?: coordinates(lat, lng),
    title = title,
    description = note,
)

fun WalkLog.toSharedCourse(): SharedCourse? {
    if (id.isBlank() || title.isBlank()) return null
    return buildSharedCourse(id, title, toWalkRoute(), photos.mapIndexed { index, photo ->
        photo.toWalkPhoto(index.toString())
    })
}

fun coordinates(lat: Double?, lng: Double?): GeoPoint? {
    if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return GeoPoint(lat, lng)
}
