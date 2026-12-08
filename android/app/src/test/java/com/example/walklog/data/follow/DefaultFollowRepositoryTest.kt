package com.example.walklog.data.follow

import com.example.walklog.data.location.LocationRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.feature.auth.login.FakeAuthRepository
import com.example.walklog.feature.auth.login.FakeUserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultFollowRepositoryTest {
    // Unconfined 라 불러오기 · 위치 받기가 부르는 자리에서 바로 돈다
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val logs = FakeLogRepository()
    private val users = FakeUserRepository().apply { user = User(uid = AUTHOR, name = "고양이", handle = "mangwon_cat") }
    private val location = FakeLocationRepository()
    private val follow = DefaultFollowRepository(logs, users, FakeAuthRepository(), location, scope)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun openingLoadsTheCourseAndItsAuthorHandle() {
        follow.open(COURSE)

        val session = follow.session.value!!
        assertEquals(FollowStatus.READY, session.status)
        assertEquals("강까지", session.course?.title)
        assertEquals("mangwon_cat", session.authorHandle)
        assertFalse(session.mine)
        assertTrue(session.walking)
        assertEquals(40, session.remainingMinutes)
    }

    @Test
    fun aMissingCourseIsNotWalking() {
        follow.open("none")

        assertEquals(FollowStatus.MISSING, follow.session.value?.status)
        assertFalse(follow.session.value!!.walking)
    }

    @Test
    fun locationIsReceivedOnlyAfterPermissionWhileTheAppIsInFront() {
        follow.open(COURSE)
        follow.setForeground(true)
        assertEquals(0, location.subscribers)

        follow.allowLocation()
        assertEquals(1, location.subscribers)
        location.send(atMeters(0.0))
        location.send(atMeters(50.0))
        assertEquals(50.0, follow.session.value!!.coveredMeters, 1.0)

        follow.setForeground(false)
        assertEquals(0, location.subscribers)
        assertEquals(50.0, follow.session.value!!.coveredMeters, 1.0)

        follow.setForeground(true)
        assertEquals(1, location.subscribers)
    }

    @Test
    fun inaccurateFixesDoNotMoveTheProgress() {
        startWalking()

        location.send(atMeters(0.0))
        location.send(atMeters(60.0, accuracyMeters = 80.0))

        assertEquals(0.0, follow.session.value!!.coveredMeters, 1.0)
    }

    @Test
    fun arrivingStopsLocationButKeepsTheSessionUntilItEnds() {
        startWalking()

        listOf(0.0, 40.0, 80.0, 100.0).forEach { location.send(atMeters(it)) }

        val session = follow.session.value!!
        assertTrue(session.arrived)
        assertFalse(session.walking)
        assertEquals(0, location.subscribers)
        follow.end(COURSE)
        assertNull(follow.session.value)
    }

    @Test
    fun reopeningTheSameCourseKeepsWalking() {
        startWalking()
        location.send(atMeters(0.0))
        location.send(atMeters(50.0))

        follow.open(COURSE)

        assertEquals(50.0, follow.session.value!!.coveredMeters, 1.0)
        assertEquals(1, location.subscribers)
    }

    @Test
    fun openingAnotherCourseReplacesTheWalkAndOldScreensCannotEndIt() {
        logs.logs[OTHER] = courseLog(OTHER)
        startWalking()

        follow.open(OTHER)
        assertEquals(OTHER, follow.session.value?.courseId)
        assertEquals(0, location.subscribers)

        follow.end(COURSE)
        assertEquals(OTHER, follow.session.value?.courseId)
        follow.end(OTHER)
        assertNull(follow.session.value)
    }

    private fun startWalking() {
        follow.open(COURSE)
        follow.setForeground(true)
        follow.allowLocation()
    }

    private class FakeLocationRepository : LocationRepository {
        private val fixes = MutableSharedFlow<RoutePoint>()
        val subscribers: Int get() = fixes.subscriptionCount.value

        fun send(point: RoutePoint) = runBlocking { fixes.emit(point) }

        override fun locationUpdates(intervalMs: Long): Flow<RoutePoint> = fixes

        override suspend fun currentLocation(): Result<RoutePoint?> = Result.success(null)
    }

    private class FakeLogRepository : LogRepository {
        val logs = mutableMapOf(COURSE to courseLog(COURSE))

        override fun observeLog(logId: String): Flow<WalkLog?> = flowOf(logs[logId])
        override fun observeLogsByUser(uid: String, includePrivate: Boolean): Flow<List<WalkLog>> = error("unused")
        override fun observeFeed(tag: String?, sort: FeedSort, limit: Long): Flow<List<WalkLog>> = error("unused")
        override fun observeFeedSince(sinceMillis: Long, limit: Long): Flow<List<WalkLog>> = error("unused")
        override suspend fun createLog(log: WalkLog): Result<String> = error("unused")
        override suspend fun updateLog(log: WalkLog): Result<Unit> = error("unused")
        override suspend fun updateVisibility(logId: String, visibility: Visibility): Result<Unit> = error("unused")
        override suspend fun deleteLog(logId: String): Result<Unit> = error("unused")
    }

    private companion object {
        const val COURSE = "log1"
        const val OTHER = "log2"
        const val AUTHOR = "author"
        const val METERS_PER_DEGREE = 111_195.08

        // 동쪽으로 100 m 곧은 길. 10 m 마다 2초 간격으로 찍었다
        fun courseLog(id: String) = WalkLog(
            id = id, authorId = AUTHOR, title = "강까지", startedAt = 0L, endedAt = 20_000L, minutes = 40,
            distanceKm = 0.1, place = "", visibility = Visibility.PUBLIC,
            route = (0..10).map { RoutePoint(lat = 0.0, lng = it * 10.0 / METERS_PER_DEGREE, recordedAt = it * 2_000L) },
        )

        fun atMeters(east: Double, accuracyMeters: Double? = null) =
            RoutePoint(lat = 0.0, lng = east / METERS_PER_DEGREE, recordedAt = 0L, accuracyMeters = accuracyMeters)
    }
}
