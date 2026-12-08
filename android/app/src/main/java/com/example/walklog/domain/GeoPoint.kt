package com.example.walklog.domain

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
    }
}

private const val EARTH_RADIUS_METERS = 6_371_008.8
private const val RADIANS_PER_DEGREE = kotlin.math.PI / 180.0
private const val PROJECTION_TIE_METERS = 0.5

internal fun distanceMeters(from: GeoPoint, to: GeoPoint): Double =
    distanceMeters(from.latitude, from.longitude, to.latitude, to.longitude)

private fun distanceMeters(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
    val latitudeDelta = (toLatitude - fromLatitude) * RADIANS_PER_DEGREE
    val longitudeDelta = wrapLongitude(toLongitude - fromLongitude) * RADIANS_PER_DEGREE
    val haversine = sin(latitudeDelta / 2.0) * sin(latitudeDelta / 2.0) +
        cos(fromLatitude * RADIANS_PER_DEGREE) * cos(toLatitude * RADIANS_PER_DEGREE) *
        sin(longitudeDelta / 2.0) * sin(longitudeDelta / 2.0)
    return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}

internal fun interpolate(from: GeoPoint, to: GeoPoint, fraction: Double): GeoPoint = GeoPoint(
    latitude = from.latitude + (to.latitude - from.latitude) * fraction,
    longitude = wrapLongitude(from.longitude + longitudeDelta(from, to) * fraction),
)

private fun longitudeDelta(from: GeoPoint, to: GeoPoint): Double =
    wrapLongitude(to.longitude - from.longitude)

private fun wrapLongitude(longitude: Double): Double = (longitude + 540.0) % 360.0 - 180.0

internal data class RouteProjection(
    val position: GeoPoint,
    val distanceToRouteMeters: Double,
    val distanceAlongRouteMeters: Double,
    val segmentIndex: Int,
    val pointIndex: Int,
    val fraction: Double,
)

internal class RouteGeometry(segments: List<List<GeoPoint>>) {
    private class Leg(
        val start: GeoPoint,
        val end: GeoPoint,
        val offsetMeters: Double,
        val lengthMeters: Double,
        val segmentIndex: Int,
        val pointIndex: Int,
    ) {
        // Walking segments are short enough to project onto a local plane.
        val longitudeScale = cos((start.latitude + end.latitude) / 2.0 * RADIANS_PER_DEGREE)
        val longitudeSpan = longitudeDelta(start, end)
        val dx = longitudeSpan * longitudeScale
        val dy = end.latitude - start.latitude
        val squaredLength = dx * dx + dy * dy

        fun fractionOf(latitude: Double, longitude: Double): Double {
            if (squaredLength == 0.0) return 0.0
            val px = wrapLongitude(longitude - start.longitude) * longitudeScale
            val py = latitude - start.latitude
            return ((px * dx + py * dy) / squaredLength).coerceIn(0.0, 1.0)
        }

        fun distanceTo(latitude: Double, longitude: Double, fraction: Double): Double = when (fraction) {
            0.0 -> distanceMeters(latitude, longitude, start.latitude, start.longitude)
            1.0 -> distanceMeters(latitude, longitude, end.latitude, end.longitude)
            else -> distanceMeters(
                latitude, longitude,
                start.latitude + (end.latitude - start.latitude) * fraction,
                wrapLongitude(start.longitude + longitudeSpan * fraction),
            )
        }

        fun project(position: GeoPoint): RouteProjection {
            val fraction = fractionOf(position.latitude, position.longitude)
            val projected = when (fraction) {
                0.0 -> start
                1.0 -> end
                else -> interpolate(start, end, fraction)
            }
            return RouteProjection(
                position = projected,
                distanceToRouteMeters = distanceMeters(position, projected),
                distanceAlongRouteMeters = offsetMeters + lengthMeters * fraction,
                segmentIndex = segmentIndex,
                pointIndex = pointIndex,
                fraction = fraction,
            )
        }
    }

    private val legs: Array<Leg> = buildList {
        var offsetMeters = 0.0
        for ((segmentIndex, segment) in segments.withIndex()) {
            segment.singleOrNull()?.let { add(Leg(it, it, offsetMeters, 0.0, segmentIndex, 0)) }
            for ((pointIndex, pair) in segment.zipWithNext().withIndex()) {
                val (start, end) = pair
                val lengthMeters = distanceMeters(start, end)
                add(Leg(start, end, offsetMeters, lengthMeters, segmentIndex, pointIndex))
                offsetMeters += lengthMeters
            }
        }
    }.toTypedArray()

    val distanceMeters: Double = legs.lastOrNull()?.let { it.offsetMeters + it.lengthMeters } ?: 0.0

    fun project(position: GeoPoint, previousDistanceMeters: Double? = null, earliestWithinMeters: Double = 0.0): RouteProjection? {
        if (previousDistanceMeters == null && earliestWithinMeters <= 0.0) return nearest(position)
        val candidates = legs.map { it.project(position) }
        val nearest = candidates.minByOrNull { it.distanceToRouteMeters } ?: return null
        if (previousDistanceMeters == null) {
            return candidates
                .filter { it.distanceToRouteMeters <= nearest.distanceToRouteMeters + earliestWithinMeters }
                .minBy { it.distanceAlongRouteMeters }
                .copy(distanceToRouteMeters = nearest.distanceToRouteMeters)
        }

        // At a crossing, use the previous progress to distinguish nearly identical matches.
        val match = candidates.asSequence()
            .filter { it.distanceToRouteMeters <= nearest.distanceToRouteMeters + PROJECTION_TIE_METERS }
            .minWith(compareBy<RouteProjection> { abs(it.distanceAlongRouteMeters - previousDistanceMeters) }
                .thenByDescending { it.distanceAlongRouteMeters })
        return match.copy(distanceToRouteMeters = nearest.distanceToRouteMeters)
    }

    /**
     * [segmentIndex]의 [pointIndex] 구간에서 시작해 길을 따라 [position]에 가까워지는 쪽으로만 옮겨 간 곳.
     * 갔다 돌아온 길에서 다른 번 지나간 구간으로 건너뛰지 않는다. 그곳이 가장 가까운 곳보다 [toleranceMeters] 넘게 멀면 가장 가까운 곳.
     */
    fun projectAlong(position: GeoPoint, segmentIndex: Int, pointIndex: Int, toleranceMeters: Double): RouteProjection? {
        val nearest = nearest(position) ?: return null
        val start = legs.indexOfFirst { it.segmentIndex == segmentIndex && it.pointIndex == pointIndex }
        if (start < 0) return nearest
        val distances = DoubleArray(legs.size) { Double.NaN }
        fun distanceAt(index: Int): Double {
            if (distances[index].isNaN()) {
                val leg = legs[index]
                distances[index] = leg.distanceTo(position.latitude, position.longitude, leg.fractionOf(position.latitude, position.longitude))
            }
            return distances[index]
        }
        // 제자리에 서 있던 동안은 길이 0인 구간이 이어져 거리가 같으니, 같으면 계속 간다
        fun walk(step: Int): Int {
            var index = start
            var best = start
            while (index + step in legs.indices && distanceAt(index + step) <= distanceAt(index)) {
                index += step
                if (distanceAt(index) < distanceAt(best)) best = index
            }
            return best
        }
        val forward = walk(1)
        val backward = walk(-1)
        val local = if (distanceAt(backward) < distanceAt(forward)) backward else forward
        if (distanceAt(local) > nearest.distanceToRouteMeters + toleranceMeters) return nearest
        return legs[local].project(position)
    }

    // 손가락을 끄는 동안 매번 불려서, 가장 가까운 한 구간만 찾은 뒤에 결과를 만든다
    private fun nearest(position: GeoPoint): RouteProjection? {
        var best = -1
        var bestDistance = Double.POSITIVE_INFINITY
        for (index in legs.indices) {
            val leg = legs[index]
            val distance = leg.distanceTo(position.latitude, position.longitude, leg.fractionOf(position.latitude, position.longitude))
            if (distance < bestDistance) {
                best = index
                bestDistance = distance
            }
        }
        return if (best < 0) null else legs[best].project(position)
    }
}
