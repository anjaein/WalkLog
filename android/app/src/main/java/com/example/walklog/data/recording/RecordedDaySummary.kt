package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.toGpsPoint
import com.example.walklog.data.model.toGpsSegments
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.cleanRecordedSegments

/** 그날 걸은 길. "기록하기"로 나뉜 조각마다 따로 튐을 거른다. 거리 · 걸은 시간은 조각을 모두 더한 값이다. */
fun DayRecording.walkedRoute(): WalkRoute = cleanRecordedSegments(points.toGpsSegments())

internal data class RecordedDaySummary(val distanceMeters: Double, val walkedMillis: Long)

/**
 * "기록하기"로 나뉜 조각마다 튐을 거른 뒤 더한 거리 · 걸은 시간. 거르고 남은 점이 하나도 없으면 null(기록 없음).
 * 조각끼리는 따로 걸러서, 기록을 멈춘 사이 옮겨 간 거리가 더해지지 않는다.
 */
internal fun summarizeRecordedDay(points: List<RoutePoint>): RecordedDaySummary? {
    val routes = points.groupBy(RoutePoint::segment).values.map { segment ->
        cleanGpsRoute(segment.mapNotNull(RoutePoint::toGpsPoint))
    }
    // 점이 하나뿐이거나 제자리에서만 찍힌 날은 걸은 거리가 0이라 기록 없음으로 친다
    if (routes.sumOf { it.distanceMeters } <= 0.0) return null
    return RecordedDaySummary(
        distanceMeters = routes.sumOf { it.distanceMeters },
        walkedMillis = routes.sumOf { it.recordedMillis },
    )
}

/** 걸은 시간을 (시간, 분)으로. 1시간이 안 되면 시간은 0. */
internal fun walkedHoursAndMinutes(walkedMillis: Long): Pair<Int, Int> {
    val minutes = (walkedMillis.coerceAtLeast(0) / 60_000).toInt()
    return minutes / 60 to minutes % 60
}
