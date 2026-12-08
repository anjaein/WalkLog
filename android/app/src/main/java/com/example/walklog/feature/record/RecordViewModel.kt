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
import com.example.walklog.data.PhotoUnreadableException
import com.example.walklog.data.PhotoUploadException
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.coordinates
import com.example.walklog.data.model.toGpsPoint
import com.example.walklog.data.model.toLogRoute
import com.example.walklog.data.model.toWalkRoute
import com.example.walklog.data.photo.PhotoMetadata
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

internal const val MAX_WALK_PHOTOS = 12

internal data class RecordPhotoDraft(
    val id: String,
    val uri: Uri,
    val metadata: PhotoMetadata,
    val title: String = "",
    val note: String = "",
    val existing: LogPhoto? = null,
) {
    fun domainPhoto() = WalkPhoto(
        id, metadata.takenAt?.takeIf { it >= 0 }, coordinates(metadata.lat, metadata.lng), title, note,
    )

    fun withLabels(photo: LogPhoto) = photo.copy(
        title = title.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
    )
}

internal data class RecordUiState(
    val route: WalkRoute = cleanGpsRoute(emptyList()),
    val range: ClosedFloatingPointRange<Float> = 0f..1f,
    val recording: Boolean = false,
    val loading: Boolean = false,
    val canEditLog: Boolean = true,
    val signedIn: Boolean = false,
    val title: String = "",
    val text: String = "",
    val place: String = "",
    val visibility: Visibility = Visibility.PRIVATE,
    val tags: List<String> = emptyList(),
    val photos: List<RecordPhotoDraft> = emptyList(),
    val importingPhotos: Boolean = false,
    val saving: Boolean = false,
    val pendingRetry: Boolean = false,
    val savedId: String? = null,
    val message: Int? = null,
) {
    val canEditDraft: Boolean get() = canEditLog && !loading && !saving && !pendingRetry && savedId == null
}

/** 고른 태그를 다시 누르면 빠지고, 아니면 뒤에 붙는다. 칩 목록에 없는 기존 태그는 건드리지 않는다. */
internal fun toggledTags(tags: List<String>, tag: String): List<String> =
    if (tag in tags) tags.filterNot { it == tag } else tags + tag

internal fun buildRecordLog(id: String, draft: RecordUiState, route: WalkRoute, uid: String, original: WalkLog?): WalkLog {
    val base = original ?: WalkLog(
        id = id,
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
        tags = draft.tags,
    )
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
    private val fixes = mutableListOf<RoutePoint>()
    private val logId = editLogId ?: UUID.randomUUID().toString()
    private var collection: Job? = null
    private var originalLog: WalkLog? = null
    private var pendingWrite: WalkLog? = null
    private var choseVisibility = false
    private var recordingStartedAt = 0L

    init {
        viewModelScope.launch {
            container.authRepository.currentUserId.collectLatest { uid ->
                mutableState.update { it.copy(signedIn = uid != null) }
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
                tags = log.tags,
                photos = log.photos.mapIndexed { index, photo ->
                    RecordPhotoDraft(
                        index.toString(), photo.url.toUri(), PhotoMetadata(photo.lat, photo.lng, photo.takenAt),
                        photo.title.orEmpty(), photo.note.orEmpty(), photo,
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
        if (collection?.isActive == true || pendingWrite != null) return
        val completedSegments = mutableState.value.route.segments
        fixes.clear()
        recordingStartedAt = System.currentTimeMillis()
        mutableState.update { it.copy(recording = true, message = null) }
        collection = viewModelScope.launch {
            try {
                container.locationRepository.locationUpdates().collect { fix ->
                    val point = fix.toGpsPoint()?.takeIf { it.timestampMillis >= recordingStartedAt } ?: return@collect
                    fixes.add(point)
                    val route = WalkRoute(completedSegments + cleanGpsRoute(fixes).segments)
                    mutableState.update { it.copy(route = route, range = 0f..1f) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(recording = false, message = R.string.walk_location_unavailable) }
            }
        }
    }

    fun stopRecording() {
        collection?.cancel()
        collection = null
        if (mutableState.value.recording) mutableState.update { it.copy(recording = false) }
    }

    fun locationDenied() {
        mutableState.update { it.copy(message = R.string.walk_precise_location_permission) }
    }

    fun setRange(range: ClosedFloatingPointRange<Float>) = edit { it.copy(range = range) }
    fun setTitle(value: String) = edit { it.copy(title = value) }
    fun setText(value: String) = edit { it.copy(text = value) }
    fun setPlace(value: String) = edit { it.copy(place = value) }

    fun toggleTag(tag: String) = edit { it.copy(tags = toggledTags(it.tags, tag)) }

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

    fun addPhotos(uris: List<Uri>) {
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
                    val metadata = try {
                        container.photoProcessor.metadata(uri)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = R.string.walk_record_photo_metadata
                        PhotoMetadata(null, null, null)
                    }
                    val photo = RecordPhotoDraft(UUID.randomUUID().toString(), uri, metadata)
                    mutableState.update { it.copy(photos = it.photos + photo) }
                }
            } finally {
                mutableState.update { it.copy(importingPhotos = false, message = message) }
            }
        }
    }

    fun save() {
        val draft = mutableState.value
        if (draft.saving || draft.savedId != null || draft.importingPhotos || !draft.canEditLog) return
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
        val base = pendingWrite ?: buildRecordLog(logId, draft, route, uid, original)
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

    private suspend fun removeUploadedPhotos(photos: List<LogPhoto>) {
        if (photos.isNotEmpty()) withContext(NonCancellable) {
            photos.distinctBy(LogPhoto::url).forEach { container.photoRepository.delete(it) }
        }
    }

    private inline fun edit(update: (RecordUiState) -> RecordUiState) {
        mutableState.update { if (it.canEditDraft) update(it).copy(message = null) else it }
    }
}
