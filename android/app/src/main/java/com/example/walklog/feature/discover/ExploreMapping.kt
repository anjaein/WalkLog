package com.example.walklog.feature.discover

import androidx.annotation.StringRes
import com.example.walklog.R
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.toGeoPoint
import com.example.walklog.feature.discover.detail.isMyLog
import com.example.walklog.ui.components.formatDistanceKm
import com.example.walklog.ui.components.formatHandle

/** LogRepository.observeFeed 에 넘길 조건. */
data class ExploreQuery(val tag: String?, val sort: FeedSort)

/** 칩을 고르지 않았으면 전체 공개 로그를 최근 순으로. */
fun exploreQueryFor(chip: ExploreChip?): ExploreQuery =
    if (chip == null) ExploreQuery(tag = null, sort = FeedSort.RECENT) else ExploreQuery(chip.tag, chip.sort)

/** 칩은 하나만 고른다. 고른 칩을 다시 누르면 풀린다. */
fun nextChipSelection(current: ExploreChip?, tapped: ExploreChip): ExploreChip? =
    if (current == tapped) null else tapped

@StringRes
fun exploreEmptyMessageFor(chip: ExploreChip?): Int = when {
    chip == ExploreChip.POPULAR -> R.string.explore_empty_popular
    chip?.tag != null -> R.string.explore_empty_topic
    else -> R.string.explore_empty_all
}

/** 최근 순 피드를 한 번에 더 불러오는 개수. */
const val FEED_PAGE_SIZE = 20L

/** 마지막 카드에서 이만큼 앞의 카드가 보이면 다음 쪽을 미리 불러온다. */
const val LOAD_MORE_THRESHOLD = 4

/** '이번 주 인기'가 보는 기간. 달력의 주가 아니라 지금부터 7일 전까지다. */
const val POPULAR_WINDOW_MS = 7 * 24 * 60 * 60 * 1000L

// 기간 안 로그를 최근 순으로 이만큼만 받아 좋아요 순으로 다시 정렬한다. 한 주에 이보다 많이 올라오면 오래된 쪽은 순위에서 빠진다
const val POPULAR_FETCH_LIMIT = 200L

fun popularSince(nowMillis: Long): Long = nowMillis - POPULAR_WINDOW_MS

/** 기간 안(since 이후) 로그만 남겨 좋아요 많은 순으로. 좋아요가 같으면 최근 것이 앞이다. */
fun popularThisWeek(logs: List<WalkLog>, since: Long): List<WalkLog> =
    logs.filter { it.createdAt >= since }
        .sortedWith(compareByDescending<WalkLog> { it.likeCount }.thenByDescending { it.createdAt })

/** 요청한 만큼 꽉 차게 왔으면 뒤에 더 있을 수 있다. */
fun feedHasMore(returnedCount: Int, requestedLimit: Long): Boolean = returnedCount >= requestedLimit

fun nextFeedLimit(currentLimit: Long): Long = currentLimit + FEED_PAGE_SIZE

/** lastVisibleIndex 는 화면에 보이는 마지막 항목의 위치, 보이는 항목이 없으면 -1. */
fun shouldLoadMore(lastVisibleIndex: Int, totalCount: Int, threshold: Int = LOAD_MORE_THRESHOLD): Boolean =
    totalCount > 0 && lastVisibleIndex >= 0 && lastVisibleIndex >= totalCount - 1 - threshold

fun authorIdsOf(logs: List<WalkLog>): Set<String> = logs.mapTo(LinkedHashSet()) { it.authorId }

fun toExploreCards(logs: List<WalkLog>, authors: Map<String, User?>, currentUid: String?): List<ExploreCardUi> =
    logs.map { it.toExploreCard(authors[it.authorId], currentUid) }

fun WalkLog.toExploreCard(author: User?, currentUid: String?): ExploreCardUi = ExploreCardUi(
    logId = id,
    authorId = authorId,
    title = title,
    handle = formatHandle(author?.handle),
    photoUrl = photos.firstOrNull()?.url?.takeIf { it.isNotBlank() },
    minutes = minutes.coerceAtLeast(0),
    distanceText = formatDistanceKm(distanceKm),
    likeCount = likeCount.coerceAtLeast(0),
    route = route.mapNotNull(RoutePoint::toGeoPoint),
    isMine = isMyLog(authorId, currentUid),
)

fun exploreErrorFor(error: Throwable): ExploreError = when (error) {
    is NetworkException -> ExploreError.NETWORK
    is PermissionDeniedException, is NotFoundException -> ExploreError.NOT_FOUND
    is TooManyRequestsException -> ExploreError.TOO_MANY_REQUESTS
    else -> ExploreError.UNKNOWN
}
