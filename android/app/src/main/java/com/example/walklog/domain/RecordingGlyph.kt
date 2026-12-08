package com.example.walklog.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * 기록 카드에 그리는 걸은 길. 좌표는 [fitCourseToBox]처럼 상자 안 0..1 이고 북쪽이 위다.
 * [lines]는 구간마다 하나이고 점이 2개 이상이다.
 * [gapConnectors]는 멀리 떨어진 구간 사이를 줄여 붙인 곳에 그리는 점선(앞 구간 끝, 다음 구간 처음)이다.
 * [start]는 첫 구간의 첫 점, [end]는 마지막 구간의 마지막 점이다.
 */
data class RecordingGlyph(
    val lines: List<List<ShapePoint>>,
    val gapConnectors: List<Pair<ShapePoint, ShapePoint>>,
    val start: ShapePoint,
    val end: ShapePoint,
)

/** [cleanRecordedSegments]로 거른 기록을 [fitRecordingGlyph]로 그린다. */
fun fitRecordingGlyph(route: WalkRoute, boxAspect: Float): RecordingGlyph? =
    fitRecordingGlyph(route.segments, boxAspect)

/**
 * 거른 기록 구간들을 [boxAspect](가로 ÷ 세로) 상자에 맞춘다. 가로 · 세로는 같은 비율이고 가운데에 둔다.
 * - 짧은 산책은 상자를 꽉 채우지 않고 가운데에 작게 그린다.
 * - 한곳에 오래 머무는 동안 찍힌 점은 한 점으로 접는다.
 * - 멀리 떨어진 구간 사이의 빈 거리는 줄이고 그 자리를 [RecordingGlyph.gapConnectors]로 준다. 구간 모양은 모두 같은 비율이다.
 * - 선은 그려지는 크기에 비례한 허용치로 단순화한다. 직각으로 맞추지 않는다.
 * 머문 곳을 접은 뒤 서로 다른 점이 2개 이상인 구간이 없으면 null.
 */
fun fitRecordingGlyph(segments: List<List<RoutePoint>>, boxAspect: Float): RecordingGlyph? {
    require(boxAspect > 0f) { "boxAspect must be positive" }
    val walked = segments.map(::collapseStops).filter { it.size >= 2 }
    if (walked.isEmpty()) return null

    val lngScale = BoxFit.lngScaleFor(walked.flatten())
    val planes = walked.map { segment -> segment.map { Plane(it.longitude * lngScale, -it.latitude) } }
    val (placed, shrunkGaps) = closeGaps(planes)

    val tolerance = SIMPLIFY_RATIO * viewSpan(placed.flatten(), boxAspect)
    val lines = placed.map { simplify(it, tolerance) }
    val all = lines.flatten()
    val fit = checkNotNull(BoxFit.ofPlane(all.map { it.x }, all.map { it.y }, lngScale, boxAspect, MIN_VIEW))
    val shapes = lines.map { line -> line.map { fit.place(it.x, it.y) } }
    return RecordingGlyph(
        lines = shapes,
        gapConnectors = shrunkGaps.map { shapes[it - 1].last() to shapes[it].first() },
        start = shapes.first().first(),
        end = shapes.last().last(),
    )
}

private const val METERS_PER_DEGREE = 6_371_008.8 * PI / 180.0

// 짧은 산책도 상자를 꽉 채우면 몇 m짜리 GPS 흔들림까지 크게 보여서, 상자 긴 변은 늘 300 m 이상을 보여 준다
private const val MIN_VIEW_METERS = 300.0

// 건물 안이나 옆에 가만히 있을 때 GPS가 흔들리는 범위
private const val STOP_RADIUS_METERS = 30.0

// 아주 천천히 걸어도(초속 0.25 m) 반경 30 m는 2분 안에 벗어나서, 걷는 길은 접히지 않는다
private const val STOP_MIN_MILLIS = 120_000L

// 머무는 동안 GPS가 잠깐 반경 밖으로 튀어도 이 시간 안에 돌아오면 계속 머문 것으로 본다
private const val STOP_EXCURSION_MILLIS = 30_000L

// 구간 사이를 줄여도 떨어져 있다는 게 보이게 남기는 최소 거리
private const val GAP_MIN_METERS = 150.0

// 틈은 큰 쪽 구간 크기의 절반까지만 남겨서, 상자 대부분을 걸은 모양이 쓰게 한다
private const val GAP_SPAN_RATIO = 0.5

// 틈을 줄여 당긴 구간이 앞 구간들과 겹쳐 보이지 않게 남기는 여백. 남긴 틈에 대한 비율이다
private const val GAP_CLEARANCE_RATIO = 0.5

// 그려지는 긴 변의 1%보다 작은 흔들림은 지운다. 상자 크기에 비례해야 작은 카드와 큰 카드가 같은 모양이 된다
private const val SIMPLIFY_RATIO = 0.01

private const val MIN_VIEW = MIN_VIEW_METERS / METERS_PER_DEGREE
private const val GAP_MIN = GAP_MIN_METERS / METERS_PER_DEGREE

/** [BoxFit]과 같은 평면 좌표. x는 동쪽, y는 남쪽이고 단위는 위도 1도다. */
private data class Plane(val x: Double, val y: Double)

private class Bounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    val span: Double get() = max(maxX - minX, maxY - minY)

    companion object {
        fun of(points: List<Plane>) =
            Bounds(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }
}

private fun collapseStops(points: List<RoutePoint>): List<GeoPoint> {
    val kept = mutableListOf<GeoPoint>()
    var i = 0
    while (i < points.size) {
        val anchor = points[i]
        var lastInside = i
        for (j in i + 1 until points.size) {
            if (distanceMeters(anchor.position, points[j].position) <= STOP_RADIUS_METERS) {
                lastInside = j
            } else if (points[j].timestampMillis - points[lastInside].timestampMillis > STOP_EXCURSION_MILLIS) {
                break
            }
        }

        val position = if (points[lastInside].timestampMillis - anchor.timestampMillis >= STOP_MIN_MILLIS) {
            val inside = points.subList(i, lastInside + 1)
                .map(RoutePoint::position)
                .filter { distanceMeters(anchor.position, it) <= STOP_RADIUS_METERS }
            i = lastInside + 1
            GeoPoint(inside.map { it.latitude }.average(), inside.map { it.longitude }.average())
        } else {
            i++
            anchor.position
        }
        if (position != kept.lastOrNull()) kept += position
    }
    return kept
}

/** 구간 사이 틈이 너무 길면 뒤 구간들을 틈 방향 그대로 당긴다. 당긴 틈의 뒤 구간 번호도 준다. */
private fun closeGaps(segments: List<List<Plane>>): Pair<List<List<Plane>>, List<Int>> {
    val placed = mutableListOf(segments.first())
    val shrunk = mutableListOf<Int>()
    var shiftX = 0.0
    var shiftY = 0.0
    for (k in 1 until segments.size) {
        val previous = placed.last()
        val segment = segments[k]
        val from = previous.last()
        val gapX = segment.first().x + shiftX - from.x
        val gapY = segment.first().y + shiftY - from.y
        val gap = hypot(gapX, gapY)
        val keep = max(GAP_MIN, GAP_SPAN_RATIO * max(Bounds.of(previous).span, Bounds.of(segment).span))
        if (gap > keep) {
            val dx = gapX / gap
            val dy = gapY / gap
            val length = clearGapLength(segment, from, dx, dy, keep, placed).coerceAtMost(gap)
            if (length < gap) {
                shiftX -= dx * (gap - length)
                shiftY -= dy * (gap - length)
                shrunk += k
            }
        }
        placed += segment.map { Plane(it.x + shiftX, it.y + shiftY) }
    }
    return placed to shrunk
}

/**
 * [segment]의 첫 점을 [from]에서 ([dx], [dy]) 방향으로 얼마나 떨어뜨려야 앞 구간들의 테두리 상자와 겹치지 않는지 구한다.
 * [keep]보다 짧게는 두지 않는다.
 */
private fun clearGapLength(
    segment: List<Plane>,
    from: Plane,
    dx: Double,
    dy: Double,
    keep: Double,
    placed: List<List<Plane>>,
): Double {
    val own = Bounds.of(segment)
    val startX = from.x - segment.first().x
    val startY = from.y - segment.first().y
    val clearance = keep * GAP_CLEARANCE_RATIO
    val blocked = placed.mapNotNull { other ->
        val bounds = Bounds.of(other)
        val alongX = overlapRange(own.minX + startX, own.maxX + startX, bounds.minX - clearance, bounds.maxX + clearance, dx)
        val alongY = overlapRange(own.minY + startY, own.maxY + startY, bounds.minY - clearance, bounds.maxY + clearance, dy)
        if (alongX == null || alongY == null) return@mapNotNull null
        val low = max(alongX.first, alongY.first)
        val high = minOf(alongX.second, alongY.second)
        if (low < high) low to high else null
    }

    var length = keep
    do {
        val before = length
        for ((low, high) in blocked) if (length > low && length < high) length = high
    } while (length != before)
    return length
}

/** [low]..[high]를 [direction]으로 s만큼 옮겼을 때 [otherLow]..[otherHigh]와 겹치는 s의 범위. 없으면 null. */
private fun overlapRange(
    low: Double,
    high: Double,
    otherLow: Double,
    otherHigh: Double,
    direction: Double,
): Pair<Double, Double>? = when {
    abs(direction) < 1e-12 ->
        if (low < otherHigh && high > otherLow) Double.NEGATIVE_INFINITY to Double.POSITIVE_INFINITY else null
    direction > 0 -> (otherLow - high) / direction to (otherHigh - low) / direction
    else -> (otherHigh - low) / direction to (otherLow - high) / direction
}

/** 상자 긴 변이 평면 좌표로 얼마만큼을 보여 주는지. [BoxFit.ofPlane]에 [MIN_VIEW]를 준 것과 같다. */
private fun viewSpan(points: List<Plane>, boxAspect: Float): Double {
    val bounds = Bounds.of(points)
    val longer = max(boxAspect, 1f)
    return max(max((bounds.maxX - bounds.minX) / boxAspect, bounds.maxY - bounds.minY) * longer, MIN_VIEW)
}

/** Douglas–Peucker. 처음 · 마지막 점은 늘 남는다. */
private fun simplify(points: List<Plane>, tolerance: Double): List<Plane> {
    if (points.size <= 2) return points
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.lastIndex] = true
    val pending = ArrayDeque(listOf(0 to points.lastIndex))
    while (pending.isNotEmpty()) {
        val (from, to) = pending.removeLast()
        var farthest = -1
        var farthestDistance = tolerance
        for (i in from + 1 until to) {
            val distance = distanceToLeg(points[i], points[from], points[to])
            if (distance > farthestDistance) {
                farthest = i
                farthestDistance = distance
            }
        }
        if (farthest >= 0) {
            keep[farthest] = true
            pending.addLast(from to farthest)
            pending.addLast(farthest to to)
        }
    }
    return points.filterIndexed { index, _ -> keep[index] }
}

private fun distanceToLeg(point: Plane, start: Plane, end: Plane): Double {
    val vx = end.x - start.x
    val vy = end.y - start.y
    val squared = vx * vx + vy * vy
    val t = if (squared == 0.0) 0.0 else (((point.x - start.x) * vx + (point.y - start.y) * vy) / squared).coerceIn(0.0, 1.0)
    return hypot(start.x + vx * t - point.x, start.y + vy * t - point.y)
}
