package com.example.walklog.recording

import androidx.core.net.toUri
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walklog.BuildConfig
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.AppContainer
import com.example.walklog.data.location.LocationRepository
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.recording.ForegroundRecordingRepository
import com.example.walklog.data.recording.ForegroundCourseFollowRepository
import com.example.walklog.domain.GeoPoint
import com.example.walklog.feature.photomap.FollowViewModel
import com.example.walklog.feature.record.RecordViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import com.example.walklog.domain.RoutePoint as GpsPoint

@RunWith(AndroidJUnit4::class)
class RecordingFlowTest {
    @Test
    fun selectedRoutePhotoLabelsEditingAndFollowRoundTrip() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("recordingFlow") == "true")
        check(BuildConfig.USE_EMULATOR) { "This test must only write to the local emulator" }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.ACCESS_FINE_LOCATION)
        if (android.os.Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        context.startActivity(android.content.Intent(context, com.example.walklog.MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        instrumentation.waitForIdleSync()
        val container = (context.applicationContext as WalkLogApplication).container
        val recorder = container.recordingRepository as ForegroundRecordingRepository
        val models = ViewModelStore()
        val signedInByTest = container.authRepository.currentUserIdNow() == null
        if (signedInByTest) container.authRepository.signInWithEmail("seokdu@walklog.test", "walklog-seed-1234").getOrThrow()
        var createdId: String? = null
        try {
            var began = 0L
            instrumentation.runOnMainSync {
                recorder.pause()
                recorder.state.value.sessionId?.let(recorder::clear)
                recorder.session.start()
                began = checkNotNull(recorder.state.value.startedAtMillis)
                recorder.session.append(GpsPoint(GeoPoint(37.55, 126.90), began))
                recorder.session.append(GpsPoint(GeoPoint(37.55, 126.9002), began + 10_000))
                recorder.session.append(GpsPoint(GeoPoint(37.55, 126.9004), began + 20_000))
                recorder.session.pause()
            }
            lateinit var draft: RecordViewModel
            instrumentation.runOnMainSync { draft = RecordViewModel(container); models.put("draft", draft) }
            await { draft.state.value.recordingSessionId != null && draft.state.value.signedIn }
            val photo = File(context.cacheDir, "recording-flow.jpg")
            instrumentation.context.assets.open("seed-photos/park-path.jpg").use { input -> photo.outputStream().use(input::copyTo) }
            instrumentation.runOnMainSync {
                draft.selectHours(com.example.walklog.feature.record.hourFloor(began), com.example.walklog.feature.record.hourCeiling(began + 20_000))
                draft.setRange(.25f.. .75f)
                val selectedWindow = draft.state.value
                draft.selectHours(checkNotNull(selectedWindow.selectedStartedAt), checkNotNull(selectedWindow.selectedEndedAt))
                assertEquals("Returning through the hour picker must retain the precise trim", .25f.. .75f, draft.state.value.range)
                draft.setTitle("기록 통합 검증")
                draft.addPhotos(listOf(photo.toUri()), GpsPoint(GeoPoint(37.55, 126.9002), began + 10_000))
            }
            await { !draft.state.value.importingPhotos && draft.state.value.photos.size == 1 }
            val photoId = draft.state.value.photos.single().id
            instrumentation.runOnMainSync {
                draft.renamePhoto(photoId, "사진 제목")
                draft.changePhotoNote(photoId, "사진 설명")
                draft.save()
            }
            await { draft.state.value.savedId != null || (!draft.state.value.saving && draft.state.value.message != null) }
            createdId = checkNotNull(draft.state.value.savedId) { "Save failed: ${draft.state.value.message}" }
            val log = withTimeout(10_000) { container.logRepository.observeLog(createdId).first { it != null } }!!
            assertEquals(began + 5_000, log.startedAt)
            assertEquals(began + 15_000, log.endedAt)
            assertEquals("사진 제목", log.photos.single().title)
            assertEquals("사진 설명", log.photos.single().note)
            assertEquals(began + 10_000, log.photos.single().placedAt)
            assertEquals(37.55, checkNotNull(log.photos.single().placedLat), .000001)
            assertNotNull(log.selectedStartedAt)
            assertNotNull(log.selectedEndedAt)
            assertNull(recorder.state.value.sessionId)

            lateinit var edit: RecordViewModel
            instrumentation.runOnMainSync { edit = RecordViewModel(container, createdId); models.put("edit", edit) }
            await { !edit.state.value.loading }
            assertTrue(edit.state.value.canEditLog)
            assertEquals("사진 제목", edit.state.value.photos.single().title)
            instrumentation.runOnMainSync {
                edit.setTitle("수정한 기록")
                edit.changePhotoNote(edit.state.value.photos.single().id, "수정한 사진 설명")
                edit.save()
            }
            await { edit.state.value.savedId != null || (!edit.state.value.saving && edit.state.value.message != null) }
            assertEquals(createdId, edit.state.value.savedId)
            val updated = withTimeout(10_000) { container.logRepository.observeLog(createdId).first { it?.title == "수정한 기록" } }!!
            assertEquals("수정한 사진 설명", updated.photos.single().note)
            assertEquals(log.photos.single().url, updated.photos.single().url)
            assertEquals(log.route, updated.route)

            val tracker = container.courseFollowRepository as ForegroundCourseFollowRepository
            lateinit var follow: FollowViewModel
            instrumentation.runOnMainSync { follow = FollowViewModel(container, createdId); models.put("follow", follow) }
            await { !follow.state.value.loading }
            assertNotNull(follow.state.value.course)
            instrumentation.runOnMainSync { follow.start() }
            instrumentation.runOnMainSync { tracker.accept(GeoPoint(37.55, 126.90015)) }
            await { follow.state.value.progress != null }
            val progress = follow.state.value.progress!!
            assertFalse(progress.isOffCourse)
            assertEquals(.25, progress.fraction, .01)
            instrumentation.runOnMainSync { tracker.accept(GeoPoint(37.551, 126.9002)) }
            await { follow.state.value.progress?.isOffCourse == true }
            assertEquals(progress.coveredDistanceMeters, follow.state.value.progress!!.coveredDistanceMeters, .01)
            instrumentation.runOnMainSync { tracker.accept(GeoPoint(37.55, 126.9002)) }
            await { follow.state.value.rejoined }
            assertFalse(follow.state.value.progress!!.isOffCourse)
            assertEquals(.5, follow.state.value.progress!!.fraction, .01)
            assertTrue(follow.state.value.progress!!.remainingDistanceMeters > 0)
            instrumentation.runOnMainSync { follow.pause() }
            assertFalse(follow.state.value.tracking)
        } finally {
            instrumentation.runOnMainSync { models.clear(); recorder.pause(); recorder.state.value.sessionId?.let(recorder::clear)
                container.courseFollowRepository.state.value.courseId?.let(container.courseFollowRepository::pause) }
            createdId?.let { container.logRepository.deleteLog(it).getOrThrow() }
            if (signedInByTest) container.authRepository.signOut()
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 45_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(100)
        assertTrue("Timed out waiting for recording state", condition())
    }
}
