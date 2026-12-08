package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class RecordingGlyphTest {
    @Test
    fun shortWalkIsDrawnSmallInTheMiddleInsteadOfFillingTheBox() {
        val glyph = glyph(listOf(straight(0.0, 0.0, 50.0, 0.0)), boxAspect = 2f)!!

        // 긴 변(가로)이 300 m를 보여 주므로 50 m는 가로의 1/6이다
        val line = glyph.lines.single()
        assertEquals(0.5f - 1f / 12f, line.first().x, EPS)
        assertEquals(0.5f + 1f / 12f, line.last().x, EPS)
        assertEquals(0.5f, line.first().y, EPS)
    }

    @Test
    fun shortWalkInATallBoxUsesTheLongerSideForTheMinimumView() {
        val glyph = glyph(listOf(straight(0.0, 0.0, 50.0, 0.0)), boxAspect = 0.5f)!!

        // 세로가 300 m, 가로는 150 m를 보여 준다
        val line = glyph.lines.single()
        assertEquals(1f / 3f, line.last().x - line.first().x, EPS)
    }

    @Test
    fun longWalkFillsTheBox() {
        val glyph = glyph(listOf(straight(0.0, 0.0, 1000.0, 0.0)), boxAspect = 2f)!!

        assertEquals(0f, glyph.start.x, EPS)
        assertEquals(1f, glyph.end.x, EPS)
    }

    @Test
    fun northIsUp() {
        val glyph = glyph(listOf(straight(0.0, 0.0, 0.0, 500.0)), boxAspect = 1f)!!

        assertEquals(1f, glyph.start.y, EPS)
        assertEquals(0f, glyph.end.y, EPS)
    }

    @Test
    fun longStopIsFoldedIntoOnePoint() {
        val glyph = glyph(listOf(walkWithStop(stopSeconds = 20 * 60)), boxAspect = 1f)!!

        // 동쪽으로 걷고, 머문 곳 한 점, 북쪽으로 걷기
        assertTrue(glyph.lines.single().size <= 4)
    }

    @Test
    fun shortPauseIsNotFolded() {
        val glyph = glyph(listOf(walkWithStop(stopSeconds = 60)), boxAspect = 1f)!!

        assertTrue(glyph.lines.single().size > 4)
    }

    @Test
    fun slowWalkingIsNotMistakenForAStop() {
        // 초속 0.5 m로 10분 동안 북쪽으로 300 m
        val slow = List(61) { RoutePoint(atMeters(0.0, it * 5.0), it * 10_000L) }

        val glyph = glyph(listOf(slow), boxAspect = 1f)!!

        assertEquals(1f, glyph.start.y, EPS)
        assertEquals(0f, glyph.end.y, EPS)
    }

    @Test
    fun onlyStandingStillGivesNothingToDraw() {
        assertNull(glyph(listOf(stop(200.0, 0.0, startSeconds = 0, seconds = 20 * 60)), boxAspect = 1f))
    }

    @Test
    fun farApartSegmentsArePulledTogetherWithAConnector() {
        val morning = straight(0.0, 0.0, 500.0, 0.0)
        val evening = straight(8000.0, 0.0, 8500.0, 0.0, startSeconds = 3600)

        val glyph = glyph(listOf(morning, evening), boxAspect = 2f)!!

        // 틈은 큰 구간(500 m)의 절반인 250 m로 줄어 전체 1250 m가 된다. 두 구간은 같은 비율이라 길이가 같다
        assertEquals(0f, glyph.lines[0].first().x, EPS)
        assertEquals(0.4f, glyph.lines[0].last().x, EPS)
        assertEquals(0.6f, glyph.lines[1].first().x, EPS)
        assertEquals(1f, glyph.lines[1].last().x, EPS)
        val connector = glyph.gapConnectors.single()
        assertEquals(glyph.lines[0].last(), connector.first)
        assertEquals(glyph.lines[1].first(), connector.second)
    }

    @Test
    fun nearbySegmentsKeepTheirRealGapWithoutAConnector() {
        val first = straight(0.0, 0.0, 500.0, 0.0)
        val second = straight(550.0, 0.0, 1050.0, 0.0, startSeconds = 600)

        val glyph = glyph(listOf(first, second), boxAspect = 2f)!!

        assertTrue(glyph.gapConnectors.isEmpty())
        assertEquals(500f / 1050f, glyph.lines[0].last().x, EPS)
        assertEquals(550f / 1050f, glyph.lines[1].first().x, EPS)
    }

    @Test
    fun pulledSegmentDoesNotLandOnTopOfTheEarlierOne() {
        val first = straight(0.0, 0.0, 500.0, 0.0)
        val headingBack = straight(8000.0, 0.0, 7500.0, 0.0, startSeconds = 3600)

        val glyph = glyph(listOf(first, headingBack), boxAspect = 2f)!!

        assertEquals(1, glyph.gapConnectors.size)
        assertTrue(glyph.lines[1].minOf { it.x } > glyph.lines[0].maxOf { it.x })
    }

    @Test
    fun segmentsThatReallyOverlapAreNotMoved() {
        val first = straight(0.0, 0.0, 500.0, 0.0)
        val crossing = straight(250.0, 3000.0, 250.0, -100.0, startSeconds = 3600)

        val glyph = glyph(listOf(first, crossing), boxAspect = 1f)!!

        assertTrue(glyph.gapConnectors.isEmpty())
        // 실제처럼 두 번째 구간이 첫 구간을 가로지른다
        val firstY = glyph.lines[0].first().y
        assertTrue(glyph.lines[1].first().y < firstY && glyph.lines[1].last().y > firstY)
    }

    @Test
    fun manySegmentsHaveOneStartAndOneEnd() {
        val segments = listOf(
            straight(0.0, 0.0, 200.0, 0.0),
            straight(200.0, 100.0, 0.0, 100.0, startSeconds = 600),
            straight(0.0, 200.0, 200.0, 200.0, startSeconds = 1200),
        )

        val glyph = glyph(segments, boxAspect = 1f)!!

        assertEquals(3, glyph.lines.size)
        assertTrue(glyph.gapConnectors.isEmpty())
        assertEquals(glyph.lines.first().first(), glyph.start)
        assertEquals(glyph.lines.last().last(), glyph.end)
        assertTrue(glyph.start.x < glyph.end.x && glyph.start.y > glyph.end.y)
    }

    @Test
    fun gpsNoiseIsSmoothedButTheEndsStay() {
        val noisy = List(101) { RoutePoint(atMeters(it * 10.0, if (it % 2 == 0) 3.0 else -3.0), it * 8_000L) }

        val glyph = glyph(listOf(noisy), boxAspect = 2f)!!

        val line = glyph.lines.single()
        assertEquals(2, line.size)
        assertEquals(0f, line.first().x, EPS)
        assertEquals(1f, line.last().x, EPS)
        // 남은 두 끝점은 같은 높이라 세로 가운데에 놓인다
        assertEquals(0.5f, line.first().y, EPS)
        assertEquals(0.5f, line.last().y, EPS)
    }

    @Test
    fun realCornersStayAndAreNotSquared() {
        val angle = 30.0 * PI / 180.0
        val east = List(50) { RoutePoint(atMeters(it * 10.0, wobble(it)), it * 8_000L) }
        val diagonal = List(51) {
            RoutePoint(atMeters(500.0 + it * 10.0 * cos(angle), it * 10.0 * sin(angle) + wobble(it)), (50 + it) * 8_000L)
        }

        val small = glyph(listOf(east + diagonal), boxAspect = 72f / 44f)!!
        val large = glyph(listOf(east + diagonal), boxAspect = 360f / 230f)!!

        val line = small.lines.single()
        assertEquals(3, line.size)
        assertEquals(3, large.lines.single().size)
        val aspect = 72f / 44f
        val slope = (line[1].y - line[2].y) / ((line[2].x - line[1].x) * aspect)
        assertEquals(kotlin.math.tan(angle).toFloat(), slope, 0.03f)
    }

    @Test
    fun shapeKeepsItsProportionsInAnyBox() {
        val square = straight(0.0, 0.0, 400.0, 0.0) + straight(400.0, 0.0, 400.0, 400.0, startSeconds = 400).drop(1)

        listOf(72f / 44f, 360f / 230f, 1f, 0.5f).forEach { aspect ->
            val line = glyph(listOf(square), boxAspect = aspect, latitude = 37.55)!!.lines.single()
            val width = (line.maxOf { it.x } - line.minOf { it.x }) * aspect
            val height = line.maxOf { it.y } - line.minOf { it.y }
            assertEquals(width, height, 0.002f)
        }
    }

    @Test
    fun everyPointStaysInsideTheBox() {
        val wiggly = List(200) { RoutePoint(atMeters(it * 7.0, sin(it / 9.0) * 300.0), it * 6_000L) }
        val far = List(50) { RoutePoint(atMeters(12_000.0 + it * 5.0, 9_000.0 + cos(it / 4.0) * 40.0), 4_000_000L + it * 5_000L) }

        listOf(72f / 44f, 360f / 230f, 1f, 0.4f).forEach { aspect ->
            val glyph = glyph(listOf(wiggly, walkWithStop(stopSeconds = 1500), far), boxAspect = aspect)!!
            val points = glyph.lines.flatten() + glyph.gapConnectors.flatMap { listOf(it.first, it.second) }
            points.forEach { assertTrue("$it in $aspect", it.x in -EPS..1f + EPS && it.y in -EPS..1f + EPS) }
        }
    }

    @Test
    fun tooFewPointsGiveNothingToDraw() {
        assertNull(glyph(emptyList(), 1f))
        assertNull(glyph(listOf(emptyList()), 1f))
        assertNull(glyph(listOf(listOf(RoutePoint(atMeters(0.0), 0))), 1f))
        assertNull(glyph(listOf(List(3) { RoutePoint(atMeters(10.0), it * 1_000L) }), 1f))
        assertNull(glyph(listOf(listOf(RoutePoint(atMeters(0.0), 0)), listOf(RoutePoint(atMeters(500.0), 600_000))), 1f))
    }

    @Test
    fun walkRouteOverloadMatchesTheSegments() {
        val press = listOf(straight(0.0, 0.0, 300.0, 0.0), straight(300.0, 50.0, 300.0, 400.0, startSeconds = 600))
        val route = cleanRecordedSegments(press)

        assertEquals(glyph(route.segments, 1.5f), fitRecordingGlyph(route, 1.5f))
    }

    private fun glyph(segments: List<List<RoutePoint>>, boxAspect: Float, latitude: Double = 0.0): RecordingGlyph? =
        fitRecordingGlyph(
            if (latitude == 0.0) segments else segments.map { segment ->
                segment.map { it.copy(position = shiftLatitude(it.position, latitude)) }
            },
            boxAspect,
        )

    /** 초속 1 m로 10 m마다 찍은 직선. */
    private fun straight(
        fromEast: Double,
        fromNorth: Double,
        toEast: Double,
        toNorth: Double,
        startSeconds: Long = 0,
    ): List<RoutePoint> {
        val length = kotlin.math.hypot(toEast - fromEast, toNorth - fromNorth)
        val steps = (length / 10.0).toInt().coerceAtLeast(1)
        return List(steps + 1) {
            val t = it.toDouble() / steps
            RoutePoint(
                atMeters(fromEast + (toEast - fromEast) * t, fromNorth + (toNorth - fromNorth) * t),
                (startSeconds + (length * t).toLong()) * 1_000L,
            )
        }
    }

    /** 반경 17 m 안에서 흔들리는 GPS. */
    private fun stop(east: Double, north: Double, startSeconds: Long, seconds: Long): List<RoutePoint> =
        List((seconds / 10).toInt()) {
            val radius = 5.0 + (it % 4) * 4.0
            RoutePoint(
                atMeters(east + radius * cos(it * 2.4), north + radius * sin(it * 2.4)),
                (startSeconds + it * 10L) * 1_000L,
            )
        }

    private fun walkWithStop(stopSeconds: Long): List<RoutePoint> {
        val east = straight(0.0, 0.0, 170.0, 0.0)
        val cafe = stop(200.0, 0.0, startSeconds = 180, seconds = stopSeconds)
        val north = straight(200.0, 40.0, 200.0, 300.0, startSeconds = 180 + stopSeconds + 30)
        return east + cafe + north
    }

    private fun wobble(index: Int): Double = if (index % 2 == 0) 2.0 else -2.0

    private fun atMeters(east: Double, north: Double = 0.0): GeoPoint =
        GeoPoint(north / METERS_PER_DEGREE, east / METERS_PER_DEGREE)

    /** 적도에서 만든 점을 [latitude]로 옮긴다. 경도 1도가 짧아지는 만큼 경도를 늘려 실제 거리를 지킨다. */
    private fun shiftLatitude(point: GeoPoint, latitude: Double): GeoPoint =
        GeoPoint(latitude + point.latitude, 126.9 + point.longitude / cos(latitude * PI / 180.0))

    private companion object {
        const val EPS = 0.0001f
        const val METERS_PER_DEGREE = 111_195.08
    }
}
