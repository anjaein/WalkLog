package com.example.walklog.data.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.walklog.domain.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class FlatCameraTest {
    private val center = GeoPoint(37.5665, 126.9780)
    private val centerAt = Offset(540f, 1200f)

    /** 화면 1px 이 메르카토르로 [perPixel]인 카메라에서 [at]의 위경도. */
    private fun geoAt(at: Offset, perPixel: Double = 1e-6): GeoPoint = GeoPoint(
        latitudeOf(mercatorY(center.latitude) - (at.y - centerAt.y) * perPixel),
        longitudeOf(mercatorX(center.longitude) + (at.x - centerAt.x) * perPixel),
    )

    private fun camera(): FlatCamera {
        val probe = centerAt + Offset(256f, 256f)
        return FlatCamera(center, centerAt, geoAt(probe), probe)
    }

    private fun assertSame(expected: GeoPoint, actual: GeoPoint) {
        assertEquals(expected.latitude, actual.latitude, 1e-9)
        assertEquals(expected.longitude, actual.longitude, 1e-9)
    }

    @Test
    fun pointAtMatchesMercatorOffScreenToo() {
        val flat = camera()
        assertSame(center, flat.pointAt(centerAt))
        assertSame(geoAt(Offset(-800f, 3000f)), flat.pointAt(Offset(-800f, 3000f)))
    }

    @Test
    fun panMovesCenterAgainstFingers() {
        val source = gestureSource(centerAt, 1f, Offset(100f, -40f), Offset.Zero)
        assertEquals(Offset(440f, 1240f), source)
    }

    @Test
    fun zoomKeepsGroundUnderFingers() {
        val bleed = Offset(0f, 900f)
        val finger = Offset(300f, 400f)
        val scale = 2f
        val shift = finger * (1f - scale)
        // 칸 기준 finger 자리는 확대 뒤에도 같은 자리에 남으므로, 새 가운데는 시작 화면에서 finger 쪽으로 반만큼 간 곳이다
        val fingerOnSdk = finger + bleed
        val source = gestureSource(centerAt, scale, shift, bleed)
        assertEquals(fingerOnSdk.x + (centerAt.x - fingerOnSdk.x) / scale, source.x, 1e-3f)
        assertEquals(fingerOnSdk.y + (centerAt.y - fingerOnSdk.y) / scale, source.y, 1e-3f)
    }

    @Test
    fun screenOfInvertsPointAt() {
        val flat = camera()
        val far = Offset(-800f, 3000f)
        val back = flat.screenOf(flat.pointAt(far))
        assertEquals(far.x, back.x, 1e-2f)
        assertEquals(far.y, back.y, 1e-2f)
    }

    private val frame = Rect(40f, 300f, 1040f, 1900f)

    private fun after(move: CameraMove, at: Offset) = at * move.scale + move.shift

    @Test
    fun revealCentersPlaceAndKeepsScaleWhenPinFits() {
        val place = Offset(2000f, -500f)
        val pin = place + Offset(-200f, 300f)
        val move = revealMove(place, pin, frame, minScale = 0.01f)
        assertEquals(1f, move.scale)
        assertEquals(frame.center, after(move, place))
    }

    @Test
    fun revealZoomsOutJustEnoughWhenPinFallsOutside() {
        val place = Offset(500f, 1000f)
        val pin = place + Offset(0f, 3200f)
        val move = revealMove(place, pin, frame, minScale = 0.01f)
        // 높이 1600 에 3200 떨어진 두 점이라 반으로 줄이고, 둘의 가운데가 frame 가운데에 온다
        assertEquals(0.5f, move.scale, 1e-6f)
        val placeAfter = after(move, place)
        val pinAfter = after(move, pin)
        assertEquals(frame.center.x, (placeAfter.x + pinAfter.x) / 2, 1e-3f)
        assertEquals(frame.center.y, (placeAfter.y + pinAfter.y) / 2, 1e-3f)
        assertEquals(frame.top, placeAfter.y, 1e-3f)
        assertEquals(frame.bottom, pinAfter.y, 1e-3f)
    }

    @Test
    fun revealUsesTighterSide() {
        val place = Offset(0f, 0f)
        val pin = Offset(2000f, 800f)
        val move = revealMove(place, pin, frame, minScale = 0.01f)
        // 가로 1000 / 2000 이 세로 1600 / 800 보다 작다
        assertEquals(0.5f, move.scale, 1e-6f)
    }

    @Test
    fun revealNeverZoomsOutPastMinScale() {
        val move = revealMove(Offset.Zero, Offset(0f, 16_000f), frame, minScale = 0.25f)
        assertEquals(0.25f, move.scale, 1e-6f)
    }

    @Test
    fun northUpMatchesTheMeasuredCamera() {
        val measured = camera()
        val built = FlatCamera.northUp(center, centerAt, 1e-6)
        val far = Offset(-800f, 3000f)
        assertSame(measured.pointAt(far), built.pointAt(far))
        assertSame(geoAt(Offset(1000f, -200f)), built.pointAt(Offset(1000f, -200f)))
    }

    @Test
    fun movesChainLikeOneMove() {
        val first = CameraMove(2f, Offset(10f, -20f))
        val second = CameraMove(0.5f, Offset(-30f, 40f))
        val at = Offset(123f, 456f)
        val chained = first.then(second)
        val twice = second.movedFrom(first.movedFrom(at))
        assertEquals(twice.x, chained.movedFrom(at).x, 1e-3f)
        assertEquals(twice.y, chained.movedFrom(at).y, 1e-3f)
        val back = chained.startOf(chained.movedFrom(at))
        assertEquals(at.x, back.x, 1e-3f)
        assertEquals(at.y, back.y, 1e-3f)
    }

    @Test
    fun lerpMoveStartsAndEndsOnTheMoves() {
        val from = CameraMove(1f, Offset.Zero)
        val to = CameraMove(4f, Offset(100f, -60f))
        assertEquals(from, lerpMove(from, to, 0f))
        assertEquals(to.scale, lerpMove(from, to, 1f).scale, 1e-5f)
        assertEquals(to.shift.x, lerpMove(from, to, 1f).shift.x, 1e-3f)
        // 배율은 곱으로 나눠서 가운데에서 2 배다
        assertEquals(2f, lerpMove(from, to, 0.5f).scale, 1e-5f)
    }
}
