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
import com.example.walklog.feature.discover.observeAuthors
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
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
    val handles: Map<String, String> = emptyMap(),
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

    // 코스 목록과 작성자 조회가 같은 로그 구독을 나눠 쓰도록 공유한다
    private val catalog = requests.flatMapLatest { request ->
        container.authRepository.currentUserId.flatMapLatest { uid ->
            val feed = container.logRepository.observeFeed()
            val own = if (uid == null) flowOf(emptyList()) else container.logRepository.observeLogsByUser(uid, true)
            val saved = if (uid == null) flowOf(emptyList()) else observeSaved(uid)
            combine(feed, own, saved) { publicLogs, ownLogs, savedLogs ->
                CatalogLoad.Loaded(request, uid, publicLogs, ownLogs, savedLogs) as CatalogLoad
            }
        }.catch { e ->
            if (e !is Exception) throw e
            emit(CatalogLoad.Failed(request))
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    // 작성자 목록이 바뀔 때만 프로필 구독을 새로 걸고, 마지막 값을 들고 있어서 그동안 아이디가 잠깐 비지 않는다
    private val authors = catalog.filterIsInstance<CatalogLoad.Loaded>()
        .map { load -> (load.publicLogs + load.ownLogs + load.savedLogs).map(WalkLog::authorId).toSet() }
        .distinctUntilChanged()
        .flatMapLatest(container.userRepository::observeAuthors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val state = (if (logId == null) observeCatalog() else observeFixedLog(logId))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    fun retry() = requests.update { it + 1 }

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

    private fun observeFixedLog(id: String): Flow<MapUiState> = requests.flatMapLatest {
        container.authRepository.currentUserId.flatMapLatest {
            container.logRepository.observeLog(id).map { log ->
                MapUiState(loading = false, selectedCourse = log?.toMapCourse())
            }
        }.onStart { emit(MapUiState()) }.catch { emit(MapUiState(loading = false, loadFailed = true)) }
    }

    // 다시 시도하면 새 요청의 결과가 올 때까지 이전 결과 대신 로딩을 보여 준다
    private fun observeCatalog(): Flow<MapUiState> = combine(requests, catalog, authors) { request, load, users ->
        when {
            load.request != request -> MapUiState()
            load !is CatalogLoad.Loaded -> MapUiState(loading = false, loadFailed = true)
            else -> {
                val midnight = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val today = load.ownLogs.filter { it.startedAt >= midnight }
                MapUiState(
                    loading = false,
                    groups = mapOf(
                        MapCourseGroup.PUBLIC to load.publicLogs.mapNotNull(WalkLog::toMapCourse),
                        MapCourseGroup.SAVED to load.savedLogs.mapNotNull(WalkLog::toMapCourse),
                        MapCourseGroup.MINE to load.ownLogs.mapNotNull(WalkLog::toMapCourse),
                    ),
                    signedIn = load.uid != null,
                    todayMinutes = today.sumOf(WalkLog::minutes),
                    todayPhotos = today.sumOf { it.photos.size },
                    handles = users.mapNotNull { (id, user) -> user?.let { id to it.handle } }.toMap(),
                )
            }
        }
    }

    private fun observeSaved(uid: String): Flow<List<WalkLog>> =
        container.saveRepository.observeSavedLogIds(uid).flatMapLatest { ids ->
            val logs = ids.distinct().map(container.logRepository::observeLog)
            if (logs.isEmpty()) flowOf(emptyList()) else combine(logs) { found -> found.filterNotNull() }
        }
}

private sealed interface CatalogLoad {
    val request: Int

    data class Loaded(
        override val request: Int,
        val uid: String?,
        val publicLogs: List<WalkLog>,
        val ownLogs: List<WalkLog>,
        val savedLogs: List<WalkLog>,
    ) : CatalogLoad

    data class Failed(override val request: Int) : CatalogLoad
}

private fun WalkLog.toMapCourse(): MapCourse? = toSharedCourse()?.let { MapCourse(this, it) }
