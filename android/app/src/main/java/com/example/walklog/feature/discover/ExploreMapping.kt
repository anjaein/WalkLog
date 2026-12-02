package com.example.walklog.feature.discover

import com.example.walklog.data.NetworkException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import java.util.Locale

/** LogRepository.observeFeed 에 넘길 조건. */
data class ExploreQuery(val tag: String?, val sort: FeedSort)

/** 칩을 고르지 않았으면 전체 공개 로그를 최근 순으로. */
fun exploreQueryFor(chip: ExploreChip?): ExploreQuery =
    if (chip == null) ExploreQuery(tag = null, sort = FeedSort.RECENT) else ExploreQuery(chip.tag, chip.sort)

/** 칩은 하나만 고른다. 고른 칩을 다시 누르면 풀린다. */
fun nextChipSelection(current: ExploreChip?, tapped: ExploreChip): ExploreChip? =
    if (current == tapped) null else tapped

fun authorIdsOf(logs: List<WalkLog>): Set<String> = logs.mapTo(LinkedHashSet()) { it.authorId }

fun toExploreCards(logs: List<WalkLog>, authors: Map<String, User?>): List<ExploreCardUi> =
    logs.map { it.toExploreCard(authors[it.authorId]) }

fun WalkLog.toExploreCard(author: User?): ExploreCardUi = ExploreCardUi(
    logId = id,
    authorId = authorId,
    title = title,
    handle = formatHandle(author?.handle),
    photoUrl = photos.firstOrNull()?.url?.takeIf { it.isNotBlank() },
    minutes = minutes.coerceAtLeast(0),
    distanceText = formatDistanceKm(distanceKm),
    likeCount = likeCount.coerceAtLeast(0),
)

fun formatHandle(handle: String?): String? = handle?.takeIf { it.isNotBlank() }?.let { "@$it" }

// 기기 언어가 쉼표 소수점을 쓰더라도 카드에는 '2.4'처럼 점으로 보여 준다
fun formatDistanceKm(km: Double): String {
    val safe = if (km.isFinite()) km.coerceAtLeast(0.0) else 0.0
    return String.format(Locale.ROOT, "%.1f", safe)
}

fun exploreErrorFor(error: Throwable): ExploreError = when (error) {
    is NetworkException -> ExploreError.NETWORK
    is PermissionDeniedException -> ExploreError.PERMISSION
    is TooManyRequestsException -> ExploreError.TOO_MANY_REQUESTS
    else -> ExploreError.UNKNOWN
}
