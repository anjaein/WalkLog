package com.example.walklog.data.map

import androidx.compose.ui.unit.IntSize
import com.example.walklog.domain.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.tan

class BoxFitTest {
    private val padding = 84
    private val box = IntSize(1080, 1300)
    private val bleed = IntSize(0, 1000)
    private val viewport = IntSize(box.width + bleed.width * 2, box.height + bleed.height * 2)

    private fun x(point: GeoPoint) = Math.toRadians(point.longitude)
    private fun y(point: GeoPoint) = ln(tan(PI / 4 + Math.toRadians(point.latitude) / 2))

    /** [points]를 [area]에 [padding]을 두고 맞출 때의 축척(화면 1px 당 메르카토르 거리)과 가운데. */
    private fun fit(points: List<GeoPoint>, area: IntSize): Triple<Double, Double, Double> {
        val west = points.minOf(::x)
        val east = points.maxOf(::x)
        val south = points.minOf(::y)
        val north = points.maxOf(::y)
        val scale = max((east - west) / (area.width - padding * 2), (north - south) / (area.height - padding * 2))
        return Triple(scale, (west + east) / 2, (south + north) / 2)
    }

    private fun assertSameFit(route: List<GeoPoint>) {
        val inBox = fit(route, box)
        val inViewport = fit(boxFitCorners(route, viewport, bleed, padding), viewport)

        assertEquals(inBox.first, inViewport.first, inBox.first * 1e-9)
        assertEquals(inBox.second, inViewport.second, 1e-12)
        assertEquals(inBox.third, inViewport.third, 1e-12)
    }

    @Test
    fun wideRoute_fitsTheBoxNotTheBledScreen() {
        assertSameFit(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.556, 126.93), GeoPoint(37.552, 126.915)))
    }

    @Test
    fun tallRoute_fitsTheBoxNotTheBledScreen() {
        assertSameFit(listOf(GeoPoint(37.50, 127.00), GeoPoint(37.53, 127.004)))
    }

    @Test
    fun northSouthLine_fitsTheBoxNotTheBledScreen() {
        assertSameFit(listOf(GeoPoint(37.50, 127.00), GeoPoint(37.52, 127.00)))
    }

    @Test
    fun withoutBleed_fitsLikeTheRouteItself() {
        val route = listOf(GeoPoint(37.55, 126.90), GeoPoint(37.556, 126.93))

        val corners = boxFitCorners(route, box, IntSize.Zero, padding)

        assertEquals(fit(route, box).first, fit(corners, box).first, 1e-15)
    }
}
