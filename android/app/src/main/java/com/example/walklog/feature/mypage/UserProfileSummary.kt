package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.walklog.R
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.domain.GeoPoint
import com.example.walklog.ui.theme.WalkLogColors
import java.util.Calendar
import java.util.TimeZone

/** 주로 걷는 때. 남의 프로필 칩에 '저녁 산책'처럼 보인다. */
enum class WalkTime(@param:StringRes val labelRes: Int) {
    MORNING(R.string.user_profile_walk_morning),
    DAY(R.string.user_profile_walk_day),
    AFTERNOON(R.string.user_profile_walk_afternoon),
    EVENING(R.string.user_profile_walk_evening),
    NIGHT(R.string.user_profile_walk_night),
    ;

    companion object {
        fun ofHour(hour: Int): WalkTime = when (hour) {
            in 5..9 -> MORNING
            in 10..13 -> DAY
            in 14..17 -> AFTERNOON
            in 18..20 -> EVENING
            else -> NIGHT
        }
    }
}

/** 산책을 시작한 시각들 중 가장 많은 때. 같으면 가장 최근 산책의 때. 산책이 없으면 null. */
fun usualWalkTime(startTimes: List<Long>, zone: TimeZone = TimeZone.getDefault()): WalkTime? {
    if (startTimes.isEmpty()) return null
    val calendar = Calendar.getInstance(zone)
    val times = startTimes.sortedDescending().map { millis ->
        calendar.timeInMillis = millis
        WalkTime.ofHour(calendar.get(Calendar.HOUR_OF_DAY))
    }
    val counts = times.groupingBy { it }.eachCount()
    val most = counts.values.max()
    return times.first { counts.getValue(it) == most }
}

/** 자주 걷는 길: 많이 걸은 동네 순으로 길 모양(GPS 구간 묶음) 몇 개와, 보여 주지 못한 나머지 로그 수. */
@Immutable
data class FrequentRoutes(val routes: List<List<List<GeoPoint>>>, val more: Int) {
    companion object {
        val Empty = FrequentRoutes(emptyList(), 0)
    }
}

/**
 * 많이 걸은 동네의 로그부터, 같은 동네 안에서는 최근 로그부터 길 모양 [limit]개를 고른다.
 * 동네가 비어 있는 로그는 한 번 걸은 동네로 센다. [FrequentRoutes.more]는 보여 주지 못한 나머지 로그 수다.
 */
fun frequentRoutes(logs: List<LogItem>, limit: Int = FREQUENT_ROUTE_LIMIT): FrequentRoutes {
    val drawable = logs.filter { log -> log.routeSegments.sumOf { it.size } >= 2 }
    val placeCounts = drawable.groupingBy { it.place.trim().ifEmpty { it.id } }.eachCount()
    val ordered = drawable.sortedWith(
        compareByDescending<LogItem> { placeCounts.getValue(it.place.trim().ifEmpty { it.id }) }.thenByDescending { it.startedAt },
    )
    return FrequentRoutes(ordered.take(limit).map { it.routeSegments }, (ordered.size - limit).coerceAtLeast(0))
}

/** 따라 걸은 사람. 따라 걷기 기록을 아직 저장하지 않아서 지금은 늘 비어 있다. */
@Immutable
data class Followers(val photoUrls: List<String?>, val count: Int) {
    companion object {
        val None = Followers(emptyList(), 0)
    }
}

/** 남의 프로필 로그 주머니 색. 머리 색마다 네 가지를 차례로 돌려 쓴다(피그마 733:4450 '주머니 4색 반복'). */
internal fun HeaderColor.pocketColors(colors: WalkLogColors): List<Color> = when (this) {
    HeaderColor.TOMATO -> listOf(colors.pocketApricot, colors.lemon, colors.pocketPink, colors.pocketMint)
    HeaderColor.COBALT -> listOf(colors.pocketSky, colors.pocketMint, colors.pocketLemon, colors.pocketPink)
    HeaderColor.LEMON -> listOf(colors.pocketApricot, colors.pocketLime, colors.pocketSky, colors.pocketPink)
    HeaderColor.MINT -> listOf(colors.pocketLime, colors.pocketWater, colors.pocketLemon, colors.pocketApricot)
    HeaderColor.INK -> listOf(colors.lemon, colors.mint, colors.pocketSky, colors.pocketPink)
}

private const val FREQUENT_ROUTE_LIMIT = 3
