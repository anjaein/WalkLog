package com.example.walklog.domain

/**
 * GPS 가 끊긴 곳마다 나뉜 [segments]를 지도에 그릴 선 목록으로 바꾼다. 바깥 목록 하나가 끊김 없이 이어 그릴 선 하나이고,
 * 그 안의 조각은 (점들, 아직 안 걸은 부분인지)다. 두 점이 안 되는 조각과 그릴 조각이 없는 선은 뺀다.
 */
internal fun splitWalkLine(segments: List<List<GeoPoint>>, coveredMeters: Double?): List<List<Pair<List<GeoPoint>, Boolean>>> {
    if (coveredMeters == null) return segments.filter { it.size > 1 }.map { listOf(it to false) }
    var remainingCovered: Double = coveredMeters
    return segments.map { segment ->
        val walked = mutableListOf<GeoPoint>()
        val ahead = mutableListOf<GeoPoint>()
        for ((start, end) in segment.zipWithNext()) {
            val length = distanceMeters(start, end)
            // 다 걸은 지점 뒤에 제자리 조각(길이 0)이 오면 걸은 쪽에 붙이지 않는다. 붙이면 같은 점 둘로 된 빈 선이 생긴다
            if (remainingCovered > 0 && remainingCovered >= length && ahead.isEmpty()) {
                if (walked.isEmpty()) walked.add(start)
                walked.add(end)
                remainingCovered -= length
            } else if (remainingCovered > 0 && ahead.isEmpty()) {
                val split = interpolate(start, end, remainingCovered / length)
                if (walked.isEmpty()) walked.add(start)
                walked.add(split)
                ahead.add(split)
                ahead.add(end)
                remainingCovered = 0.0
            } else {
                if (ahead.isEmpty()) ahead.add(start)
                ahead.add(end)
            }
        }
        listOf(walked to false, ahead to true).filter { it.first.size > 1 }
    }.filter { it.isNotEmpty() }
}
