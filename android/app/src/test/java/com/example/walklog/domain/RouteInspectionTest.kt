package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteInspectionTest {
    private fun at(east: Double, north: Double = 0.0) = GeoPoint(north / 111_195.0, east / 111_195.0)

    private fun point(east: Double, time: Long) = RoutePoint(at(east), time)

    @Test
    fun tappingUsesTheTimesOfTheMatchedLegWhenWalkingSpeedChanges() {
        val route = WalkRoute(listOf(listOf(point(0.0, 1_000), point(100.0, 11_000), point(300.0, 51_000))))

        val first = checkNotNull(route.pointNear(at(50.0, 5.0)))
        val second = checkNotNull(route.pointNear(at(200.0, 5.0)))

        assertEquals(6_000.0, first.timestampMillis.toDouble(), 1.0)
        assertEquals(31_000.0, second.timestampMillis.toDouble(), 1.0)
        assertTrue(distanceMeters(at(50.0), first.position) < 0.01)
        assertTrue(distanceMeters(at(200.0), second.position) < 0.01)
    }

    @Test
    fun tapsDoNotCreateTimesAcrossGpsGaps() {
        val route = WalkRoute(listOf(
            listOf(point(0.0, 0), point(100.0, 20_000)),
            listOf(point(500.0, 80_000), point(600.0, 100_000)),
        ))

        assertNull(route.pointNear(at(300.0)))
        assertEquals(90_000.0, checkNotNull(route.pointNear(at(550.0))).timestampMillis.toDouble(), 1.0)
    }

    @Test
    fun inspectionUsesOnlyTheSelectedTimeRange() {
        val selected = WalkRoute(listOf(listOf(point(0.0, 0), point(400.0, 80_000))))
            .cut(20_000, 60_000)

        assertNull(selected.pointNear(at(0.0)))
        assertNull(selected.pointNear(at(400.0)))
        assertEquals(40_000.0, checkNotNull(selected.pointNear(at(200.0))).timestampMillis.toDouble(), 1.0)
        assertEquals(20_000L, checkNotNull(selected.pointNear(at(100.0))).timestampMillis)
        assertEquals(60_000L, checkNotNull(selected.pointNear(at(300.0))).timestampMillis)
    }

    @Test
    fun tappingFarAwayReturnsNoMatch() {
        val route = WalkRoute(listOf(listOf(point(0.0, 0), point(100.0, 20_000))))

        assertNull(route.pointNear(at(50.0, 100.0)))
        assertNull(route.pointNear(at(50.0, 5.0), maxDistanceMeters = 1.0))
        assertTrue(route.pointNear(at(50.0, 5.0), maxDistanceMeters = 10.0) != null)
    }

    @Test
    fun emptyAndSinglePointRoutesAreHandled() {
        assertNull(WalkRoute(emptyList()).pointNear(at(0.0)))
        val route = WalkRoute(listOf(listOf(point(100.0, 7_000))))

        assertEquals(7_000L, checkNotNull(route.pointNear(at(100.0))).timestampMillis)
        assertNull(route.pointNear(at(200.0)))
    }

    @Test
    fun stationaryPointsDoNotDivideByZero() {
        val route = WalkRoute(listOf(listOf(point(0.0, 1_000), point(0.0, 3_000))))

        assertEquals(1_000L, checkNotNull(route.pointNear(at(0.0))).timestampMillis)
    }

    @Test
    fun dateLineCrossingUsesTheShortArc() {
        val route = WalkRoute(listOf(listOf(
            RoutePoint(GeoPoint(0.0, 179.999), 1_000),
            RoutePoint(GeoPoint(0.0, -179.999), 21_000),
        )))

        assertEquals(11_000.0, checkNotNull(route.pointNear(GeoPoint(0.0, 180.0))).timestampMillis.toDouble(), 1.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidTapDistanceIsRejected() {
        WalkRoute(emptyList()).pointNear(at(0.0), Double.NaN)
    }
}
