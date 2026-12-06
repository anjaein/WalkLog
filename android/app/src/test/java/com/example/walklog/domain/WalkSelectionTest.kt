package com.example.walklog.domain

import org.junit.Assert.*
import org.junit.Test

class WalkSelectionTest {
    private val route = cleanGpsRoute(listOf(RoutePoint(GeoPoint(37.5, 127.0), 10_000),
        RoutePoint(GeoPoint(37.5, 127.0001), 20_000), RoutePoint(GeoPoint(37.5, 127.0002), 30_000)))

    @Test fun chosenWindowIsKeptWhenPreciseTrimChanges() {
        val selected = route.selection(0, 40_000)!!.trim(15_000, 25_000)
        assertEquals(0L, selected.selectedStart)
        assertEquals(40_000L, selected.selectedEnd)
        assertEquals(15_000L, selected.start)
        assertEquals(25_000L, selected.end)
    }
    @Test fun trimmingCannotEscapeTheChosenWindow() {
        val selected = route.selection(12_000, 28_000)!!.trim(0, 50_000)
        assertEquals(12_000L, selected.start)
        assertEquals(28_000L, selected.end)
    }
    @Test fun windowWithoutWalkingPointsIsRejected() {
        assertNull(route.selection(35_000, 40_000))
        assertNull(route.selection(0, 5_000))
    }
}
