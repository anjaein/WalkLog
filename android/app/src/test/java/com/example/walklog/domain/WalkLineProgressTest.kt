package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkLineProgressTest {
    @Test
    fun splitRetainsGapsAndSharesTheProgressPoint() {
        val start = GeoPoint(37.55, 126.90)
        val turn = GeoPoint(37.55, 126.91)
        val finish = GeoPoint(37.55, 126.92)
        val resumed = GeoPoint(37.56, 126.93)
        val end = GeoPoint(37.56, 126.94)
        val segments = listOf(listOf(start, turn, finish), listOf(resumed, end))

        val lines = splitWalkLine(segments, distanceMeters(start, turn) * .5)

        assertEquals(listOf(false, true, true), lines.map { it.second })
        assertEquals(lines[0].first.last(), lines[1].first.first())
        assertEquals(finish, lines[1].first.last())
        assertEquals(listOf(resumed, end), lines[2].first)
        assertTrue(splitWalkLine(segments, Double.MAX_VALUE).none { it.second })
    }
}
