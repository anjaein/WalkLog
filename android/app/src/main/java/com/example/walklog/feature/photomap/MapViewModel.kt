package com.example.walklog.feature.photomap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.toGeoPoint
import com.example.walklog.data.model.toSharedCourse
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class MapCourse(val log: WalkLog, val course: SharedCourse)

internal enum class MapCourseGroup { PUBLIC, SAVED, MINE }

internal data class MapUiState(
    val loading: Boolean = true,
    val groups: Map<MapCourseGroup, List<MapCourse>> = emptyMap(),
    val selectedCourse: MapCourse? = null,
    val loadFailed: Boolean = false,
    val signedIn: Boolean = false,
    val todayMinutes: Int = 0,
    val todayPhotos: Int = 0,
)

internal data class MapLocationUiState(val position: GeoPoint? = null, val message: Int? = null)
internal data class MapSelection(val group: MapCourseGroup = MapCourseGroup.SAVED, val logId: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
internal class MapViewModel(
    private val container: AppContainer,
    private val logId: String?,
) : ViewModel() {
    private val requests = MutableStateFlow(0)
    val location = MutableStateFlow(MapLocationUiState())
    val selection = MutableStateFlow(MapSelection())
    val state = requests.flatMapLatest {
        val courses = if (logId == null) observeCatalog() else {
            container.authRepository.currentUserId.flatMapLatest {
                container.logRepository.observeLog(logId).map { log ->
                    MapUiState(loading = false, selectedCourse = log?.toMapCourse())
                }
            }
        }
        courses.onStart { emit(MapUiState()) }.catch { emit(MapUiState(loading = false, loadFailed = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    fun retry() = requests.update { it + 1 }

    fun selectGroup(group: MapCourseGroup) {
        selection.value = MapSelection(group)
    }

    fun selectCourse(group: MapCourseGroup, logId: String) {
        selection.value = MapSelection(group, logId)
    }

    fun locate() {
        viewModelScope.launch {
            val point = container.locationRepository.currentLocation().getOrNull()?.toGeoPoint()
            location.value = if (point == null) {
                location.value.copy(message = R.string.walk_location_unavailable)
            } else {
                MapLocationUiState(position = point)
            }
        }
    }

    fun locationDenied() {
        location.update { it.copy(message = R.string.walk_location_permission) }
    }

    private fun observeCatalog(): Flow<MapUiState> = container.authRepository.currentUserId.flatMapLatest { uid ->
        val feed = container.logRepository.observeFeed()
        val own = if (uid == null) flowOf(emptyList()) else container.logRepository.observeLogsByUser(uid, true)
        val saved = if (uid == null) flowOf(emptyList()) else observeSaved(uid)
        combine(feed, own, saved) { publicLogs, ownLogs, savedLogs ->
            val midnight = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val today = ownLogs.filter { it.startedAt >= midnight }
            MapUiState(
                loading = false,
                groups = mapOf(
                    MapCourseGroup.PUBLIC to publicLogs.mapNotNull(WalkLog::toMapCourse),
                    MapCourseGroup.SAVED to savedLogs.mapNotNull(WalkLog::toMapCourse),
                    MapCourseGroup.MINE to ownLogs.mapNotNull(WalkLog::toMapCourse),
                ),
                signedIn = uid != null,
                todayMinutes = today.sumOf(WalkLog::minutes),
                todayPhotos = today.sumOf { it.photos.size },
            )
        }
    }

    private fun observeSaved(uid: String): Flow<List<WalkLog>> =
        container.saveRepository.observeSavedLogIds(uid).flatMapLatest { ids ->
            val logs = ids.distinct().map(container.logRepository::observeLog)
            if (logs.isEmpty()) flowOf(emptyList()) else combine(logs) { found -> found.filterNotNull() }
        }
}

private fun WalkLog.toMapCourse(): MapCourse? = toSharedCourse()?.let { MapCourse(this, it) }
