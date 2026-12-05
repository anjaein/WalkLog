package com.example.walklog.feature.discover

import com.example.walklog.R
import com.example.walklog.data.InvalidHandleException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.UnknownDataException
import com.example.walklog.data.log.normalizeTag
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.domain.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreMappingTest {

    private fun log(
        id: String = "log1",
        authorId: String = "author1",
        photos: List<LogPhoto> = emptyList(),
        route: List<RoutePoint> = emptyList(),
        distanceKm: Double = 2.44,
        minutes: Int = 42,
        likeCount: Int = 3,
        createdAt: Long = 0L,
    ) = WalkLog(
        id = id,
        authorId = authorId,
        title = "망원 골목",
        startedAt = 0L,
        endedAt = 0L,
        minutes = minutes,
        distanceKm = distanceKm,
        place = "망원동",
        visibility = Visibility.PUBLIC,
        likeCount = likeCount,
        photos = photos,
        route = route,
        createdAt = createdAt,
    )

    private fun user(uid: String = "author1", handle: String = "mangwon_cat") = User(uid = uid, name = "망원", handle = handle)

    @Test
    fun exploreQueryFor_noChip_isAllRecent() {
        assertEquals(ExploreQuery(tag = null, sort = FeedSort.RECENT), exploreQueryFor(null))
    }

    @Test
    fun exploreQueryFor_popular_isAllByLikes() {
        assertEquals(ExploreQuery(tag = null, sort = FeedSort.POPULAR), exploreQueryFor(ExploreChip.POPULAR))
    }

    @Test
    fun exploreQueryFor_topic_filtersTagByRecent() {
        assertEquals(ExploreQuery(tag = "단풍", sort = FeedSort.RECENT), exploreQueryFor(ExploreChip.AUTUMN))
    }

    @Test
    fun topicChipTags_areAlreadyNormalized() {
        ExploreChip.entries.mapNotNull { it.tag }.forEach { tag -> assertEquals(tag, normalizeTag(tag)) }
    }

    @Test
    fun nextChipSelection_tapOther_selectsIt() {
        assertEquals(ExploreChip.CAFE, nextChipSelection(null, ExploreChip.CAFE))
        assertEquals(ExploreChip.CAFE, nextChipSelection(ExploreChip.AUTUMN, ExploreChip.CAFE))
    }

    @Test
    fun nextChipSelection_tapSelected_clears() {
        assertNull(nextChipSelection(ExploreChip.CAFE, ExploreChip.CAFE))
    }

    @Test
    fun exploreEmptyMessageFor_popularTopicAndAll() {
        assertEquals(R.string.explore_empty_popular, exploreEmptyMessageFor(ExploreChip.POPULAR))
        assertEquals(R.string.explore_empty_topic, exploreEmptyMessageFor(ExploreChip.AUTUMN))
        assertEquals(R.string.explore_empty_all, exploreEmptyMessageFor(null))
    }

    @Test
    fun popularSince_isSevenDaysBeforeNow() {
        val now = 1_800_000_000_000L
        assertEquals(now - 7 * 24 * 60 * 60 * 1000L, popularSince(now))
    }

    @Test
    fun popularThisWeek_sortsByLikesThenNewest() {
        val logs = listOf(
            log(id = "old", likeCount = 5, createdAt = 100),
            log(id = "top", likeCount = 9, createdAt = 50),
            log(id = "new", likeCount = 5, createdAt = 200),
            log(id = "none", likeCount = 0, createdAt = 300),
        )

        assertEquals(listOf("top", "new", "old", "none"), popularThisWeek(logs, since = 0L).map { it.id })
    }

    @Test
    fun popularThisWeek_dropsLogsBeforeSince_keepsBoundary() {
        val since = 1_000L
        val logs = listOf(
            log(id = "before", likeCount = 99, createdAt = since - 1),
            log(id = "boundary", likeCount = 1, createdAt = since),
            log(id = "after", likeCount = 2, createdAt = since + 1),
        )

        assertEquals(listOf("after", "boundary"), popularThisWeek(logs, since).map { it.id })
    }

    @Test
    fun popularThisWeek_nothingInWindow_isEmpty() {
        assertTrue(popularThisWeek(listOf(log(createdAt = 10)), since = 11).isEmpty())
    }

    @Test
    fun feedHasMore_onlyWhenPageIsFull() {
        assertTrue(feedHasMore(returnedCount = 20, requestedLimit = 20))
        assertFalse(feedHasMore(returnedCount = 19, requestedLimit = 20))
        assertFalse(feedHasMore(returnedCount = 0, requestedLimit = 20))
    }

    @Test
    fun nextFeedLimit_growsByPageSize() {
        assertEquals(FEED_PAGE_SIZE * 2, nextFeedLimit(FEED_PAGE_SIZE))
    }

    @Test
    fun shouldLoadMore_withinThresholdOfEnd() {
        assertFalse(shouldLoadMore(lastVisibleIndex = 14, totalCount = 20, threshold = 4))
        assertTrue(shouldLoadMore(lastVisibleIndex = 15, totalCount = 20, threshold = 4))
        assertTrue(shouldLoadMore(lastVisibleIndex = 19, totalCount = 20, threshold = 4))
    }

    @Test
    fun shouldLoadMore_shortListFullyVisible_isTrue() {
        assertTrue(shouldLoadMore(lastVisibleIndex = 2, totalCount = 3, threshold = 4))
    }

    @Test
    fun shouldLoadMore_emptyOrNothingVisible_isFalse() {
        assertFalse(shouldLoadMore(lastVisibleIndex = -1, totalCount = 0))
        assertFalse(shouldLoadMore(lastVisibleIndex = -1, totalCount = 20))
    }

    @Test
    fun toExploreCard_usesFirstPhotoAndAuthorHandle() {
        val card = log(photos = listOf(LogPhoto(url = "https://a/1.jpg"), LogPhoto(url = "https://a/2.jpg"))).toExploreCard(user(), currentUid = "me")

        assertEquals(
            ExploreCardUi(
                logId = "log1",
                authorId = "author1",
                title = "망원 골목",
                handle = "@mangwon_cat",
                photoUrl = "https://a/1.jpg",
                minutes = 42,
                distanceText = "2.4",
                likeCount = 3,
                routeSegments = emptyList(),
                isMine = false,
            ),
            card,
        )
    }

    @Test
    fun toExploreCard_noPhotoOrBlankUrl_hasNullPhoto() {
        assertNull(log().toExploreCard(user(), null).photoUrl)
        assertNull(log(photos = listOf(LogPhoto(url = " "))).toExploreCard(user(), null).photoUrl)
    }

    @Test
    fun toExploreCard_unknownAuthor_hasNullHandle() {
        assertNull(log().toExploreCard(null, null).handle)
        assertNull(log().toExploreCard(user(handle = ""), null).handle)
    }

    @Test
    fun toExploreCard_negativeCounts_areClampedToZero() {
        val card = log(minutes = -1, likeCount = -5).toExploreCard(null, null)
        assertEquals(0, card.minutes)
        assertEquals(0, card.likeCount)
    }

    @Test
    fun toExploreCards_matchesAuthorsById() {
        val logs = listOf(log(id = "a", authorId = "u1"), log(id = "b", authorId = "u2"), log(id = "c", authorId = "u3"))
        val authors = mapOf("u1" to user("u1", "one"), "u2" to null)

        val handles = toExploreCards(logs, authors, currentUid = null).map { it.handle }

        assertEquals(listOf("@one", null, null), handles)
    }

    @Test
    fun toExploreCard_isMineOnlyWhenAuthorIsCurrentUser() {
        assertTrue(log(authorId = "me").toExploreCard(null, currentUid = "me").isMine)
        assertFalse(log(authorId = "other").toExploreCard(null, currentUid = "me").isMine)
        assertFalse(log(authorId = "me").toExploreCard(null, currentUid = null).isMine)
    }

    @Test
    fun toExploreCard_keepsRouteAndSkipsOutOfRangePoints() {
        val route = listOf(RoutePoint(37.55, 126.90, 1L), RoutePoint(999.0, 126.90, 2L), RoutePoint(37.56, 126.91, 3L))

        val card = log(route = route).toExploreCard(null, null)

        assertEquals(listOf(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.56, 126.91))), card.routeSegments)
    }

    @Test
    fun toExploreCard_splitsRouteWhereGpsWasLost() {
        val route = listOf(
            RoutePoint(37.55, 126.90, 1L), RoutePoint(37.551, 126.90, 2L),
            RoutePoint(37.56, 126.91, 60_000L, segment = 1), RoutePoint(37.561, 126.91, 61_000L, segment = 1),
        )

        val card = log(route = route).toExploreCard(null, null)

        assertEquals(
            listOf(
                listOf(GeoPoint(37.55, 126.90), GeoPoint(37.551, 126.90)),
                listOf(GeoPoint(37.56, 126.91), GeoPoint(37.561, 126.91)),
            ),
            card.routeSegments,
        )
    }

    @Test
    fun authorIdsOf_isDistinct() {
        val logs = listOf(log(id = "a", authorId = "u1"), log(id = "b", authorId = "u2"), log(id = "c", authorId = "u1"))
        assertEquals(setOf("u1", "u2"), authorIdsOf(logs))
    }

    @Test
    fun exploreErrorFor_mapsDataExceptionKinds() {
        assertEquals(ExploreError.NETWORK, exploreErrorFor(NetworkException(null)))
        assertEquals(ExploreError.NOT_FOUND, exploreErrorFor(PermissionDeniedException()))
        assertEquals(ExploreError.TOO_MANY_REQUESTS, exploreErrorFor(TooManyRequestsException()))
        assertEquals(ExploreError.NOT_FOUND, exploreErrorFor(NotFoundException()))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(InvalidHandleException("x")))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(UnknownDataException(IllegalStateException())))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(IllegalStateException()))
    }

    @Test
    fun exploreError_notFound_showsTitleAndBodyWithoutRetry() {
        val error = exploreErrorFor(PermissionDeniedException())
        assertEquals(R.string.explore_not_found_title, error.messageRes)
        assertEquals(R.string.explore_not_found_body, error.detailRes)
        assertFalse(error.canRetry)
    }

    @Test
    fun exploreError_onlyNotFound_hasDetailWithoutRetry() {
        assertEquals(listOf(ExploreError.NOT_FOUND), ExploreError.entries.filter { !it.canRetry })
        assertEquals(listOf(ExploreError.NOT_FOUND), ExploreError.entries.filter { it.detailRes != null })
    }
}
