package com.example.walklog.recording

import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walklog.BuildConfig
import com.example.walklog.MainActivity
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.recording.ForegroundRecordingRepository
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.feature.record.RecordViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RecordScreenFlowTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val container get() = (context.applicationContext as WalkLogApplication).container

    @Test fun editWriteReturnAndRegisterAreConnected() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.USE_EMULATOR && (args.getString("screenFlow") == "true" || args.getString("qaPreview") == "true"))
        val sessionId = prepare()
        val scenario = openRecording()
        try {
            screenshot("00-open")
            await { has("언제 걸은 걸 남길까요?") }
            screenshot("01-time")
            if (args.getString("qaPreview") == "true") return@runBlocking
            click("다음")
            await { has("추천") }
            assertTrue(has("첫 사진")); assertTrue(has("마지막 사진"))
            screenshot("02-course")
            click("사진 2")
            await { has("사진 위치 바꾸기") || has("핀을 길게") }
            screenshot("03-photos")
            click("확인 사진 1")
            click("사진 위치 바꾸기")
            await { has("이 자리에 사진 넣기") }
            click("사진 위치를 정하는 지도")
            screenshot("03a-position")
            click("이 자리에 사진 넣기")
            await { has("사진 2") }
            click("추가")
            await { has("이 자리에 사진 넣기") }
            click("사진 위치를 정하는 지도")
            click("이 자리에 사진 넣기")
            await { has("사진 고르기") }
            screenshot("03b-library")
            click("뒤로")
            await { has("사진 2") }
            click("다음")
            await { has("고치기") }
            screenshot("04-writing")
            click("고치기")
            await { has("사진 2") && !has("고치기") }
            click("다음")
            await { has("고치기") }
            click("등록")
            await(45_000) { has("로그를 등록했어요") }
            await { has("로그 보기") }
            screenshot("05-done")
            val saved = withTimeout(10_000) { container.logRepository.observeLog(sessionId).first { it != null } }!!
            assertEquals(2, saved.photos.size)
            assertTrue(saved.photos.all { it.placedAt != null })
            assertNotNull(saved.selectedStartedAt)
            assertNotNull(saved.selectedEndedAt)
        } finally {
            if (args.getString("qaPreview") != "true") {
                container.logRepository.deleteLog(sessionId).getOrThrow()
                scenario.close()
            }
        }
    }

    private suspend fun prepare(): String {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.READ_MEDIA_IMAGES)
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.ACCESS_MEDIA_LOCATION)
        }
        container.authRepository.signInWithEmail("seokdu@walklog.test", "walklog-seed-1234").getOrThrow()
        val recorder = container.recordingRepository as ForegroundRecordingRepository
        val models = ViewModelStore()
        lateinit var model: RecordViewModel
        var began = 0L
        instrumentation.runOnMainSync {
            recorder.pause(); recorder.state.value.sessionId?.let(recorder::clear)
            began = System.currentTimeMillis() - 120_000
            recorder.session.restore(RecordingState(sessionId = java.util.UUID.randomUUID().toString(), startedAtMillis = began,
                elapsedMillis = 120_000, route = cleanGpsRoute((0..6).map { index ->
                    RoutePoint(GeoPoint(37.55, 126.9 + index * .0002), began + index * 20_000)
                })))
            model = RecordViewModel(container); models.put("draft", model)
        }
        await { model.state.value.route.distanceMeters > 0 && model.state.value.signedIn }
        val photo = File(context.filesDir, "qa-walk-photo.jpg")
        instrumentation.context.assets.open("seed-photos/park-path.jpg").use { input -> photo.outputStream().use(input::copyTo) }
        instrumentation.runOnMainSync {
            model.setTitle("화면 확인용 산책")
            model.setText("피그마와 기록 흐름을 확인하는 로컬 테스트 초안입니다.")
            model.addPhotos(listOf(photo.toUri()), RoutePoint(GeoPoint(37.55, 126.9004), began + 40_000))
        }
        await { model.state.value.photos.size == 1 && !model.state.value.importingPhotos }
        val second = File(context.filesDir, "qa-walk-photo-2.jpg")
        photo.copyTo(second, overwrite = true)
        instrumentation.runOnMainSync { model.addPhotos(listOf(second.toUri()), RoutePoint(GeoPoint(37.55, 126.90045), began + 45_000)) }
        await { model.state.value.photos.size == 2 && !model.state.value.importingPhotos }
        instrumentation.runOnMainSync { model.state.value.photos.forEachIndexed { index, photo -> model.renamePhoto(photo.id, "확인 사진 ${index + 1}") } }
        val id = checkNotNull(recorder.state.value.sessionId)
        await { container.walkLocalStore.read("new-draft")?.optJSONArray("photos")?.let { photos ->
            photos.length() == 2 && photos.optJSONObject(0)?.optJSONObject("photo")?.optString("title") == "확인 사진 1"
        } == true }
        instrumentation.runOnMainSync { models.clear() }
        return id
    }

    private fun openRecording(): ActivityScenario<MainActivity> = ActivityScenario.launch(
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(MainActivity.EXTRA_OPEN_RECORDING, true))

    private fun nodes(): List<AccessibilityNodeInfo> {
        if (android.os.Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.clearCache()
        val queue = java.util.ArrayDeque<AccessibilityNodeInfo>()
        instrumentation.uiAutomation.rootInActiveWindow?.let(queue::add)
        val result = mutableListOf<AccessibilityNodeInfo>()
        while (queue.isNotEmpty() && result.size < 1000) {
            val item = queue.removeFirst(); result += item
            repeat(item.childCount) { index -> item.getChild(index)?.let(queue::add) }
        }
        return result
    }
    private fun has(text: String): Boolean = nodes().any { it.isVisibleToUser &&
        (it.text?.toString()?.contains(text) == true || it.contentDescription?.toString()?.contains(text) == true) }

    private fun click(text: String) {
        await { has(text) }
        val nodes = nodes().filter { it.isVisibleToUser && (it.text?.toString()?.contains(text) == true || it.contentDescription?.toString()?.contains(text) == true) }
        val node = nodes.firstOrNull { it.text?.toString() == text } ?: nodes.first()
        val bounds = android.graphics.Rect()
        node.getBoundsInScreen(bounds)
        assertTrue("Empty target for $text", !bounds.isEmpty)
        val down = SystemClock.uptimeMillis()
        fun event(action: Int) {
            val input = android.view.MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                bounds.exactCenterX(), bounds.exactCenterY(), 0).apply { source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
            try { assertTrue("Could not tap $text", instrumentation.uiAutomation.injectInputEvent(input, true)) }
            finally { input.recycle() }
        }
        event(android.view.MotionEvent.ACTION_DOWN)
        Thread.sleep(60)
        event(android.view.MotionEvent.ACTION_UP)
        instrumentation.waitForIdleSync()
    }

    private fun screenshot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun await(timeout: Long = 10_000, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(100)
        if (!condition()) {
            screenshot("failure")
            throw AssertionError("Timed out waiting for screen state: " + nodes().mapNotNull { it.text?.toString() ?: it.contentDescription?.toString() }.joinToString(" | "))
        }
    }
}
