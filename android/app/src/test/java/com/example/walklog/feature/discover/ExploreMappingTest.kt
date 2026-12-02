package com.example.walklog.feature.discover

import com.example.walklog.data.InvalidHandleException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.UnknownDataException
import com.example.walklog.data.log.normalizeTag
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExploreMappingTest {

    private fun log(
        id: String = "log1",
        authorId: String = "author1",
        photos: List<LogPhoto> = emptyList(),
        distanceKm: Double = 2.44,
        minutes: Int = 42,
        likeCount: Int = 3,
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
    fun toExploreCard_usesFirstPhotoAndAuthorHandle() {
        val card = log(photos = listOf(LogPhoto(url = "https://a/1.jpg"), LogPhoto(url = "https://a/2.jpg"))).toExploreCard(user())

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
            ),
            card,
        )
    }

    @Test
    fun toExploreCard_noPhotoOrBlankUrl_hasNullPhoto() {
        assertNull(log().toExploreCard(user()).photoUrl)
        assertNull(log(photos = listOf(LogPhoto(url = " "))).toExploreCard(user()).photoUrl)
    }

    @Test
    fun toExploreCard_unknownAuthor_hasNullHandle() {
        assertNull(log().toExploreCard(null).handle)
        assertNull(log().toExploreCard(user(handle = "")).handle)
    }

    @Test
    fun toExploreCard_negativeCounts_areClampedToZero() {
        val card = log(minutes = -1, likeCount = -5).toExploreCard(null)
        assertEquals(0, card.minutes)
        assertEquals(0, card.likeCount)
    }

    @Test
    fun toExploreCards_matchesAuthorsById() {
        val logs = listOf(log(id = "a", authorId = "u1"), log(id = "b", authorId = "u2"), log(id = "c", authorId = "u3"))
        val authors = mapOf("u1" to user("u1", "one"), "u2" to null)

        val handles = toExploreCards(logs, authors).map { it.handle }

        assertEquals(listOf("@one", null, null), handles)
    }

    @Test
    fun authorIdsOf_isDistinct() {
        val logs = listOf(log(id = "a", authorId = "u1"), log(id = "b", authorId = "u2"), log(id = "c", authorId = "u1"))
        assertEquals(setOf("u1", "u2"), authorIdsOf(logs))
    }

    @Test
    fun formatDistanceKm_roundsToOneDecimalWithDot() {
        assertEquals("2.0", formatDistanceKm(2.0))
        assertEquals("2.5", formatDistanceKm(2.46))
        assertEquals("0.0", formatDistanceKm(-1.0))
        assertEquals("0.0", formatDistanceKm(Double.NaN))
    }

    @Test
    fun exploreErrorFor_mapsDataExceptionKinds() {
        assertEquals(ExploreError.NETWORK, exploreErrorFor(NetworkException(null)))
        assertEquals(ExploreError.PERMISSION, exploreErrorFor(PermissionDeniedException()))
        assertEquals(ExploreError.TOO_MANY_REQUESTS, exploreErrorFor(TooManyRequestsException()))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(NotFoundException()))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(InvalidHandleException("x")))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(UnknownDataException(IllegalStateException())))
        assertEquals(ExploreError.UNKNOWN, exploreErrorFor(IllegalStateException()))
    }
}
