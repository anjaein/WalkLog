package com.example.walklog.domain

data class WalkSelection(val selectedStart: Long, val selectedEnd: Long, val start: Long, val end: Long) {
    init { require(selectedStart <= start && start < end && end <= selectedEnd) }
    fun trim(start: Long, end: Long): WalkSelection {
        val from = start.coerceIn(selectedStart, selectedEnd - 1)
        return copy(start = from, end = end.coerceIn(from + 1, selectedEnd))
    }
}

fun WalkRoute.selection(start: Long, end: Long): WalkSelection? {
    val routeStart = startMillis ?: return null
    val routeEnd = endMillis ?: return null
    val from = maxOf(routeStart, start)
    val to = minOf(routeEnd, end)
    return if (from < to) WalkSelection(start, end, from, to) else null
}
