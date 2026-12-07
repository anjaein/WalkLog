package com.example.walklog.domain

import kotlin.math.cos

/**
 * 지도 위 · 아래 일부가 다른 판(버튼, 바텀시트)에 가려질 때, 코스가 가려지지 않는 칸 안에 들어오도록 맞출 점들.
 * 지도 SDK의 '점들이 다 보이게 맞추기'는 네 변 여백이 같아서, 코스 위 · 아래에 가려지는 높이만큼 떨어진 가짜 점을 더해 넘긴다.
 * 가려지는 높이가 지도 칸의 절반을 넘지 않으면, SDK가 한 단계 덜 확대해도 코스는 가려지지 않는다.
 */
fun framePoints(
    points: List<GeoPoint>,
    widthPx: Int,
    heightPx: Int,
    paddingPx: Int,
    topPx: Int,
    bottomPx: Int,
): List<GeoPoint> {
    if (points.size < 2 || (topPx <= 0 && bottomPx <= 0)) return points
    val usableWidth = widthPx - paddingPx * 2
    val usableHeight = heightPx - paddingPx * 2 - topPx - bottomPx
    if (usableWidth <= 0 || usableHeight <= 0) return points
    val south = points.minOf(GeoPoint::latitude)
    val north = points.maxOf(GeoPoint::latitude)
    val west = points.minOf(GeoPoint::longitude)
    val east = points.maxOf(GeoPoint::longitude)
    val middle = (south + north) / 2
    val widthMeters = (east - west) * METERS_PER_DEGREE * cos(Math.toRadians(middle))
    val heightMeters = (north - south) * METERS_PER_DEGREE
    val metersPerPx = maxOf(widthMeters / usableWidth, heightMeters / usableHeight)
    if (metersPerPx <= 0.0) return points
    val longitude = (west + east) / 2
    val above = GeoPoint((north + topPx * metersPerPx / METERS_PER_DEGREE).coerceAtMost(MAX_LATITUDE), longitude)
    val below = GeoPoint((south - bottomPx * metersPerPx / METERS_PER_DEGREE).coerceAtLeast(-MAX_LATITUDE), longitude)
    return points + above + below
}

private const val METERS_PER_DEGREE = 111_195.08
private const val MAX_LATITUDE = 85.0
