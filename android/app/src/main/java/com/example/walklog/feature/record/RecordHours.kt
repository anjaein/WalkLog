package com.example.walklog.feature.record

import com.example.walklog.domain.WalkRoute
import java.util.Calendar
import java.util.TimeZone

internal const val DAY_HOURS = 24

/** ① 시간 고르기에서 고른 시간. 시작은 0~23시, 끝은 1~24시이고 시작이 끝보다 늘 앞이다. */
internal data class HourRange(val start: Int, val end: Int) {
    init {
        require(start in 0 until DAY_HOURS && end in start + 1..DAY_HOURS)
    }

    /** 시작을 끝 이후로 옮기면 끝을 한 시간 뒤로 민다 (프로토타입 휠과 같다). */
    fun withStart(hour: Int): HourRange {
        val start = hour.coerceIn(0, DAY_HOURS - 1)
        return HourRange(start, if (start >= end) start + 1 else end)
    }

    /** 끝을 시작 이전으로 옮기면 시작을 한 시간 앞으로 당긴다. */
    fun withEnd(hour: Int): HourRange {
        val end = hour.coerceIn(1, DAY_HOURS)
        return HourRange(if (end <= start) end - 1 else start, end)
    }
}

// 기록이 없는 날의 기본값. 프로토타입 ?empty=1 과 같다
internal val EMPTY_DAY_HOURS = HourRange(18, 19)

/**
 * 그날 0시 ~ 24시의 매 시 정각 epoch 밀리초(25개). 기기 시간대의 벽시계 시각 기준이라,
 * 서머타임이 있는 시간대에서도 "18시"가 그 시간대의 18시를 가리킨다.
 */
internal fun hourBounds(dayStartMillis: Long, zone: TimeZone = TimeZone.getDefault()): List<Long> {
    val calendar = Calendar.getInstance(zone).apply { timeInMillis = dayStartMillis }
    val year = calendar.get(Calendar.YEAR)
    val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
    return (0..DAY_HOURS).map { hour ->
        Calendar.getInstance(zone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_YEAR, dayOfYear)
            if (hour == DAY_HOURS) add(Calendar.DAY_OF_YEAR, 1) else set(Calendar.HOUR_OF_DAY, hour)
        }.timeInMillis
    }
}

/** 기록한 점이 하나라도 있는 시(0~23). [bounds]는 [hourBounds] 결과다. */
internal fun walkedHours(timestamps: Iterable<Long>, bounds: List<Long>): Set<Int> =
    timestamps.mapNotNullTo(sortedSetOf()) { time ->
        (0 until DAY_HOURS).firstOrNull { time >= bounds[it] && time < bounds[it + 1] }
    }

/** 걸은 시간 중 마지막으로 이어진 덩어리. 18 · 19시를 걸었으면 18시 ~ 20시다. */
internal fun defaultHours(walked: Set<Int>): HourRange {
    val last = walked.filter { it in 0 until DAY_HOURS }.maxOrNull() ?: return EMPTY_DAY_HOURS
    var first = last
    while (first - 1 in walked) first--
    return HourRange(first, last + 1)
}

/** 그날 길에서 고른 시간만 자른다. [bounds]는 [hourBounds] 결과다. */
internal fun WalkRoute.cutToHours(hours: HourRange, bounds: List<Long>): WalkRoute =
    cut(bounds[hours.start], bounds[hours.end])

/** ① · ②의 "다음"이 함께 쓰는 기준. 고른 시간으로 자른 길에 걸은 거리가 있어야 한다. */
internal fun WalkRoute.hasWalk(): Boolean = distanceMeters > 0

/** 고른 시간 안에 찍은 사진만 로그에 넣는다. 촬영 시각을 모르는 사진은 판단할 수 없어서 남긴다. */
internal fun takenInRange(takenAt: Long?, fromMillis: Long, toMillis: Long): Boolean =
    takenAt == null || takenAt in fromMillis..toMillis
