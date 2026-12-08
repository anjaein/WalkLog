package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteFramingTest {
    private val route = listOf(GeoPoint(37.0, 127.0), GeoPoint(37.01, 127.0))

    @Test
    fun noCoveredEdgesKeepsTheRouteAsIs() {
        assertEquals(route, framePoints(route, 400, 800, 32, 0, 0))
    }

    @Test
    fun coveredEdgesAddRoomAboveAndBelowInProportion() {
        val framed = framePoints(route, 400, 800, 0, 100, 300)
        val above = framed[2]
        val below = framed[3]

        // 남는 세로 400 px 에 코스 0.01° 를 넣으니, 위 100 px 는 0.0025°, 아래 300 px 는 0.0075°
        assertEquals(37.0125, above.latitude, 1e-6)
        assertEquals(36.9925, below.latitude, 1e-6)
    }

    @Test
    fun wideRouteUsesTheWidthToSizeTheRoom() {
        val wide = listOf(GeoPoint(37.0, 127.0), GeoPoint(37.0, 127.1))
        val framed = framePoints(wide, 400, 800, 0, 100, 0)

        assertTrue(framed[2].latitude > 37.0)
        assertEquals(4, framed.size)
    }
}
