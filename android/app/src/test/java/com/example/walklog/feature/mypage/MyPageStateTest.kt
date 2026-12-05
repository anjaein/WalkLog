package com.example.walklog.feature.mypage

import com.example.walklog.R
import com.example.walklog.data.HandleTakenException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.domain.GeoPoint
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyPageStateTest {
    private val user = User(uid = "u1", name = "석두", handle = "seokdu.walks")

    @Test
    fun untouchedFormCannotBeSaved() {
        val form = ProfileForm(user)

        assertFalse(form.isDirty)
        assertFalse(form.canSave)
    }

    @Test
    fun onlyAddedSpacesAroundTheNameIsNotAChange() {
        assertFalse(ProfileForm(user, name = "  석두 ").isDirty)
    }

    @Test
    fun changedColorCanBeSaved() {
        val form = ProfileForm(user, headerColor = HeaderColor.MINT)

        assertTrue(form.isDirty)
        assertTrue(form.canSave)
    }

    @Test
    fun blankNameOrHandleCannotBeSaved() {
        assertFalse(ProfileForm(user, name = "   ").canSave)
        assertFalse(ProfileForm(user, handle = "").canSave)
    }

    @Test
    fun previewShowsTheCurrentPhotoUntilANewOneIsPicked() {
        assertEquals("https://example.com/me.jpg", ProfileForm(user.copy(photoUrl = "https://example.com/me.jpg")).previewPhoto)
        assertNull(ProfileForm(user).previewPhoto)
    }

    @Test
    fun logItemTakesTheFirstPhotoAsCoverAndSkipsBrokenPoints() {
        val log = WalkLog(
            id = "seed-l-1118",
            authorId = "u1",
            title = "망원 한강공원",
            startedAt = 1L,
            endedAt = 2L,
            minutes = 47,
            distanceKm = 2.44,
            place = "망원",
            visibility = Visibility.PRIVATE,
            likeCount = 5,
            route = listOf(RoutePoint(37.55, 126.90, 1L), RoutePoint(999.0, 126.90, 2L), RoutePoint(37.56, 126.91, 3L)),
            photos = listOf(LogPhoto("https://example.com/a.jpg"), LogPhoto("https://example.com/b.jpg")),
        )

        val item = log.toLogItem(currentUid = "u1")

        assertEquals("https://example.com/a.jpg", item.coverUrl)
        assertEquals(listOf(2), item.routeSegments.map { it.size })
        assertTrue(item.isPrivate)
        assertEquals("2.4", item.distanceText)
        assertEquals(5, item.likeCount)
        assertTrue(item.isMine)
    }

    @Test
    fun logItemSplitsRouteWhereGpsWasLost() {
        val log = WalkLog(
            id = "seed-l-1118",
            authorId = "u1",
            title = "망원 한강공원",
            startedAt = 1L,
            endedAt = 2L,
            minutes = 47,
            distanceKm = 2.44,
            place = "망원",
            visibility = Visibility.PUBLIC,
            route = listOf(
                RoutePoint(37.55, 126.90, 1L),
                RoutePoint(37.551, 126.90, 2L),
                RoutePoint(37.56, 126.91, 60_000L, segment = 1),
            ),
        )

        val segments = log.toLogItem(currentUid = "u1").routeSegments

        assertEquals(listOf(listOf(GeoPoint(37.55, 126.90), GeoPoint(37.551, 126.90)), listOf(GeoPoint(37.56, 126.91))), segments)
    }

    @Test
    fun logItemIsMineOnlyForTheSignedInAuthor() {
        val log = WalkLog(
            authorId = "u1",
            title = "망원",
            startedAt = 1L,
            endedAt = 2L,
            minutes = 10,
            distanceKm = 1.0,
            place = "망원",
            visibility = Visibility.PUBLIC,
            likeCount = -3,
        )

        assertFalse(log.toLogItem(currentUid = "u2").isMine)
        assertFalse(log.toLogItem(currentUid = null).isMine)
        assertEquals(0, log.toLogItem(currentUid = "u1").likeCount)
    }

    @Test
    fun errorsBecomeScreenMessages() {
        assertEquals(R.string.error_network, NetworkException(null).toMessageRes())
        assertEquals(R.string.error_handle_taken, HandleTakenException("a").toMessageRes())
        assertEquals(R.string.error_unknown, IllegalStateException().toMessageRes())
    }

    @Test
    fun missingOrForbiddenProfileShowsNotFound() {
        assertEquals(UserProfileUiState.NotFound, userProfileFailureState(NotFoundException()))
        assertEquals(UserProfileUiState.NotFound, userProfileFailureState(PermissionDeniedException()))
        assertEquals(UserProfileUiState.Error(R.string.error_network), userProfileFailureState(NetworkException(null)))
    }

    @Test
    fun failedLogListBecomesNullInsteadOfFailingProfile() = runBlocking {
        val failing = flow<List<WalkLog>> { throw PermissionDeniedException() }
        assertEquals(listOf<List<WalkLog>?>(null), failing.nullOnFailure().toList())
        assertEquals(listOf<List<WalkLog>?>(emptyList()), flowOf(emptyList<WalkLog>()).nullOnFailure().toList())
    }
}
