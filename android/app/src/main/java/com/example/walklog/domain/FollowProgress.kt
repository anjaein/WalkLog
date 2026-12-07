package com.example.walklog.domain

import kotlin.math.roundToInt

// 실내 · 건물 사이에서 수십 m 튀는 위치를 거른다
private const val FOLLOW_MAX_ACCURACY_METERS = 30.0

/** 따라 걷기 진행에 쓸 만한 위치인지. 정확도를 모르는 위치는 쓴다. */
fun isUsableFollowFix(accuracyMeters: Double?): Boolean =
    accuracyMeters == null || accuracyMeters in 0.0..FOLLOW_MAX_ACCURACY_METERS

/** 코스 주인이 [totalMinutes] 걸린 길에서, 남은 거리 비율만큼 남은 분을 어림한다. */
fun remainingWalkMinutes(totalMinutes: Int, totalMeters: Double, coveredMeters: Double): Int {
    if (totalMinutes <= 0 || totalMeters <= 0.0) return 0
    val remaining = (totalMeters - coveredMeters).coerceIn(0.0, totalMeters)
    return (totalMinutes * remaining / totalMeters).roundToInt()
}
