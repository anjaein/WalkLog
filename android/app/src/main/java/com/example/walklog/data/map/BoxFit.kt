package com.example.walklog.data.map

import androidx.compose.ui.unit.IntSize
import com.example.walklog.domain.GeoPoint
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.tan

/**
 * 칸을 [bleed]만큼 넓힌 지도 화면([viewport])에 맞출 두 모서리(남서 · 북동).
 * 이 범위를 화면에 [padding]을 두고 맞추면, 길을 칸에 [padding]을 두고 맞춘 것과 가운데 · 축척이 같다.
 * 지도 SDK 의 맞추기는 여백을 한 값만 받아서, 위아래로만 넓힌 화면에서는 여백으로 칸 크기를 흉내 낼 수 없다.
 */
internal fun boxFitCorners(points: List<GeoPoint>, viewport: IntSize, bleed: IntSize, padding: Int): List<GeoPoint> {
    if (points.isEmpty()) return points
    val west = points.minOf { mercatorX(it.longitude) }
    val east = points.maxOf { mercatorX(it.longitude) }
    val south = points.minOf { mercatorY(it.latitude) }
    val north = points.maxOf { mercatorY(it.latitude) }
    val boxWidth = inside(viewport.width - bleed.width * 2, padding)
    val boxHeight = inside(viewport.height - bleed.height * 2, padding)
    val perPixel = max((east - west) / boxWidth, (north - south) / boxHeight)
    if (perPixel <= 0.0) return points
    val halfX = perPixel * (viewport.width - padding * 2).coerceAtLeast(1) / 2
    val halfY = perPixel * (viewport.height - padding * 2).coerceAtLeast(1) / 2
    val centerX = (west + east) / 2
    val centerY = (south + north) / 2
    return listOf(
        GeoPoint(latitudeOf(centerY - halfY), longitudeOf(centerX - halfX)),
        GeoPoint(latitudeOf(centerY + halfY), longitudeOf(centerX + halfX)),
    )
}

// 가로 화면처럼 칸이 여백 두 배보다 낮으면 여백을 다 빼고는 맞출 자리가 없어서, 칸의 반은 길에 남긴다
private fun inside(side: Int, padding: Int): Int = maxOf(side - padding * 2, side / 2, 1)

internal fun mercatorX(longitude: Double): Double = Math.toRadians(longitude)
internal fun mercatorY(latitude: Double): Double = ln(tan(PI / 4 + Math.toRadians(latitude) / 2))
internal fun longitudeOf(x: Double): Double = Math.toDegrees(x)
internal fun latitudeOf(y: Double): Double = Math.toDegrees(2 * atan(exp(y)) - PI / 2)
