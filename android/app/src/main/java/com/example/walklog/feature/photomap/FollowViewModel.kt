package com.example.walklog.feature.photomap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.toSharedCourse
import com.example.walklog.domain.CourseProgress
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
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
    private var load: Job? = null

    init {
        reload()
        viewModelScope.launch {
            container.courseFollowRepository.state.collect { tracking ->
                if (tracking.courseId == courseId) mutableState.update { current -> current.copy(
                    position = tracking.position, progress = tracking.progress, tracking = tracking.tracking,
                    rejoined = tracking.rejoined,
                    message = if (tracking.failed) R.string.walk_location_unavailable else current.message,
                ) }
                else mutableState.update { it.copy(tracking = false, position = null, progress = null, rejoined = false) }
            }
        }
    }

    fun reload() {
        if (load?.isActive == true) return
        mutableState.value = FollowUiState()
        load = viewModelScope.launch {
            try {
                val log = container.logRepository.observeLog(courseId).first()
                val course = log?.toSharedCourse()
                val active = container.courseFollowRepository.state.value.takeIf { it.courseId == courseId }
                mutableState.value = FollowUiState(
                    course = course, photos = log?.photos.orEmpty(), loading = false,
                    minutes = log?.minutes ?: 0,
                    message = if (course == null) R.string.walk_course_empty else null,
                    position = active?.position, progress = active?.progress, tracking = active?.tracking ?: false,
                    rejoined = active?.rejoined ?: false,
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
        container.courseFollowRepository.start(course).onFailure { locationDenied() }
    }

    fun pause() {
        container.courseFollowRepository.pause(courseId)
    }

    fun locationDenied() {
        mutableState.update { it.copy(message = R.string.walk_precise_location_permission) }
    }
}
