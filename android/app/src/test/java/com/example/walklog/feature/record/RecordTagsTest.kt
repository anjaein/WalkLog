package com.example.walklog.feature.record

import com.example.walklog.data.model.LogTag
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.feature.discover.ExploreChip
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordTagsTest {
    private val route = WalkRoute(listOf(listOf(
        RoutePoint(GeoPoint(37.0, 127.0), 1_000),
        RoutePoint(GeoPoint(37.0, 127.001), 61_000),
    )))

    private val original = WalkLog(
        id = "log1", authorId = "me", title = "망원 골목", startedAt = 1_000, endedAt = 61_000,
        minutes = 1, distanceKm = 0.09, place = "", visibility = Visibility.PUBLIC, tags = listOf("한강", "야경"),
    )

    @Test
    fun togglingAddsThenRemovesATag() {
        val added = toggledTags(emptyList(), "단풍")
        assertEquals(listOf("단풍"), added)
        assertEquals(listOf("단풍", "카페"), toggledTags(added, "카페"))
        assertEquals(emptyList<String>(), toggledTags(added, "단풍"))
    }

    @Test
    fun togglingKeepsTagsThatAreNotChips() {
        assertEquals(listOf("옛 태그", "골목"), toggledTags(listOf("옛 태그"), "골목"))
    }

    @Test
    fun newLogSavesSelectedTags() {
        val log = buildRecordLog("new", RecordUiState(route = route, title = "제목", tags = listOf("야경", "카페")), route, "me", null)
        assertEquals(listOf("야경", "카페"), log.tags)
    }

    @Test
    fun newLogWithoutTagsSavesNone() {
        val log = buildRecordLog("new", RecordUiState(route = route, title = "제목"), route, "me", null)
        assertEquals(emptyList<String>(), log.tags)
    }

    @Test
    fun editingKeepsExistingTagsWhenUntouched() {
        val draft = RecordUiState(route = route, title = original.title, visibility = original.visibility, tags = original.tags)
        assertEquals(listOf("한강", "야경"), buildRecordLog(original.id, draft, route, "me", original).tags)
    }

    @Test
    fun editingReplacesTagsWithTheDraft() {
        val draft = RecordUiState(route = route, title = original.title, visibility = original.visibility,
            tags = toggledTags(original.tags, "한강"))
        assertEquals(listOf("야경"), buildRecordLog(original.id, draft, route, "me", original).tags)
    }

    @Test
    fun togglingRemovesEveryDuplicateOfATag() {
        assertEquals(emptyList<String>(), toggledTags(listOf("한강", "한강"), "한강"))
        assertEquals(listOf("야경"), toggledTags(listOf("한강", "야경", "한강"), "한강"))
    }

    @Test
    fun logTagValuesMatchStoredFirestoreValues() {
        assertEquals(listOf("단풍", "야경", "한강", "골목", "카페"), LogTag.entries.map { it.value })
    }

    @Test
    fun exploreChipsCoverEveryLogTag() {
        assertEquals(LogTag.entries.map { it.value }, ExploreChip.entries.mapNotNull { it.tag })
    }
}
