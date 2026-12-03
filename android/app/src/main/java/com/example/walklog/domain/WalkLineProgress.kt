package com.example.walklog.domain

internal fun splitWalkLine(segments: List<List<GeoPoint>>, coveredMeters: Double?): List<Pair<List<GeoPoint>, Boolean>> {
    if (coveredMeters == null) return segments.map { it to false }
    var remainingCovered: Double = coveredMeters
    return buildList {
        for (segment in segments) {
            val walked = mutableListOf<GeoPoint>()
            val ahead = mutableListOf<GeoPoint>()
            for ((start, end) in segment.zipWithNext()) {
                val length = distanceMeters(start, end)
                if (remainingCovered >= length && ahead.isEmpty()) {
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
            if (walked.isNotEmpty()) add(walked to false)
            if (ahead.isNotEmpty()) add(ahead to true)
        }
    }
}
