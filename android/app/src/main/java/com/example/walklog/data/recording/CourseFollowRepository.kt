package com.example.walklog.data.recording

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.walklog.domain.CourseProgress
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.updateCourseProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class CourseFollowState(
    val courseId: String? = null, val title: String = "", val tracking: Boolean = false,
    val position: GeoPoint? = null, val progress: CourseProgress? = null,
    val rejoined: Boolean = false, val failed: Boolean = false,
)

interface CourseFollowRepository {
    val state: StateFlow<CourseFollowState>
    fun start(course: SharedCourse): Result<Unit>
    fun pause(courseId: String)
}

internal class ForegroundCourseFollowRepository(context: Context) : CourseFollowRepository {
    private val appContext = context.applicationContext
    private val store = WalkLocalStore(appContext)
    private val mutableState = MutableStateFlow(restore())
    override val state = mutableState.asStateFlow()
    internal var course: SharedCourse? = null
        private set
    internal var generation = 0L
        private set

    override fun start(course: SharedCourse): Result<Unit> = runCatching {
        check(ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
        this.course = course
        generation++
        mutableState.value = if (state.value.courseId == course.sourceLogId) state.value.copy(tracking = true, failed = false)
            else CourseFollowState(course.sourceLogId, course.title, tracking = true)
        try { ContextCompat.startForegroundService(appContext, Intent(appContext, CourseFollowService::class.java)) }
        catch (e: Exception) { interrupt(); throw e }
        persist()
    }

    internal fun accept(point: GeoPoint) {
        val target = course ?: return
        if (!state.value.tracking) return
        val previous = state.value.progress
        val progress = updateCourseProgress(target, point, previous)
        mutableState.value = state.value.copy(position = point, progress = progress,
            rejoined = previous?.isOffCourse == true && !progress.isOffCourse)
        persist()
    }

    override fun pause(courseId: String) {
        if (state.value.courseId != courseId) return
        generation++
        mutableState.value = state.value.copy(tracking = false, courseId = null)
        appContext.stopService(Intent(appContext, CourseFollowService::class.java))
        persist()
    }

    internal fun interrupt() {
        mutableState.value = state.value.copy(tracking = false, failed = true)
        persist()
    }

    private fun persist() {
        val current = state.value
        store.write("follow", JSONObject().put("id", current.courseId ?: "").put("title", current.title)
            .put("covered", current.progress?.coveredDistanceMeters ?: 0.0)
            .put("remaining", current.progress?.remainingDistanceMeters ?: 0.0)
            .put("fraction", current.progress?.fraction ?: 0.0).put("off", current.progress?.isOffCourse ?: false)
            .put("distance", current.progress?.distanceToCourseMeters ?: 0.0))
    }

    private fun restore(): CourseFollowState {
        val json = store.read("follow") ?: return CourseFollowState()
        val id = json.optString("id").takeIf(String::isNotBlank) ?: return CourseFollowState()
        val progress = if (json.optDouble("covered") + json.optDouble("remaining") > 0) CourseProgress(
            json.optDouble("fraction"), json.optDouble("covered"), json.optDouble("remaining"),
            json.optDouble("distance"), json.optBoolean("off")) else null
        return CourseFollowState(id, json.optString("title"), progress = progress)
    }
}
