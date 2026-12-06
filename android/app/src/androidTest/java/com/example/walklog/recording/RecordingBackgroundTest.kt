package com.example.walklog.recording

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walklog.MainActivity
import com.example.walklog.WalkLogApplication
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.buildSharedCourse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingBackgroundTest {
    @Test
    fun screenOffKeepsCollectingLocationsForFiveMinutes() {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("screenOff") == "true" && Build.VERSION.SDK_INT >= 28)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        automation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
        automation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) automation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val container = (context.applicationContext as WalkLogApplication).container
        val repository = container.recordingRepository
        val following = container.courseFollowRepository
        val now = System.currentTimeMillis()
        val course = checkNotNull(buildSharedCourse("qa-background", "백그라운드 검증 코스", cleanGpsRoute((0..100).map { index ->
            RoutePoint(GeoPoint(37.55, 126.9 + index * .00005), now + index * 4_000)
        })))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { repository.start().getOrThrow(); following.start(course).getOrThrow() }
                val readyBy = SystemClock.elapsedRealtime() + 10_000
                while (!repository.state.value.isRecording && SystemClock.elapsedRealtime() < readyBy) Thread.sleep(100)
                assertTrue("Location foreground service did not start", repository.state.value.isRecording)
                val offAt = System.currentTimeMillis()
                automation.executeShellCommand("input keyevent KEYCODE_SLEEP").close()
                repeat(300) { second ->
                    Thread.sleep(1_000)
                    assertTrue("Recording stopped with screen off", repository.state.value.isRecording)
                    assertTrue("Following stopped with screen off", following.state.value.tracking)
                    if ((second + 1) % 30 == 0) instrumentation.sendStatus(0, Bundle().apply {
                        putString("stream", "Screen-off recording: ${second + 1}s, points=${repository.state.value.route.segments.sumOf { it.size }}\n")
                    })
                }
                val recorded = repository.state.value
                assertTrue(recorded.elapsedMillis >= 295_000)
                assertTrue("Inject emulator GPS fixes while this test runs", recorded.route.segments.sumOf { it.size } >= 5)
                assertTrue("No recent location received with screen off", (recorded.route.endMillis ?: 0) > offAt + 270_000)
                assertTrue("The walking route did not grow", recorded.distanceMeters > 10)
                assertTrue("Following did not advance while screen was off", (following.state.value.progress?.coveredDistanceMeters ?: 0.0) > 10)
            } finally {
                instrumentation.runOnMainSync { repository.pause(); following.pause(course.sourceLogId) }
                automation.executeShellCommand("input keyevent KEYCODE_WAKEUP").close()
            }
        }
    }
}
