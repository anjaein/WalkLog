package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowProgressTest {
    @Test
    fun inaccurateFixesAreSkippedButUnknownAccuracyIsKept() {
        assertTrue(isUsableFollowFix(null))
        assertTrue(isUsableFollowFix(30.0))
        assertFalse(isUsableFollowFix(31.0))
        assertFalse(isUsableFollowFix(-1.0))
    }

    @Test
    fun remainingMinutesFollowTheRemainingDistance() {
        assertEquals(40, remainingWalkMinutes(40, 1000.0, 0.0))
        assertEquals(10, remainingWalkMinutes(40, 1000.0, 750.0))
        assertEquals(0, remainingWalkMinutes(40, 1000.0, 1200.0))
        assertEquals(0, remainingWalkMinutes(40, 0.0, 0.0))
    }

    @Test
    fun progressShapeSplitsAtTheWalkedDistance() {
        val start = GeoPoint(37.55, 126.90)
        val end = GeoPoint(37.55, 126.91)
        val total = distanceMeters(start, end)

        val shape = checkNotNull(fitFollowProgressToBox(listOf(listOf(start, end)), total / 2, boxAspect = 2f))

        assertEquals(0f, shape.start.x, EPS)
        assertEquals(1f, shape.end.x, EPS)
        assertEquals(0.5f, shape.current.x, 0.01f)
        assertEquals(shape.current, shape.walked.single().last())
        assertEquals(shape.current, shape.ahead.single().first())
    }

    @Test
    fun beforeWalkingTheCurrentSpotIsTheStartAndAfterArrivingItIsTheEnd() {
        val route = listOf(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.56, 126.90), GeoPoint(37.56, 126.91)))

        val before = checkNotNull(fitFollowProgressToBox(route, 0.0, boxAspect = 1f))
        val after = checkNotNull(fitFollowProgressToBox(route, Double.MAX_VALUE, boxAspect = 1f))

        assertEquals(before.start, before.current)
        assertTrue(before.walked.isEmpty())
        assertEquals(after.end, after.current)
        assertTrue(after.ahead.isEmpty())
    }

    @Test
    fun aRouteWithoutLengthCannotBeDrawn() {
        assertNull(fitFollowProgressToBox(listOf(listOf(GeoPoint(37.55, 126.90))), 0.0, boxAspect = 1f))
    }

    private companion object {
        const val EPS = 1e-4f
    }
}
