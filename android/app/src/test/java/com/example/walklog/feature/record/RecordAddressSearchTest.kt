package com.example.walklog.feature.record

import com.example.walklog.data.place.PlaceResult
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordAddressSearchTest {

    // 위도 1도 ≈ 111,195m
    private val metersPerLatitude = 111_195.0
    private val lat = 37.55

    // 동서로 약 880m 곧은 길
    private val route = WalkRoute(
        listOf(listOf(RoutePoint(GeoPoint(lat, 126.90), 0L), RoutePoint(GeoPoint(lat, 126.91), 600_000L))),
    )

    private fun placeNorth(name: String, meters: Double, lng: Double = 126.905) =
        PlaceResult(name, "", GeoPoint(lat + meters / metersPerLatitude, lng))

    @Test
    fun rank_sortsByDistanceToCourse() {
        val rows = rankByCourse(listOf(placeNorth("far", 1_200.0), placeNorth("near", 20.0), placeNorth("mid", 140.0)), route)
        assertEquals(listOf("near", "mid", "far"), rows.map { it.title })
        assertEquals(20.0, rows.first().distanceMeters!!, 1.0)
    }

    @Test
    fun rank_snapsToNearestPointOnCourse() {
        val row = rankByCourse(listOf(placeNorth("a", 100.0, lng = 126.903)), route).single()
        val point = row.onCourse!!
        assertEquals(lat, point.latitude, 1e-6)
        assertEquals(126.903, point.longitude, 1e-6)
        assertEquals(placeNorth("a", 100.0, lng = 126.903).position, row.place)
    }

    @Test
    fun far_isBeyondThreshold() {
        val rows = rankByCourse(listOf(placeNorth("in", ADDRESS_FAR_METERS - 10), placeNorth("out", ADDRESS_FAR_METERS + 10)), route)
        assertFalse(rows[0].far)
        assertTrue(rows[1].far)
    }

    @Test
    fun emptyCourse_marksEverythingFar() {
        val rows = rankByCourse(listOf(placeNorth("a", 10.0)), WalkRoute(emptyList()))
        assertNull(rows.single().distanceMeters)
        assertTrue(rows.single().far)
    }

    @Test
    fun center_isMiddleOfCourseBounds() {
        val center = courseCenter(route)!!
        assertEquals(lat, center.latitude, 1e-9)
        assertEquals(126.905, center.longitude, 1e-9)
        assertNull(courseCenter(WalkRoute(emptyList())))
    }

    @Test
    fun distance_metersBelowOneKmAndKmAbove() {
        assertEquals(CourseDistance("20", kilometers = false), courseDistance(20.4))
        assertEquals(CourseDistance("999", kilometers = false), courseDistance(999.4))
        assertEquals(CourseDistance("1.0", kilometers = true), courseDistance(999.6))
        assertEquals(CourseDistance("1.2", kilometers = true), courseDistance(1_200.0))
    }
}
