package com.example.walklog.domain

data class RoutePoint(
    val position: GeoPoint,
    val timestampMillis: Long,
    val accuracyMeters: Double? = null,
) {
    init {
        require(timestampMillis >= 0)
    }
}

data class GpsFilterSettings(
    val maxAccuracyMeters: Double = 30.0,
    val maxSpeedMetersPerSecond: Double = 8.0,
    val maxGapMillis: Long = 30_000,
) {
    init {
        require(maxAccuracyMeters.isFinite() && maxAccuracyMeters > 0.0)
        require(maxSpeedMetersPerSecond.isFinite() && maxSpeedMetersPerSecond > 0.0)
        require(maxGapMillis > 0)
    }
}

class WalkRoute internal constructor(val segments: List<List<RoutePoint>>) {
    internal val geometry = RouteGeometry(segments.map { segment -> segment.map(RoutePoint::position) })

    val distanceMeters: Double get() = geometry.distanceMeters
    val startMillis: Long? get() = segments.firstOrNull()?.first()?.timestampMillis
    val endMillis: Long? get() = segments.lastOrNull()?.last()?.timestampMillis

    val elapsedMillis: Long get() = startMillis?.let { checkNotNull(endMillis) - it } ?: 0L
    val recordedMillis: Long = segments.sumOf { it.last().timestampMillis - it.first().timestampMillis }

    fun cut(startMillis: Long, endMillis: Long): WalkRoute {
        require(startMillis >= 0 && startMillis <= endMillis)
        return WalkRoute(segments.mapNotNull { segment ->
            val start = maxOf(startMillis, segment.first().timestampMillis)
            val end = minOf(endMillis, segment.last().timestampMillis)
            if (start > end) return@mapNotNull null

            buildList {
                add(segment.pointAt(start))
                if (start < end) {
                    addAll(segment.filter { it.timestampMillis > start && it.timestampMillis < end })
                    add(segment.pointAt(end))
                }
            }
        })
    }

    fun positionAt(timestampMillis: Long): GeoPoint? = segments
        .firstOrNull { timestampMillis in it.first().timestampMillis..it.last().timestampMillis }
        ?.pointAt(timestampMillis)
        ?.position

    fun pointNear(position: GeoPoint, maxDistanceMeters: Double = 30.0): RoutePoint? {
        require(maxDistanceMeters.isFinite() && maxDistanceMeters >= 0.0)
        val match = geometry.project(position)?.takeIf { it.distanceToRouteMeters <= maxDistanceMeters } ?: return null
        return pointOf(match)
    }

    /**
     * 핀을 끄는 동안 [position]에 붙일 길 위 점. [currentMillis]에 있던 자리에서 길을 따라 이어지는 점을 골라서,
     * 갔다 돌아온 길에서도 시각이 다른 번 지나간 때로 뒤집히지 않는다.
     * 그 점이 가장 가까운 점보다 [toleranceMeters] 넘게 멀면(손가락이 길의 다른 곳으로 갔으면) 가장 가까운 점을 준다.
     */
    fun pointAlong(position: GeoPoint, currentMillis: Long, toleranceMeters: Double): RoutePoint? {
        require(toleranceMeters.isFinite() && toleranceMeters >= 0.0)
        val (segmentIndex, pointIndex) = legAt(currentMillis) ?: return null
        return geometry.projectAlong(position, segmentIndex, pointIndex, toleranceMeters)?.let(::pointOf)
    }

    // [pointAtTime]과 같이 시각을 길 안으로 당긴 뒤, 그 시각을 지나는 구간(조각 번호, 구간 첫 점 번호)
    private fun legAt(timestampMillis: Long): Pair<Int, Int>? {
        val time = pointAtTime(timestampMillis)?.timestampMillis ?: return null
        val segmentIndex = segments.indexOfFirst { time in it.first().timestampMillis..it.last().timestampMillis }
        if (segmentIndex < 0) return null
        val segment = segments[segmentIndex]
        val after = segment.indexOfFirst { it.timestampMillis > time }
        val pointIndex = (if (after < 0) segment.lastIndex else after - 1).coerceIn(0, maxOf(segment.lastIndex - 1, 0))
        return segmentIndex to pointIndex
    }

    private fun pointOf(match: RouteProjection): RoutePoint {
        val segment = segments[match.segmentIndex]
        val start = segment[match.pointIndex]
        val end = segment.getOrElse(match.pointIndex + 1) { start }
        val timestamp = start.timestampMillis + ((end.timestampMillis - start.timestampMillis) * match.fraction).toLong()
        return RoutePoint(match.position, timestamp)
    }

    /** [position]에서 가장 가까운 길 위 점과 그 시각. 거리와 상관없이 늘 길에 붙인다. 길이 없으면 null. */
    fun nearestPoint(position: GeoPoint): RoutePoint? = pointNear(position, Double.MAX_VALUE)

    /**
     * [timestampMillis]를 길의 처음 ~ 끝 시각 안으로 당긴 뒤 그때 있던 길 위 점.
     * 기록이 끊긴 틈이면 시각이 더 가까운 쪽 조각 끝에 붙고, 돌려주는 시각도 그 끝의 시각이다.
     */
    fun pointAtTime(timestampMillis: Long): RoutePoint? {
        val start = startMillis ?: return null
        val time = timestampMillis.coerceIn(start, checkNotNull(endMillis))
        segments.firstOrNull { time in it.first().timestampMillis..it.last().timestampMillis }
            ?.let { return it.pointAt(time) }
        return segments.flatMap { listOf(it.first(), it.last()) }.minBy { kotlin.math.abs(it.timestampMillis - time) }
    }
}

fun cleanGpsRoute(points: List<RoutePoint>, settings: GpsFilterSettings = GpsFilterSettings()): WalkRoute {
    val fixes = points.asSequence()
        .filter { point -> point.accuracyMeters?.let { it in 0.0..settings.maxAccuracyMeters } ?: true }
        .sortedWith(compareBy<RoutePoint> { it.timestampMillis }.thenBy { it.accuracyMeters ?: Double.POSITIVE_INFINITY })
        .distinctBy(RoutePoint::timestampMillis)
        .toList()

    val segments = mutableListOf<MutableList<RoutePoint>>()
    for ((index, point) in fixes.withIndex()) {
        val segment = segments.lastOrNull()
        val previous = segment?.last()
        if (previous != null && point.timestampMillis - previous.timestampMillis <= settings.maxGapMillis) {
            if (canWalkBetween(previous, point, settings)) segment.add(point)
            continue
        }

        // Reject an isolated first fix when the next two continuous fixes support each other.
        val next = fixes.getOrNull(index + 1)
        val following = fixes.getOrNull(index + 2)
        if (next != null && following != null &&
            next.timestampMillis - point.timestampMillis <= settings.maxGapMillis &&
            following.timestampMillis - next.timestampMillis <= settings.maxGapMillis &&
            !canWalkBetween(point, next, settings) && canWalkBetween(next, following, settings)
        ) {
            continue
        }
        segments.add(mutableListOf(point))
    }
    return WalkRoute(segments.map { it.toList() })
}

/**
 * "기록하기"를 누를 때마다 나뉜 [segments]를 구간마다 따로 [cleanGpsRoute]로 거른 뒤 이어 붙인다.
 * 누른 구간끼리는 늘 다른 선이 되고, 한 구간 안에서 GPS가 끊긴 곳도 지금처럼 나뉜다.
 */
fun cleanRecordedSegments(
    segments: List<List<RoutePoint>>,
    settings: GpsFilterSettings = GpsFilterSettings(),
): WalkRoute = WalkRoute(segments.flatMap { cleanGpsRoute(it, settings).segments })

private fun canWalkBetween(from: RoutePoint, to: RoutePoint, settings: GpsFilterSettings): Boolean {
    val seconds = (to.timestampMillis - from.timestampMillis) / 1_000.0
    return distanceMeters(from.position, to.position) <= settings.maxSpeedMetersPerSecond * seconds
}

private fun List<RoutePoint>.pointAt(timestampMillis: Long): RoutePoint {
    val index = binarySearchBy(timestampMillis, selector = RoutePoint::timestampMillis)
    if (index >= 0) return this[index]

    val successor = -index - 1
    val start = this[successor - 1]
    val end = this[successor]
    val fraction = (timestampMillis - start.timestampMillis).toDouble() / (end.timestampMillis - start.timestampMillis)
    return RoutePoint(interpolate(start.position, end.position, fraction), timestampMillis)
}
