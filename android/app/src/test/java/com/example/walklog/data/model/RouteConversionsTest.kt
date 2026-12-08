package com.example.walklog.data.model

import com.example.walklog.domain.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RouteConversionsTest {
    @Test
    fun storedRouteKeepsGpsGapsWhenOpenedAsCourse() {
        val log = WalkLog(
            id = "walk",
            authorId = "author",
            title = "산책",
            startedAt = 10_000L,
            endedAt = 80_000L,
            minutes = 1,
            distanceKm = 0.02,
            place = "",
            visibility = Visibility.PUBLIC,
            route = listOf(
                RoutePoint(37.5, 127.0001, 17_000L),
                RoutePoint(37.5, 127.0, 10_000L),
                RoutePoint(37.5, 127.0020, 75_000L, segment = 1),
                RoutePoint(37.5, 127.0021, 80_000L, segment = 1),
            ),
            photos = listOf(LogPhoto("photo", takenAt = 15_000L, title = "떡갈나무")),
        )

        val route = log.toWalkRoute()
        assertNull(route.positionAt(40_000L))
        assertEquals(listOf(0, 0, 1, 1), route.toLogRoute().map(RoutePoint::segment))
        val course = checkNotNull(log.toSharedCourse())
        assertEquals(2, course.routeSegments.size)
        assertEquals("떡갈나무", course.pins.single().photos.single().title)
        assertEquals(log.photos.single(), log.photoFor(course.pins.single().photos.single()))
        assertNotNull(route.positionAt(15_000L))
    }

    @Test
    fun geoSegmentsFollowSegmentOrderAndDropBrokenPoints() {
        val route = listOf(
            RoutePoint(37.5, 127.0020, 75_000L, segment = 1),
            RoutePoint(37.5, 127.0, 10_000L),
            RoutePoint(999.0, 127.0, 12_000L),
            RoutePoint(37.5, 127.0001, 17_000L),
            RoutePoint(Double.NaN, 127.0, 70_000L, segment = 2),
            RoutePoint(37.5, 127.0021, 80_000L, segment = 1),
        )

        assertEquals(
            listOf(
                listOf(GeoPoint(37.5, 127.0), GeoPoint(37.5, 127.0001)),
                listOf(GeoPoint(37.5, 127.0020), GeoPoint(37.5, 127.0021)),
            ),
            route.toGeoSegments(),
        )
        assertEquals(emptyList<List<GeoPoint>>(), emptyList<RoutePoint>().toGeoSegments())
    }
}
