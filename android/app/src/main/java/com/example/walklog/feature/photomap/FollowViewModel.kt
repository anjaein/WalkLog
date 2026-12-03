package com.example.walklog.feature.photomap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.toGeoPoint
import com.example.walklog.data.model.toSharedCourse
import com.example.walklog.domain.CourseProgress
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.domain.updateCourseProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class FollowUiState(
    val course: SharedCourse? = null,
    val photos: List<LogPhoto> = emptyList(),
    val minutes: Int = 0,
    val position: GeoPoint? = null,
    val progress: CourseProgress? = null,
    val tracking: Boolean = false,
    val rejoined: Boolean = false,
    val loading: Boolean = true,
    val message: Int? = null,
)

internal class FollowViewModel(private val container: AppContainer, private val courseId: String) : ViewModel() {
    private val mutableState = MutableStateFlow(FollowUiState())
    val state = mutableState.asStateFlow()
    private var collection: Job? = null
    private var load: Job? = null

    init {
        reload()
    }

    fun reload() {
        if (load?.isActive == true) return
        pause()
        mutableState.value = FollowUiState()
        load = viewModelScope.launch {
            try {
                val log = container.logRepository.observeLog(courseId).first()
                val course = log?.toSharedCourse()
                mutableState.value = FollowUiState(
                    course = course, photos = log?.photos.orEmpty(), loading = false,
                    minutes = log?.minutes ?: 0,
                    message = if (course == null) R.string.walk_course_empty else null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.value = FollowUiState(loading = false, message = R.string.walk_course_load_failed)
            }
        }
    }

    fun start() {
        val course = mutableState.value.course ?: return
        if (collection?.isActive == true) return
        mutableState.update { it.copy(tracking = true, message = null) }
        collection = viewModelScope.launch {
            try {
                container.locationRepository.locationUpdates().collect { fix ->
                    if (fix.accuracyMeters != null && fix.accuracyMeters !in 0.0..30.0) return@collect
                    val point = fix.toGeoPoint() ?: return@collect
                    mutableState.update { previous ->
                        val updated = updateCourseProgress(course, point, previous.progress)
                        previous.copy(
                            position = point,
                            progress = updated,
                            rejoined = !updated.isOffCourse && previous.progress?.isOffCourse == true,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(tracking = false, message = R.string.walk_location_unavailable) }
            }
        }
    }

    fun pause() {
        collection?.cancel()
        collection = null
        mutableState.update { it.copy(tracking = false) }
    }

    fun locationDenied() {
        mutableState.update { it.copy(message = R.string.walk_precise_location_permission) }
    }
}
