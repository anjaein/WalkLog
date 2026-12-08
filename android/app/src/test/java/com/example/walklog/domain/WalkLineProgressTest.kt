package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkLineProgressTest {
    private val start = GeoPoint(37.55, 126.90)
    private val turn = GeoPoint(37.55, 126.91)
    private val finish = GeoPoint(37.55, 126.92)
    private val resumed = GeoPoint(37.56, 126.93)
    private val end = GeoPoint(37.56, 126.94)
    private val segments = listOf(listOf(start, turn, finish), listOf(resumed, end))

    @Test
    fun splitRetainsGapsAndSharesTheProgressPoint() {
        val lines = splitWalkLine(segments, distanceMeters(start, turn) * .5)

        assertEquals(2, lines.size)
        assertEquals(listOf(false, true), lines[0].map { it.second })
        assertEquals(lines[0][0].first.last(), lines[0][1].first.first())
        assertEquals(finish, lines[0][1].first.last())
        assertEquals(listOf(listOf(resumed, end) to true), lines[1])
        assertTrue(splitWalkLine(segments, Double.MAX_VALUE).flatten().none { it.second })
    }

    @Test
    fun eachGpsSegmentBecomesItsOwnLine() {
        val lines = splitWalkLine(segments, null)

        assertEquals(listOf(listOf(segments[0] to false), listOf(segments[1] to false)), lines)
    }

    @Test
    fun linesShorterThanTwoPointsAreDropped() {
        val withLonePoint = listOf(listOf(start), listOf(turn, finish), emptyList())

        assertEquals(listOf(listOf(listOf(turn, finish) to false)), splitWalkLine(withLonePoint, null))
        assertEquals(listOf(listOf(listOf(turn, finish) to false)), splitWalkLine(withLonePoint, Double.MAX_VALUE))
        assertEquals(listOf(listOf(listOf(turn, finish) to true)), splitWalkLine(withLonePoint, 0.0))
    }

    @Test
    fun coveredExactlyTheFirstPiece_splitsAtItsEnd() {
        val lines = splitWalkLine(listOf(listOf(start, turn, finish)), distanceMeters(start, turn))

        assertEquals(listOf(listOf(listOf(start, turn) to false, listOf(turn, finish) to true)), lines)
    }

    @Test
    fun zeroLengthPieces_neverDivideByZeroOrDrawAnEmptyWalkedLine() {
        val standing = listOf(listOf(start, start, turn))

        assertEquals(listOf(listOf(listOf(start, start, turn) to true)), splitWalkLine(standing, 0.0))
        val half = splitWalkLine(standing, distanceMeters(start, turn) * .5)
        assertEquals(listOf(false, true), half.single().map { it.second })
        assertEquals(listOf(start, start), half.single()[0].first.take(2))
        assertTrue(half.flatten().flatMap { it.first }.all { it.latitude.isFinite() && it.longitude.isFinite() })
    }
}
