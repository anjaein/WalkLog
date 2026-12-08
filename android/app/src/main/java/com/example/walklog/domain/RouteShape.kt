package com.example.walklog.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

/** 상자 안 위치. 0..1 이고 왼쪽 위가 (0, 0)이다. */
data class ShapePoint(val x: Float, val y: Float)

/**
 * 걸은 길을 그림으로 그리려고 위도 · 경도를 [boxAspect](가로 ÷ 세로) 상자 안 0..1 좌표로 바꾼다.
 * 모양이 찌그러지지 않게 가로 · 세로를 같은 비율로 줄이고 가운데에 둔다. 북쪽이 위다.
 * 점이 [maxPoints]보다 많으면 고르게 골라 줄인다(처음 · 마지막 점은 남긴다). 점이 2개보다 적으면 빈 목록을 준다.
 */
fun fitRouteToBox(points: List<GeoPoint>, boxAspect: Float, maxPoints: Int = 160): List<ShapePoint> =
    fitRouteSegmentsToBox(listOf(points), boxAspect, maxPoints).firstOrNull().orEmpty()

/**
 * GPS가 끊긴 곳마다 나뉜 구간들을 [fitRouteToBox]처럼 상자 안 좌표로 바꾼다.
 * 모든 구간의 점을 합친 범위 하나로 맞춰서 구간끼리 위치가 어긋나지 않는다. 빈 구간은 빼고, 점 1개짜리 구간은 그대로 둔다.
 * 점이 [maxPoints]보다 많으면 구간마다 점 수에 비례해 줄이되 구간마다 처음 · 마지막 점은 남긴다.
 * 모든 점이 2개보다 적거나 한곳에 모여 있으면 빈 목록을 준다.
 */
fun fitRouteSegmentsToBox(
    segments: List<List<GeoPoint>>,
    boxAspect: Float,
    maxPoints: Int = 160,
): List<List<ShapePoint>> {
    require(boxAspect > 0f) { "boxAspect must be positive" }
    require(maxPoints >= 2) { "maxPoints must be at least 2" }
    val nonEmpty = segments.filter { it.isNotEmpty() }
    val total = nonEmpty.sumOf { it.size }
    if (total < 2) return emptyList()

    val sampled = nonEmpty.map { segment ->
        val budget = if (total <= maxPoints) segment.size
        else (maxPoints.toLong() * segment.size / total).toInt().coerceAtLeast(2)
        if (segment.size <= budget) segment else List(budget) { i ->
            segment[(i.toLong() * (segment.size - 1) / (budget - 1)).toInt()]
        }
    }
    val fit = BoxFit.of(sampled.flatten(), boxAspect) ?: return emptyList()
    return sampled.map { segment -> segment.map(fit::place) }
}

/**
 * 코스 그림. [segments]는 GPS가 끊긴 곳마다 나뉜 선, [marks]는 사진 지점이다.
 * [markFractions]는 사진 지점마다 선을 처음부터 따라가 닿는 길이 비율(0..1)이다. 끊긴 틈은 길이에 넣지 않는다.
 */
data class CourseShape(
    val segments: List<List<ShapePoint>>,
    val marks: List<ShapePoint>,
    val markFractions: List<Float>,
)

/**
 * [fitRouteSegmentsToBox]와 같은 방법으로 코스 선과 사진 지점을 한 상자에 맞춘다. 상자 크기는 선만 보고 정한다.
 * 선 점이 모두 합쳐 2개보다 적거나 한 점에 모여 있으면 null.
 */
fun fitCourseToBox(segments: List<List<GeoPoint>>, marks: List<GeoPoint>, boxAspect: Float): CourseShape? {
    require(boxAspect > 0f) { "boxAspect must be positive" }
    val points = segments.flatten()
    if (points.size < 2) return null
    val fit = BoxFit.of(points, boxAspect) ?: return null
    val lines = segments.filter { it.isNotEmpty() }.map { it.map(fit::place) }
    val placed = marks.map(fit::place)
    return CourseShape(lines, placed, placed.map { fractionAlong(lines, it, boxAspect) })
}

private fun fractionAlong(lines: List<List<ShapePoint>>, mark: ShapePoint, aspect: Float): Float {
    var walked = 0f
    var best = Float.MAX_VALUE
    var bestAt = 0f
    for (line in lines) {
        for (i in 1 until line.size) {
            val ax = line[i - 1].x * aspect
            val ay = line[i - 1].y
            val vx = line[i].x * aspect - ax
            val vy = line[i].y - ay
            val length = hypot(vx, vy)
            val t = if (length == 0f) 0f else
                (((mark.x * aspect - ax) * vx + (mark.y - ay) * vy) / (length * length)).coerceIn(0f, 1f)
            val gap = hypot(ax + vx * t - mark.x * aspect, ay + vy * t - mark.y)
            if (gap < best) {
                best = gap
                bestAt = walked + length * t
            }
            walked += length
        }
    }
    return if (walked == 0f) 0f else bestAt / walked
}

/**
 * 따라 걷는 코스 그림. 걸은 선 · 남은 선 · 시작 · 끝 · 지금 자리를 0..1 상자 좌표로 준다.
 * 지금 자리는 GPS 위치가 아니라 코스 위에서 [fitFollowProgressToBox]의 걸은 거리만큼 간 지점이다.
 */
data class FollowProgressShape(
    val walked: List<List<ShapePoint>>,
    val ahead: List<List<ShapePoint>>,
    val start: ShapePoint,
    val end: ShapePoint,
    val current: ShapePoint,
)

/** [fitRouteSegmentsToBox]처럼 코스 전체로 상자를 맞추고, [coveredMeters]까지를 걸은 선으로 나눈다. 그릴 수 없으면 null. */
fun fitFollowProgressToBox(segments: List<List<GeoPoint>>, coveredMeters: Double, boxAspect: Float): FollowProgressShape? {
    require(boxAspect > 0f) { "boxAspect must be positive" }
    val points = segments.flatten()
    if (points.size < 2) return null
    val fit = BoxFit.of(points, boxAspect) ?: return null
    val lines = splitWalkLine(segments.filter { it.isNotEmpty() }, coveredMeters.coerceAtLeast(0.0)).flatten()
    val walked = lines.filter { !it.second && it.first.size > 1 }.map { (line, _) -> line.map(fit::place) }
    val ahead = lines.filter { it.second && it.first.size > 1 }.map { (line, _) -> line.map(fit::place) }
    val start = fit.place(points.first())
    return FollowProgressShape(walked, ahead, start, fit.place(points.last()), walked.lastOrNull()?.lastOrNull() ?: start)
}

/**
 * 평면 좌표(x = 경도 × [lngScale], y = -위도. 단위는 위도 1도)를 상자 안 0..1 좌표로 바꾼다.
 * 가로 · 세로를 같은 비율로 줄이고 가운데에 둔다.
 */
internal class BoxFit private constructor(
    private val lngScale: Double,
    private val minX: Double,
    private val minY: Double,
    private val scale: Double,
    private val offsetX: Double,
    private val offsetY: Double,
    private val boxAspect: Float,
) {
    fun place(point: GeoPoint) = place(point.longitude * lngScale, -point.latitude)

    fun place(x: Double, y: Double) = ShapePoint(
        x = (((x - minX) * scale + offsetX) / boxAspect).toFloat(),
        y = ((y - minY) * scale + offsetY).toFloat(),
    )

    companion object {
        /** 경도에 곱할 값. 좁은 범위라 평면으로 펴도 되고, 경도 1도의 실제 길이는 위도에 따라 줄어서 cos(위도)를 곱한다. */
        fun lngScaleFor(points: List<GeoPoint>): Double = cos(points.sumOf { it.latitude } / points.size * PI / 180.0)

        fun of(points: List<GeoPoint>, boxAspect: Float): BoxFit? {
            val lngScale = lngScaleFor(points)
            return ofPlane(points.map { it.longitude * lngScale }, points.map { -it.latitude }, lngScale, boxAspect)
        }

        /**
         * [minLongerSide]가 0보다 크면 상자 긴 변이 평면 좌표로 그만큼은 보이게 해서, 작은 모양을 상자 가득 키우지 않는다.
         * 모든 점이 한곳에 있고 [minLongerSide]가 0이면 null.
         */
        fun ofPlane(
            xs: List<Double>,
            ys: List<Double>,
            lngScale: Double,
            boxAspect: Float,
            minLongerSide: Double = 0.0,
        ): BoxFit? {
            val minX = xs.min()
            val minY = ys.min()
            val width = xs.max() - minX
            val height = ys.max() - minY
            if (width == 0.0 && height == 0.0 && minLongerSide <= 0.0) return null

            // 상자 가로를 boxAspect, 세로를 1로 두고 그 안에 맞춘 뒤 0..1 로 되돌린다
            var scale = 1.0 / max(width / boxAspect, height)
            if (minLongerSide > 0.0) scale = minOf(scale, max(boxAspect, 1f) / minLongerSide)
            val offsetX = (boxAspect - width * scale) / 2.0
            val offsetY = (1.0 - height * scale) / 2.0
            return BoxFit(lngScale, minX, minY, scale, offsetX, offsetY, boxAspect)
        }
    }
}
