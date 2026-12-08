package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import java.util.TimeZone

/** "기록하기"를 한 번 누른 동안의 조각. [endsAt]은 시작한 날의 다음 자정이다. */
internal data class RecordingSegment(val startedAt: Long, val endsAt: Long, val segment: Int)

/** 오늘 기록이 있으면 그 뒤 번호로 새 조각을 연다. */
internal fun startSegment(now: Long, todayPoints: List<RoutePoint>, zone: TimeZone = TimeZone.getDefault()) =
    RecordingSegment(
        startedAt = now,
        endsAt = nextDayStartAfter(now, zone),
        segment = (todayPoints.maxOfOrNull(RoutePoint::segment) ?: -1) + 1,
    )

internal sealed interface FixDecision {
    data class Keep(val point: RoutePoint) : FixDecision
    data object Skip : FixDecision
    data object End : FixDecision
}

/**
 * 위치를 받았을 때 할 일. 자정이 지났으면 끝내고, 시작 전에 잡힌 점은 버린다.
 * 위치 서비스가 처음에 예전에 잡아 둔 점을 먼저 줄 수 있어서, 그 점이 새 조각 앞에 붙지 않게 한다.
 */
internal fun RecordingSegment.decide(fix: RoutePoint, now: Long): FixDecision = when {
    now >= endsAt -> FixDecision.End
    fix.recordedAt < startedAt -> FixDecision.Skip
    else -> FixDecision.Keep(fix.copy(segment = segment))
}
