package com.example.walklog.feature.record

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.AppContainer
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.LocationPermissionException
import com.example.walklog.data.PhotoUnreadableException
import com.example.walklog.data.PhotoUploadException
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.coordinates
import com.example.walklog.data.model.toLogRoute
import com.example.walklog.data.model.toWalkRoute
import com.example.walklog.data.photo.PhotoMetadata
import com.example.walklog.data.photo.LibraryPhoto
import com.example.walklog.data.photo.WalkAddress
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.selection
import com.example.walklog.data.recording.DraftPhoto
import com.example.walklog.data.recording.WalkDraft
import com.example.walklog.data.recording.draft
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.walklog.domain.cleanGpsRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import com.example.walklog.data.recording.RecordingFailure

internal const val MAX_WALK_PHOTOS = 12

internal data class RecordPhotoDraft(
    val id: String,
    val uri: Uri,
    val metadata: PhotoMetadata,
    val title: String = "",
    val note: String = "",
    val existing: LogPhoto? = null,
    val placement: RoutePoint? = null,
) {
    fun domainPhoto() = WalkPhoto(
        id, placement?.timestampMillis ?: metadata.takenAt?.takeIf { it >= 0 }, placement?.position ?: coordinates(metadata.lat, metadata.lng), title, note,
    )

    fun withLabels(photo: LogPhoto) = photo.copy(
        title = title.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
        placedLat = placement?.position?.latitude ?: photo.placedLat,
        placedLng = placement?.position?.longitude ?: photo.placedLng,
        placedAt = placement?.timestampMillis ?: photo.placedAt,
    )
}

internal data class RecordUiState(
    val route: WalkRoute = cleanGpsRoute(emptyList()),
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
    val selectedStartedAt: Long? = null,
    val selectedEndedAt: Long? = null,
    val recording: Boolean = false,
    val recordingStarting: Boolean = false,
    val recordingSessionId: String? = null,
    val recordingElapsedMillis: Long = 0,
    val loading: Boolean = false,
    val canEditLog: Boolean = true,
    val signedIn: Boolean = false,
    val title: String = "",
    val text: String = "",
    val place: String = "",
    val visibility: Visibility = Visibility.PRIVATE,
    val photos: List<RecordPhotoDraft> = emptyList(),
    val importingPhotos: Boolean = false,
    val saving: Boolean = false,
    val pendingRetry: Boolean = false,
    val savedId: String? = null,
    val message: Int? = null,
    val library: List<LibraryPhoto> = emptyList(),
    val libraryLoading: Boolean = false,
    val addresses: List<WalkAddress> = emptyList(),
    val addressLoading: Boolean = false,
) {
    val canEditDraft: Boolean get() = canEditLog && !loading && !saving && !pendingRetry &&
        !recording && !recordingStarting && savedId == null
}

internal fun WalkRoute.cutToFraction(range: ClosedFloatingPointRange<Float>): WalkRoute {
    val start = startMillis ?: return this
    val elapsed = elapsedMillis
    return cut(start + (elapsed * range.start.toDouble()).toLong(), start + (elapsed * range.endInclusive.toDouble()).toLong())
}

internal class RecordViewModel(
    private val container: AppContainer,
    private val editLogId: String? = null,
) : ViewModel() {
    private val mutableState = MutableStateFlow(RecordUiState(loading = editLogId != null))
    val state = mutableState.asStateFlow()
    private val logId = editLogId ?: UUID.randomUUID().toString()
    private var originalLog: WalkLog? = null
    private var pendingWrite: WalkLog? = null
    private var choseVisibility = false
    private var draftOwnerId = container.authRepository.currentUserIdNow()
    private val draftKey = editLogId?.let { "edit-$it" } ?: "new-draft"

    init {
        if (editLogId == null) {
            val restored = container.walkLocalStore.draft(draftKey)
            val sessionId = container.recordingRepository.state.value.sessionId
            if (restored != null && restored.sessionId == sessionId) {
                draftOwnerId = restored.ownerId
                val canOpen = restored.ownerId == null || restored.ownerId == container.authRepository.currentUserIdNow()
                mutableState.value = restored.applyTo(mutableState.value.copy(recordingSessionId = sessionId,
                    canEditLog = canOpen, message = if (canOpen) null else R.string.walk_record_draft_owner))
                choseVisibility = true
            }
        }
        if (editLogId == null) viewModelScope.launch {
            var previousFailure: RecordingFailure? = null
            container.recordingRepository.state.collect { snapshot ->
                val failureChanged = snapshot.failure != previousFailure
                previousFailure = snapshot.failure
                mutableState.update { draft ->
                    if (draft.savedId != null) draft else draft.copy(
                        route = snapshot.route,
                        range = if (snapshot.isRecording || snapshot.sessionId != draft.recordingSessionId) 0f..1f else draft.range,
                        recording = snapshot.isRecording,
                        recordingStarting = snapshot.isStarting,
                        recordingSessionId = snapshot.sessionId,
                        recordingElapsedMillis = snapshot.elapsedMillis,
                        selectedStartedAt = if (snapshot.isRecording) null else draft.selectedStartedAt,
                        selectedEndedAt = if (snapshot.isRecording) null else draft.selectedEndedAt,
                        message = if (failureChanged && snapshot.failure != null) when (snapshot.failure) {
                            RecordingFailure.LOCATION_PERMISSION -> R.string.walk_precise_location_permission
                            RecordingFailure.LOCATION_UNAVAILABLE -> R.string.walk_location_unavailable
                            RecordingFailure.START_FAILED -> R.string.recording_start_failed
                            RecordingFailure.INTERRUPTED -> R.string.recording_interrupted
                        } else draft.message,
                    )
                }
            }
        }
        viewModelScope.launch {
            container.authRepository.currentUserId.collectLatest { uid ->
                if (editLogId == null && draftOwnerId == null && uid != null) draftOwnerId = uid
                mutableState.update { it.copy(signedIn = uid != null) }
                if (editLogId == null) {
                    val canOpen = draftOwnerId == null || draftOwnerId == uid
                    mutableState.update { it.copy(canEditLog = canOpen,
                        message = if (!canOpen) R.string.walk_record_draft_owner else if (it.message == R.string.walk_record_draft_owner) null else it.message) }
                }
                if (editLogId != null) {
                    if (originalLog != null && originalLog?.authorId == uid) return@collectLatest
                    readExistingLog(editLogId, uid)
                } else if (uid != null && !choseVisibility) {
                    try {
                        val user = container.userRepository.observeUser(uid).first()
                        if (user != null && !choseVisibility && mutableState.value.canEditDraft) {
                            mutableState.update { it.copy(visibility = user.defaultVisibility) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // 새 로그는 프로필 공개 범위를 읽지 못하면 나만 보기로 남긴다.
                    }
                }
            }
        }
        viewModelScope.launch {
            state.map { draft ->
                if (draft.savedId != null) null else draft.toStoredDraft()
            }.distinctUntilChanged().collect { container.walkLocalStore.draft(draftKey, it) }
        }
    }

    private suspend fun readExistingLog(id: String, uid: String?) {
        originalLog = null
        mutableState.value = RecordUiState(loading = true, signedIn = uid != null)
        try {
            val log = if (uid == null) null else container.logRepository.observeLog(id).first()
            if (log == null || log.authorId != uid) {
                mutableState.update { it.copy(loading = false, canEditLog = false, message = R.string.walk_record_edit_unavailable) }
                return
            }
            originalLog = log
            mutableState.value = RecordUiState(
                route = log.toWalkRoute(),
                signedIn = true,
                title = log.title,
                text = log.text,
                place = log.place,
                visibility = log.visibility,
                selectedStartedAt = log.selectedStartedAt,
                selectedEndedAt = log.selectedEndedAt,
                photos = log.photos.mapIndexed { index, photo ->
                    RecordPhotoDraft(
                        index.toString(), photo.url.toUri(), PhotoMetadata(photo.lat, photo.lng, photo.takenAt),
                        photo.title.orEmpty(), photo.note.orEmpty(), photo,
                        coordinates(photo.placedLat, photo.placedLng)?.let { position ->
                            photo.placedAt?.let { RoutePoint(position, it) }
                        },
                    )
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.update { it.copy(loading = false, canEditLog = false, message = R.string.walk_course_load_failed) }
        }
    }

    fun startRecording() {
        if (editLogId != null || pendingWrite != null || mutableState.value.saving || mutableState.value.savedId != null) return
        mutableState.update { it.copy(message = null) }
        container.recordingRepository.start().onFailure { error ->
            mutableState.update { it.copy(message = if (error is LocationPermissionException)
                R.string.walk_precise_location_permission else R.string.recording_start_failed) }
        }
    }

    fun stopRecording() {
        if (editLogId == null) container.recordingRepository.pause()
    }

    fun locationDenied() {
        mutableState.update { it.copy(message = R.string.walk_precise_location_permission) }
    }

    fun setRange(range: ClosedFloatingPointRange<Float>) = edit { draft ->
        val full = draft.route
        val start = full.startMillis ?: return@edit draft
        if (full.elapsedMillis <= 0) return@edit draft
        val lower = draft.selectedStartedAt?.let { ((it - start).toDouble() / full.elapsedMillis).toFloat().coerceIn(0f, 1f) } ?: 0f
        val upper = draft.selectedEndedAt?.let { ((it - start).toDouble() / full.elapsedMillis).toFloat().coerceIn(0f, 1f) } ?: 1f
        val from = range.start.coerceIn(lower, upper)
        val to = range.endInclusive.coerceIn(from, upper)
        if (from >= to) draft else draft.copy(range = from..to)
    }

    fun selectHours(start: Long, end: Long, resetTrim: Boolean = false) = edit { draft ->
        if (!resetTrim && draft.selectedStartedAt == start && draft.selectedEndedAt == end) return@edit draft
        val selection = draft.route.selection(start, end) ?: return@edit draft
        val fullStart = checkNotNull(draft.route.startMillis)
        val elapsed = draft.route.elapsedMillis.toFloat()
        draft.copy(selectedStartedAt = start, selectedEndedAt = end,
            range = ((selection.start - fullStart) / elapsed)..((selection.end - fullStart) / elapsed))
    }

    fun movePhoto(id: String, point: GeoPoint) = edit { draft ->
        val route = draft.route.cutToFraction(draft.range)
        val match = route.pointNear(point, Double.MAX_VALUE) ?: return@edit draft
        draft.copy(photos = draft.photos.map { if (it.id == id) it.copy(placement = match) else it })
    }

    fun photoBoundary(first: Boolean) {
        val draft = state.value
        val times = draft.photos.mapNotNull { it.domainPhoto().capturedAtMillis }.sorted()
        val time = (if (first) times.firstOrNull() else times.lastOrNull()) ?: return
        val start = draft.route.startMillis ?: return
        if (draft.route.elapsedMillis <= 0) return
        val value = ((time - start).toDouble() / draft.route.elapsedMillis).toFloat()
        setRange(if (first) value..draft.range.endInclusive else draft.range.start..value)
    }

    fun recommendRange() {
        val draft = state.value
        val start = draft.route.startMillis ?: return
        val end = draft.route.endMillis ?: return
        selectHours(draft.selectedStartedAt ?: hourFloor(start), draft.selectedEndedAt ?: hourCeiling(end), resetTrim = true)
    }
    fun setTitle(value: String) = edit { it.copy(title = value) }
    fun setText(value: String) = edit { it.copy(text = value) }
    fun setPlace(value: String) = edit { it.copy(place = value) }

    fun setVisibility(value: Visibility) {
        choseVisibility = true
        edit { it.copy(visibility = value) }
    }

    fun renamePhoto(id: String, title: String) = edit { draft ->
        draft.copy(photos = draft.photos.map { if (it.id == id) it.copy(title = title) else it })
    }

    fun changePhotoNote(id: String, note: String) = edit { draft ->
        draft.copy(photos = draft.photos.map { if (it.id == id) it.copy(note = note) else it })
    }

    fun removePhoto(id: String) = edit { draft -> draft.copy(photos = draft.photos.filterNot { it.id == id }) }

    fun loadPhotos() {
        mutableState.update { it.copy(libraryLoading = true) }
        viewModelScope.launch {
            val result = container.walkMediaRepository.photos()
            mutableState.update { it.copy(libraryLoading = false, library = result.getOrDefault(emptyList())) }
        }
    }

    private var addressRequest: kotlinx.coroutines.Job? = null
    fun findAddress(query: String) {
        addressRequest?.cancel()
        mutableState.update { it.copy(addressLoading = query.isNotBlank(), addresses = emptyList()) }
        if (query.isBlank()) return
        addressRequest = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            val found = container.walkMediaRepository.addresses(query).getOrDefault(emptyList())
            val route = state.value.route.cutToFraction(state.value.range)
            val ordered = found.sortedBy { address -> route.pointNear(address.position, Double.MAX_VALUE)?.let {
                com.example.walklog.domain.distanceMeters(it.position, address.position)
            } ?: Double.MAX_VALUE }
            mutableState.update { it.copy(addressLoading = false, addresses = ordered) }
        }
    }

    fun addPhotos(uris: List<Uri>, placement: RoutePoint? = null) {
        val draft = mutableState.value
        if (!draft.canEditDraft || draft.importingPhotos) return
        val existingUris = draft.photos.map(RecordPhotoDraft::uri).toSet()
        val candidates = uris.distinct().filterNot(existingUris::contains)
        val selected = candidates.take((MAX_WALK_PHOTOS - draft.photos.size).coerceAtLeast(0))
        if (selected.isEmpty()) return

        mutableState.update { it.copy(importingPhotos = true, message = null) }
        viewModelScope.launch {
            var message = if (candidates.size > selected.size) R.string.walk_record_photo_limit else null
            try {
                for (uri in selected) {
                    container.photoProcessor.retainAccess(uri)
                    val metadata = try {
                        container.photoProcessor.metadata(uri)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = R.string.walk_record_photo_metadata
                        PhotoMetadata(null, null, null)
                    }
                    val photo = RecordPhotoDraft(UUID.randomUUID().toString(), uri, metadata, placement = placement)
                    mutableState.update { it.copy(photos = it.photos + photo) }
                }
            } finally {
                mutableState.update { it.copy(importingPhotos = false, message = message) }
            }
        }
    }

    fun save() {
        val draft = mutableState.value
        if (draft.saving || draft.savedId != null || draft.importingPhotos || !draft.canEditLog || draft.recording || draft.recordingStarting) return
        val uid = container.authRepository.currentUserIdNow()
        if (uid == null || (editLogId != null && originalLog?.authorId != uid) ||
            pendingWrite?.let { it.authorId != uid } == true
        ) {
            mutableState.update { it.copy(message = R.string.walk_record_sign_in) }
            return
        }
        val route = draft.route.cutToFraction(draft.range)
        if (draft.title.isBlank() || (editLogId == null && route.distanceMeters <= 0)) return
        val original = originalLog
        val base = pendingWrite ?: buildLog(draft, route, uid, original)
        mutableState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            val uploaded = mutableListOf<LogPhoto>()
            try {
                val log = pendingWrite ?: base.copy(photos = draft.photos.map { photo ->
                    val stored = photo.existing ?: container.photoRepository.upload(photo.uri).getOrThrow().also(uploaded::add)
                    photo.withLabels(stored)
                })
                check(container.authRepository.currentUserIdNow() == uid)
                pendingWrite = log
                val savedId = if (original == null) {
                    container.logRepository.createLog(log).getOrThrow()
                } else {
                    container.logRepository.updateLog(log).getOrThrow()
                    log.id
                }
                pendingWrite = null
                mutableState.update { it.copy(saving = false, pendingRetry = false, savedId = savedId) }
                if (original == null) draft.recordingSessionId?.let(container.recordingRepository::clear)
                val kept = log.photos.map(LogPhoto::url).toSet()
                removeUploadedPhotos(original?.photos.orEmpty().filterNot { it.url in kept })
            } catch (e: CancellationException) {
                if (pendingWrite == null && mutableState.value.savedId == null) removeUploadedPhotos(uploaded)
                throw e
            } catch (e: Exception) {
                if (pendingWrite == null || e is PermissionDeniedException || e is NotFoundException) {
                    val originalUrls = original?.photos.orEmpty().map(LogPhoto::url).toSet()
                    val toRemove = pendingWrite?.photos?.filterNot { it.url in originalUrls } ?: uploaded
                    pendingWrite = null
                    removeUploadedPhotos(toRemove)
                }
                val message = when (e) {
                    is PhotoUnreadableException, is PhotoUploadException -> R.string.walk_record_photo_upload_failed
                    is PermissionDeniedException -> R.string.walk_record_permission_failed
                    is NetworkException -> R.string.walk_record_network
                    else -> R.string.walk_record_save_failed
                }
                mutableState.update { it.copy(saving = false, pendingRetry = pendingWrite != null, message = message) }
            }
        }
    }

    private fun buildLog(draft: RecordUiState, route: WalkRoute, uid: String, original: WalkLog?): WalkLog {
        val base = original ?: WalkLog(
            id = draft.recordingSessionId ?: logId,
            authorId = uid,
            title = draft.title.trim(),
            startedAt = checkNotNull(route.startMillis),
            endedAt = checkNotNull(route.endMillis),
            minutes = (route.recordedMillis / 60_000).toInt(),
            distanceKm = route.distanceMeters / 1000,
            place = draft.place.trim(),
            visibility = draft.visibility,
            route = route.toLogRoute(),
        )
        return base.copy(
            title = draft.title.trim(),
            text = draft.text.trim(),
            place = draft.place.trim(),
            visibility = draft.visibility,
            startedAt = route.startMillis ?: base.startedAt,
            endedAt = route.endMillis ?: base.endedAt,
            route = if (route.startMillis != null) route.toLogRoute() else base.route,
            minutes = if (route.startMillis != null) (route.recordedMillis / 60_000).toInt() else base.minutes,
            distanceKm = if (route.startMillis != null) route.distanceMeters / 1000 else base.distanceKm,
            selectedStartedAt = draft.selectedStartedAt ?: route.startMillis?.let(::hourFloor),
            selectedEndedAt = draft.selectedEndedAt ?: route.endMillis?.let(::hourCeiling),
        )
    }

    private suspend fun removeUploadedPhotos(photos: List<LogPhoto>) {
        if (photos.isNotEmpty()) withContext(NonCancellable) {
            photos.distinctBy(LogPhoto::url).forEach { container.photoRepository.delete(it) }
        }
    }

    private inline fun edit(update: (RecordUiState) -> RecordUiState) {
        mutableState.update { if (it.canEditDraft) update(it).copy(message = null) else it }
    }

    override fun onCleared() {
        val current = state.value
        if (current.savedId == null && (editLogId != null || current.recordingSessionId == container.recordingRepository.state.value.sessionId)) {
            container.walkLocalStore.draft(draftKey, current.toStoredDraft())
        }
        super.onCleared()
    }

    private fun RecordUiState.toStoredDraft() = WalkDraft(recordingSessionId, draftOwnerId,
        selectedStartedAt, selectedEndedAt, range.start, range.endInclusive, title, text, place, visibility,
        photos.map { photo -> DraftPhoto(photo.id, photo.uri.toString(), photo.withLabels(LogPhoto(photo.uri.toString(),
            photo.metadata.lat, photo.metadata.lng, photo.metadata.takenAt)), photo.existing != null) })

    private fun WalkDraft.applyTo(state: RecordUiState) = state.copy(selectedStartedAt = start, selectedEndedAt = end,
        range = rangeStart..rangeEnd, title = title, text = text, place = place, visibility = visibility,
        photos = photos.map { p -> RecordPhotoDraft(p.id, p.uri.toUri(), PhotoMetadata(p.photo.lat, p.photo.lng, p.photo.takenAt),
            p.photo.title.orEmpty(), p.photo.note.orEmpty(), p.photo.takeIf { p.uploaded },
            coordinates(p.photo.placedLat, p.photo.placedLng)?.let { pos -> p.photo.placedAt?.let { RoutePoint(pos, it) } }) })
}

internal fun hourFloor(time: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = time; set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis
internal fun hourCeiling(time: Long): Long = hourFloor(time).let { if (it == time) it else it + 3_600_000L }
