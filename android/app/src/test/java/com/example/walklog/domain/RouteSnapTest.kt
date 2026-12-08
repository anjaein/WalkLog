package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteSnapTest {
    private fun at(east: Double, north: Double = 0.0) = GeoPoint(north / 111_195.0, east / 111_195.0)

    private fun point(east: Double, time: Long) = RoutePoint(at(east), time)

    private val twoPieces = WalkRoute(listOf(
        listOf(point(0.0, 0), point(100.0, 20_000)),
        listOf(point(500.0, 80_000), point(600.0, 100_000)),
    ))

    @Test
    fun nearestPoint_snapsFarTapsOntoTheRoute() {
        val snapped = checkNotNull(twoPieces.nearestPoint(at(50.0, 300.0)))

        assertEquals(10_000.0, snapped.timestampMillis.toDouble(), 1.0)
        assertTrue(distanceMeters(at(50.0), snapped.position) < 0.01)
    }

    @Test
    fun nearestPoint_inTheGapPicksTheCloserPiece() {
        assertEquals(20_000L, checkNotNull(twoPieces.nearestPoint(at(200.0))).timestampMillis)
        assertEquals(80_000L, checkNotNull(twoPieces.nearestPoint(at(450.0))).timestampMillis)
    }

    @Test
    fun nearestPoint_staysInsideTheCutRange() {
        val cut = WalkRoute(listOf(listOf(point(0.0, 0), point(400.0, 80_000)))).cut(20_000, 60_000)

        assertEquals(20_000L, checkNotNull(cut.nearestPoint(at(-50.0))).timestampMillis)
        assertEquals(60_000L, checkNotNull(cut.nearestPoint(at(900.0))).timestampMillis)
    }

    @Test
    fun pointAtTime_clampsToTheRouteTimes() {
        val before = checkNotNull(twoPieces.pointAtTime(-5_000))
        val after = checkNotNull(twoPieces.pointAtTime(500_000))

        assertEquals(0L, before.timestampMillis)
        assertEquals(100_000L, after.timestampMillis)
        assertTrue(distanceMeters(at(600.0), after.position) < 0.01)
    }

    @Test
    fun pointAtTime_interpolatesInsideAPiece() {
        val middle = checkNotNull(twoPieces.pointAtTime(90_000))

        assertEquals(90_000L, middle.timestampMillis)
        assertTrue(distanceMeters(at(550.0), middle.position) < 0.01)
    }

    @Test
    fun pointAtTime_inAGapMovesToTheCloserEndInTime() {
        // 20초에 멈췄다가 80초에 다시 걸었다. 40초는 앞 조각 끝, 70초는 뒤 조각 처음이 더 가깝다
        assertEquals(20_000L, checkNotNull(twoPieces.pointAtTime(40_000)).timestampMillis)
        assertEquals(80_000L, checkNotNull(twoPieces.pointAtTime(70_000)).timestampMillis)
    }

    // 동쪽으로 200m 갔다가 북쪽 3m 옆으로 돌아온 길. 갈 때는 0 ~ 200초, 올 때는 200 ~ 400초
    private val outAndBack = WalkRoute(listOf(listOf(
        RoutePoint(at(0.0), 0), RoutePoint(at(200.0), 200_000),
        RoutePoint(at(200.0, 3.0), 210_000), RoutePoint(at(0.0, 3.0), 410_000),
    )))

    @Test
    fun pointAlong_staysOnTheSamePassOfAnOutAndBackRoute() {
        // 손가락은 돌아오는 길에 더 가깝지만, 핀은 가는 길(50초)에서 끌기 시작했다
        val finger = at(60.0, 2.0)
        assertTrue(checkNotNull(outAndBack.nearestPoint(finger)).timestampMillis > 300_000)

        val dragged = checkNotNull(outAndBack.pointAlong(finger, currentMillis = 50_000, toleranceMeters = 20.0))

        assertEquals(60_000.0, dragged.timestampMillis.toDouble(), 100.0)
    }

    @Test
    fun pointAlong_fromTheReturnPassStaysOnIt() {
        val dragged = checkNotNull(outAndBack.pointAlong(at(60.0, 0.5), currentMillis = 360_000, toleranceMeters = 20.0))

        assertEquals(350_000.0, dragged.timestampMillis.toDouble(), 100.0)
    }

    @Test
    fun pointAlong_followsTheFingerAlongThePass() {
        var time = 20_000L
        for (east in listOf(30.0, 60.0, 120.0, 180.0)) {
            time = checkNotNull(outAndBack.pointAlong(at(east, 2.5), time, toleranceMeters = 20.0)).timestampMillis
            assertEquals(east * 1_000, time.toDouble(), 100.0)
        }
    }

    @Test
    fun pointAlong_jumpsToTheNearestPointWhenTheFingerLeavesThePass() {
        // 길을 따라 이어지는 점이 가장 가까운 점보다 tolerance 넘게 멀면 가장 가까운 점으로 간다
        val dragged = checkNotNull(outAndBack.pointAlong(at(150.0, 3.0), currentMillis = 50_000, toleranceMeters = 1.0))

        assertEquals(260_000.0, dragged.timestampMillis.toDouble(), 100.0)
    }

    @Test
    fun pointAlong_walksPastWhereTheWalkerStoodStill() {
        val paused = WalkRoute(listOf(listOf(
            point(0.0, 0), point(50.0, 50_000), point(50.0, 60_000), point(50.0, 70_000), point(100.0, 120_000),
        )))

        val dragged = checkNotNull(paused.pointAlong(at(80.0, 1.0), currentMillis = 20_000, toleranceMeters = 20.0))

        assertEquals(100_000.0, dragged.timestampMillis.toDouble(), 100.0)
    }

    @Test
    fun emptyRoute_hasNoPoints() {
        val empty = WalkRoute(emptyList())

        assertNull(empty.nearestPoint(at(0.0)))
        assertNull(empty.pointAtTime(0))
        assertNull(empty.pointAlong(at(0.0), 0, 10.0))
    }
}
