package com.example.walklog.feature.photomap

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.toGeoPoint
import com.example.walklog.data.model.toSharedCourse
import com.example.walklog.data.recording.dayStartOf
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.SharedCourse
import com.example.walklog.feature.discover.observeAuthors
import com.example.walklog.feature.record.MAX_WALK_PHOTOS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class MapCourse(val log: WalkLog, val course: SharedCourse)

internal enum class MapCourseGroup { PUBLIC, SAVED, MINE }

internal data class MapUiState(
    val loading: Boolean = true,
    val groups: Map<MapCourseGroup, List<MapCourse>> = emptyMap(),
    val selectedCourse: MapCourse? = null,
    val loadFailed: Boolean = false,
    val signedIn: Boolean = false,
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

    private val photoWork = MutableStateFlow(PhotoWork())
    private val recordings = container.walkRecordingRepository
    private val moves = Mutex()

    /** 직접 기록. 기록 중이면 지도 탭은 오늘 기록과 미리 넣은 사진만 보여 준다. */
    val recording: StateFlow<MapRecordingUiState> = combine(recordings.state, photoWork) { recording, work ->
        recording.toMapRecording(work.adding, work.message)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), recordings.state.value.toMapRecording(false, null))

    fun retry() = requests.update { it + 1 }

    fun stopRecording() {
        photoWork.value = PhotoWork()
        recordings.stop()
    }

    fun addRecordedPhotos(uris: List<Uri>) = addPhotos(uris, placedAt = null)

    /**
     * 위치 정하기에서 고른 사진을 [placedAt] 시각의 코스 위 자리로 붙인다.
     * 판이 열린 사이 기록이 멈췄거나 날이 바뀌었으면 붙이지 않는다(다른 날 코스에서 고른 시각이 오늘 사진에 적히지 않게).
     */
    fun addPlacedPhotos(uris: List<Uri>, placedAt: Long) {
        val current = recordings.state.value
        val today = current.today ?: return
        if (!current.recording || dayStartOf(placedAt) != today.dayStartMillis) return
        addPhotos(uris, placedAt)
    }

    private fun addPhotos(uris: List<Uri>, placedAt: Long?) {
        if (photoWork.value.adding) return
        val existing = recordings.state.value.today?.photos.orEmpty().map { it.uri }.toSet()
        val candidates = uris.distinct().filterNot(existing::contains)
        val selected = candidates.take((MAX_WALK_PHOTOS - existing.size).coerceAtLeast(0))
        val limited = candidates.size > selected.size
        if (selected.isEmpty()) {
            photoWork.value = PhotoWork(message = if (limited) R.string.walk_record_photo_limit else null)
            return
        }
        photoWork.value = PhotoWork(adding = true)
        viewModelScope.launch {
            val unreadable = recordings.addPhotos(selected, placedAt).getOrNull()
            photoWork.value = PhotoWork(
                message = when {
                    unreadable == null -> R.string.walk_record_photo_save_failed
                    unreadable > 0 -> R.string.error_photo_unreadable
                    limited -> R.string.walk_record_photo_limit
                    else -> null
                },
            )
        }
    }

    /** 지도에서 끌어 옮긴 핀의 사진들을 [placedAt] 시각의 코스 위 자리로 기록에 적는다(로그 남기기 ②와 같은 자리). */
    fun moveRecordedPhotos(uris: List<Uri>, placedAt: Long) {
        val today = recordings.state.value.today ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            // 지도 탭을 바로 떠나도 쓰던 것은 끝내고, 빠르게 여러 번 옮겨도 마지막 자리가 남게 차례로 쓴다
            withContext(NonCancellable) {
                moves.withLock { recordings.placePhotos(today.dayStartMillis, uris, placedAt, attach = false) }
            }
        }
    }

    fun removeRecordedPhoto(uri: Uri) {
        photoWork.update { it.copy(message = null) }
        viewModelScope.launch { recordings.removePhoto(uri) }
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
            else -> MapUiState(
                loading = false,
                groups = mapOf(
                    MapCourseGroup.PUBLIC to load.publicLogs.mapNotNull(WalkLog::toMapCourse),
                    MapCourseGroup.SAVED to load.savedLogs.mapNotNull(WalkLog::toMapCourse),
                    MapCourseGroup.MINE to load.ownLogs.mapNotNull(WalkLog::toMapCourse),
                ),
                signedIn = load.uid != null,
                handles = users.mapNotNull { (id, user) -> user?.let { id to it.handle } }.toMap(),
            )
        }
    }

    private fun observeSaved(uid: String): Flow<List<WalkLog>> =
        container.saveRepository.observeSavedLogIds(uid).flatMapLatest { ids ->
            val logs = ids.distinct().map(container.logRepository::observeLog)
            if (logs.isEmpty()) flowOf(emptyList()) else combine(logs) { found -> found.filterNotNull() }
        }
}

private data class PhotoWork(val adding: Boolean = false, val message: Int? = null)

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
