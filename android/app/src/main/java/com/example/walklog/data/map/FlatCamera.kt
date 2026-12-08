package com.example.walklog.data.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.walklog.domain.GeoPoint
import kotlin.math.abs
import kotlin.math.pow

/**
 * 북쪽이 위이고 기울이지 않은 지도에서 화면 px 과 위경도를 오간다. 메르카토르로 펴면 화면과 1차식이라,
 * 카메라 한 장에서 잰 두 점([center] · [corner])으로 화면 밖 점까지 셈한다. 카메라를 옮기는 동안 SDK 의 화면 좌표 변환은
 * 몇 프레임 늦을 수 있어서, 손가락으로 옮길 때는 시작할 때 잰 이 값만 쓴다.
 */
internal class FlatCamera(center: GeoPoint, val centerAt: Offset, corner: GeoPoint, cornerAt: Offset) {
    private val x0 = mercatorX(center.longitude)
    private val y0 = mercatorY(center.latitude)
    private val perPixelX = (mercatorX(corner.longitude) - x0) / (cornerAt.x - centerAt.x)
    private val perPixelY = (mercatorY(corner.latitude) - y0) / (cornerAt.y - centerAt.y)

    fun pointAt(screen: Offset): GeoPoint = GeoPoint(
        latitudeOf(y0 + (screen.y - centerAt.y) * perPixelY),
        longitudeOf(x0 + (screen.x - centerAt.x) * perPixelX),
    )

    fun screenOf(point: GeoPoint): Offset = Offset(
        centerAt.x + ((mercatorX(point.longitude) - x0) / perPixelX).toFloat(),
        centerAt.y + ((mercatorY(point.latitude) - y0) / perPixelY).toFloat(),
    )

    companion object {
        /** [center]가 화면 [centerAt]에 있고 화면 1px 이 메르카토르로 [perPixel]인, 북쪽이 위이고 기울지 않은 카메라. */
        fun northUp(center: GeoPoint, centerAt: Offset, perPixel: Double): FlatCamera {
            val step = 256f
            val corner = GeoPoint(
                latitudeOf(mercatorY(center.latitude) - step * perPixel),
                longitudeOf(mercatorX(center.longitude) + step * perPixel),
            )
            return FlatCamera(center, centerAt, corner, centerAt + Offset(step, step))
        }
    }
}

/** [this]만큼 옮긴 뒤 다시 [next]만큼 옮긴 것. */
internal fun CameraMove.then(next: CameraMove): CameraMove = CameraMove(scale * next.scale, shift * next.scale + next.shift)

/** [this]만큼 옮긴 칸에서 시작 때 칸의 [at]이 보이는 자리. */
internal fun CameraMove.movedFrom(at: Offset): Offset = at * scale + shift

/** [movedFrom]을 되돌린다: 지금 칸의 [at]에 보이는 땅이 시작 때 있던 자리. */
internal fun CameraMove.startOf(at: Offset): Offset = (at - shift) / scale

/** [from]에서 [to]로 가는 도중([fraction] 0 ~ 1). 배율은 곱으로 나눠야 줄이고 키우는 빠르기가 고르다. */
internal fun lerpMove(from: CameraMove, to: CameraMove, fraction: Float): CameraMove = CameraMove(
    from.scale * (to.scale / from.scale).pow(fraction),
    from.shift + (to.shift - from.shift) * fraction,
)

/** 칸의 x 에 있던 땅을 [scale] · x + [shift] 에 보이게 하는 움직임. */
internal data class CameraMove(val scale: Float, val shift: Offset)

/**
 * [place]를 [frame] 가운데로 옮기는 움직임. 축척은 두되, 그러면 [pin]이 [frame] 밖으로 가면 둘의 가운데를 [frame] 가운데에 두고
 * 둘 다 들어올 만큼만 줄인다. [minScale]보다 작게는 줄이지 않는다. 좌표는 모두 같은 칸 기준 px 이다.
 */
internal fun revealMove(place: Offset, pin: Offset, frame: Rect, minScale: Float): CameraMove {
    val center = frame.center
    val shift = center - place
    val pinAfter = pin + shift
    if (pinAfter.x in frame.left..frame.right && pinAfter.y in frame.top..frame.bottom) return CameraMove(1f, shift)
    val gap = pin - place
    val scale = minOf(1f, frame.width / abs(gap.x), frame.height / abs(gap.y)).coerceAtLeast(minScale)
    val middle = (place + pin) / 2f
    return CameraMove(scale, center - middle * scale)
}

/**
 * 시작 때 화면 x 에 있던 땅이 [scale] · x + [shift] 에 보이도록 움직였을 때 화면 [center]에 오는 시작 화면 점.
 * [bleed]만큼 넓혀 그리는 지도는 SDK 화면 좌표가 칸 기준보다 [bleed]만큼 밀려 있어서, 칸 기준인 [shift]를 그만큼 옮겨 셈한다.
 */
internal fun gestureSource(center: Offset, scale: Float, shift: Offset, bleed: Offset): Offset =
    (center - bleed - shift) / scale + bleed
