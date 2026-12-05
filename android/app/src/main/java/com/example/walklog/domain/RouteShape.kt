package com.example.walklog.domain

import kotlin.math.PI
import kotlin.math.cos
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
    val all = sampled.flatten()

    // 좁은 범위라 평면으로 펴도 된다. 경도 1도의 실제 길이는 위도에 따라 줄어서 cos(위도)를 곱한다
    val meanLat = all.sumOf { it.latitude } / all.size
    val lngScale = cos(meanLat * PI / 180.0)
    fun planeX(p: GeoPoint) = p.longitude * lngScale
    fun planeY(p: GeoPoint) = -p.latitude

    val minX = all.minOf(::planeX)
    val minY = all.minOf(::planeY)
    val width = all.maxOf(::planeX) - minX
    val height = all.maxOf(::planeY) - minY
    if (width == 0.0 && height == 0.0) return emptyList()

    // 상자 가로를 boxAspect, 세로를 1로 두고 그 안에 맞춘 뒤 0..1 로 되돌린다
    val scale = 1.0 / max(width / boxAspect, height)
    val offsetX = (boxAspect - width * scale) / 2.0
    val offsetY = (1.0 - height * scale) / 2.0
    return sampled.map { segment ->
        segment.map { p ->
            ShapePoint(
                x = (((planeX(p) - minX) * scale + offsetX) / boxAspect).toFloat(),
                y = ((planeY(p) - minY) * scale + offsetY).toFloat(),
            )
        }
    }
}
