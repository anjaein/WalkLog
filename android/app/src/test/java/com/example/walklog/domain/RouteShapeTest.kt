package com.example.walklog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteShapeTest {
    @Test
    fun eastWestWalkFillsTheBoxWidthAndSitsInTheMiddle() {
        val shape = fitRouteToBox(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.91)), boxAspect = 2f)

        assertEquals(0f, shape.first().x, EPS)
        assertEquals(1f, shape.last().x, EPS)
        assertEquals(0.5f, shape.first().y, EPS)
        assertEquals(0.5f, shape.last().y, EPS)
    }

    @Test
    fun northIsUp() {
        val shape = fitRouteToBox(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.56, 126.90)), boxAspect = 1f)

        assertEquals(1f, shape.first().y, EPS)
        assertEquals(0f, shape.last().y, EPS)
    }

    @Test
    fun squareWalkKeepsItsShapeInAWideBox() {
        // 위도 37.55도에서 경도 0.01도는 위도 0.01도보다 짧아서, 같은 길이로 보이려면 경도를 1/cos(위도)만큼 더 벌린다
        val lngSpan = 0.01 / kotlin.math.cos(37.55 * kotlin.math.PI / 180.0)
        val square = listOf(
            GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.90 + lngSpan),
            GeoPoint(37.56, 126.90 + lngSpan), GeoPoint(37.56, 126.90),
        )

        val shape = fitRouteToBox(square, boxAspect = 2f)

        // 세로를 꽉 채우고, 가로는 상자 폭의 절반(정사각형)만 가운데에 쓴다
        assertEquals(0.25f, shape.minOf { it.x }, EPS)
        assertEquals(0.75f, shape.maxOf { it.x }, EPS)
        assertEquals(0f, shape.minOf { it.y }, EPS)
        assertEquals(1f, shape.maxOf { it.y }, EPS)
    }

    @Test
    fun longRouteIsThinnedButKeepsBothEnds() {
        val points = List(1000) { GeoPoint(37.55 + it * 0.00001, 126.90 + (it % 7) * 0.00001) }

        val shape = fitRouteToBox(points, boxAspect = 1.5f, maxPoints = 50)
        val all = fitRouteToBox(points, boxAspect = 1.5f, maxPoints = 1000)

        assertEquals(50, shape.size)
        assertEquals(all.first(), shape.first())
        assertEquals(all.last(), shape.last())
    }

    @Test
    fun tooFewOrSamePointsGiveNothingToDraw() {
        assertTrue(fitRouteToBox(emptyList(), 1f).isEmpty())
        assertTrue(fitRouteToBox(listOf(GeoPoint(37.55, 126.90)), 1f).isEmpty())
        assertTrue(fitRouteToBox(List(3) { GeoPoint(37.55, 126.90) }, 1f).isEmpty())
    }

    @Test
    fun everyPointStaysInsideTheBox() {
        val points = List(40) { GeoPoint(37.5 + kotlin.math.sin(it / 5.0) * 0.01, 126.9 + it * 0.0007) }

        fitRouteToBox(points, boxAspect = 362f / 180f).forEach {
            assertTrue(it.x in 0f..1f && it.y in 0f..1f)
        }
    }

    @Test
    fun courseMarksUseTheSameBoxAsTheLine() {
        val line = listOf(GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.91))

        val shape = fitCourseToBox(listOf(line), listOf(GeoPoint(37.55, 126.905)), boxAspect = 2f)!!

        assertEquals(fitRouteToBox(line, boxAspect = 2f), shape.segments.single())
        assertEquals(0.5f, shape.marks.single().x, EPS)
        assertEquals(0.5f, shape.marks.single().y, EPS)
        assertEquals(0.5f, shape.markFractions.single(), EPS)
    }

    @Test
    fun markFractionSkipsTheGapBetweenSegments() {
        val first = listOf(GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.91))
        val second = listOf(GeoPoint(37.55, 126.93), GeoPoint(37.55, 126.94))

        val shape = fitCourseToBox(listOf(first, second), listOf(GeoPoint(37.55, 126.93)), boxAspect = 1f)!!

        assertEquals(2, shape.segments.size)
        assertEquals(0.5f, shape.markFractions.single(), EPS)
    }

    @Test
    fun markOutsideTheLineDoesNotChangeTheLine() {
        val line = listOf(GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.91))

        val shape = fitCourseToBox(listOf(line), listOf(GeoPoint(37.56, 126.95)), boxAspect = 2f)!!

        assertEquals(fitRouteToBox(line, boxAspect = 2f), shape.segments.single())
        assertTrue(shape.marks.single().x > 1f)
        assertEquals(1f, shape.markFractions.single(), EPS)
    }

    @Test
    fun singlePointSegmentDoesNotShiftMarkFractions() {
        val first = listOf(GeoPoint(37.55, 126.90), GeoPoint(37.55, 126.91))
        val lone = listOf(GeoPoint(37.55, 126.92))
        val last = listOf(GeoPoint(37.55, 126.93), GeoPoint(37.55, 126.94))

        val shape = fitCourseToBox(listOf(first, lone, last), listOf(GeoPoint(37.55, 126.935)), boxAspect = 1f)!!

        assertEquals(3, shape.segments.size)
        assertEquals(0.75f, shape.markFractions.single(), EPS)
    }

    @Test
    fun courseWithoutALineGivesNothingToDraw() {
        assertEquals(null, fitCourseToBox(listOf(listOf(GeoPoint(37.55, 126.90))), emptyList(), 1f))
        assertEquals(null, fitCourseToBox(emptyList(), listOf(GeoPoint(37.55, 126.90)), 1f))
    }

    private companion object {
        const val EPS = 0.0001f
    }
}
