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
import com.example.walklog.data.model.toLogRoute
import com.example.walklog.data.model.toWalkRoute
import com.example.walklog.data.photo.PhotoMetadata
import com.example.walklog.data.photo.photoKey
import com.example.walklog.data.recording.DayRecording
import com.example.walklog.data.recording.RecordedPhoto
import com.example.walklog.data.recording.RecordingState
import com.example.walklog.data.recording.walkedRoute
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.placePhotos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

internal const val MAX_WALK_PHOTOS = 12

// 제목 · 설명 글자 수 한도 (record.js #rc-title maxlength 40, #rc-body maxlength 500)
internal const val MAX_LOG_TITLE = 40
internal const val MAX_LOG_TEXT = 500

/** 한도까지만 남긴다. 한도 자리에서 이모지 같은 두 칸 글자가 반으로 잘리면 그 글자를 통째로 뺀다. */
internal fun String.limitTo(max: Int): String {
    if (length <= max) return this
    val end = if (max > 0 && this[max - 1].isHighSurrogate()) max - 1 else max
    return substring(0, end)
}

/** 새 로그는 장소 칸이 없어서 걷기 시작한 곳의 동 이름을 넣고, 못 찾았으면 비운다. 로그 수정은 적은 장소를 그대로 쓴다. */
internal fun logPlace(editing: Boolean, typed: String, startDong: String?): String =
    if (editing) typed.trim() else startDong?.trim().orEmpty()

/** 로그 수정에서 바뀌었는지 견주는 값. 저장할 때처럼 앞뒤 공백은 뺀다. */
internal data class LogEdit(
    val title: String,
    val text: String,
    val place: String,
    val visibility: Visibility,
    val tags: List<String>,
    val photos: List<PhotoEdit>,
)

/** [url]이 null 이면 새로 넣은 사진이다. */
internal data class PhotoEdit(val url: String?, val title: String, val note: String)

internal data class RecordPhotoDraft(
    val id: String,
    val uri: Uri,
    val metadata: PhotoMetadata,
    val title: String = "",
    val note: String = "",
    val existing: LogPhoto? = null,
    val recorded: Boolean = false,
    /** ②에서 코스 위에 놓은 시각. 있으면 찍은 시각 · 위치 대신 이 시각의 코스 위 자리에 핀을 꽂는다. */
    val placedAt: Long? = null,
) {
    /** 화면에 보이는 사진 시각. 코스 위에 놓았으면 그 시각이다. */
    val timeMillis: Long? get() = placedAt ?: metadata.takenAt?.takeIf { it >= 0 }

    fun domainPhoto() = recordWalkPhoto(id, metadata, placedAt, title, note)

    fun withLabels(photo: LogPhoto, route: WalkRoute) = photo.placedOn(route, placedAt).copy(
        title = title.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
    )
}

/** 기록에 넣어 둔 사진을 ② · 기록 중 지도의 사진 칸으로. 두 화면이 같은 시각 · 위치 · 놓은 시각으로 핀을 꽂는다. */
internal fun RecordedPhoto.toDraft() = RecordPhotoDraft(
    "recorded:$uri", uri, PhotoMetadata(lat, lng, takenAt), recorded = true, placedAt = placedAt,
)

internal data class RecordUiState(
    /** 그날 기록 전체. ① 시간 고르기 뒤 지도에 그린다. */
    val dayRoute: WalkRoute = cleanGpsRoute(emptyList()),
    val walkedHours: Set<Int> = emptySet(),
    val hours: HourRange = EMPTY_DAY_HOURS,
    val emptyDay: Boolean = true,
    /** 로그에 올릴 길. 새 로그는 그날 기록을 [hours]로 자른 것이다. */
    val route: WalkRoute = cleanGpsRoute(emptyList()),
    val loading: Boolean = false,
    val canEditLog: Boolean = true,
    val signedIn: Boolean = false,
    val title: String = "",
    val text: String = "",
    val place: String = "",
    val visibility: Visibility = Visibility.PRIVATE,
    val tags: List<String> = emptyList(),
    val photos: List<RecordPhotoDraft> = emptyList(),
    /** 등록하는 날 0시. 사진 고르기가 그날 사진을 보여 줄 때 쓴다. */
    val dayStartMillis: Long? = null,
    val isYesterday: Boolean = false,
    val importingPhotos: Boolean = false,
    val saving: Boolean = false,
    val pendingRetry: Boolean = false,
    val savedId: String? = null,
    val message: Int? = null,
    /** 로그 수정에서 처음 읽어 온 값. 새 로그는 null. */
    val editBaseline: LogEdit? = null,
) {
    val canEditDraft: Boolean get() = canEditLog && !loading && !saving && !pendingRetry && savedId == null

    /** 로그 수정은 처음과 달라야 저장할 수 있다 (record.js editMount dirty). 새 로그는 늘 true. */
    val hasEdits: Boolean get() = editBaseline == null || logEdit() != editBaseline

    fun logEdit() = LogEdit(
        title.trim(), text.trim(), place.trim(), visibility, tags,
        photos.map { PhotoEdit(it.existing?.url, it.title.trim(), it.note.trim()) },
    )

    /** 고른 시간에 걸은 길이 없으면 ②로 넘어가지 않는다. */
    val canConfirmHours: Boolean get() = route.hasWalk()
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

/**
 * 등록할 날. 처음에는 [yesterday]에 따라 오늘 · 어제 중에서 고르고, 그 뒤로는 처음 고른 날([registeredDayStart])만 따른다.
 * 등록하는 동안 자정이 지나면 오늘이 어제가 되므로 이름으로 고르면 날이 바뀐다. 그 날이 없어졌으면(오래돼 지워짐) null 이다.
 */
internal fun RecordingState.dayToRegister(yesterday: Boolean, registeredDayStart: Long?): DayRecording? =
    if (registeredDayStart == null) {
        if (yesterday) this.yesterday else today
    } else {
        listOfNotNull(today, this.yesterday).find { it.dayStartMillis == registeredDayStart }
    }

private class DayToRegister(day: DayRecording, val yesterday: Boolean) {
    val dayStartMillis: Long = day.dayStartMillis
    val photos: List<RecordedPhoto> = day.photos
    val route: WalkRoute = day.walkedRoute()
    val bounds: List<Long> = hourBounds(day.dayStartMillis)
    val walkedHours: Set<Int> = walkedHours(route.segments.flatten().map { it.timestampMillis }, bounds)
}

/**
 * 로그 남기기(① 시간 고르기 → ② 사진 → ③ 글쓰기)와 로그 수정.
 * 새 로그는 [yesterday]에 따라 오늘 또는 어제의 직접 기록에서 고른 시간만 잘라 올린다. 기록 자체는 지우지 않는다.
 * 고른 날이 기록 보관 기간을 넘겨 지워져도 마지막으로 받은 길 · 사진을 들고 있어서 그대로 등록할 수 있다.
 */
internal class RecordViewModel(
    private val container: AppContainer,
    private val editLogId: String? = null,
    private val yesterday: Boolean = false,
) : ViewModel() {
    private val mutableState = MutableStateFlow(RecordUiState(loading = editLogId != null))
    val state = mutableState.asStateFlow()
    private val logId = editLogId ?: UUID.randomUUID().toString()
    private var originalLog: WalkLog? = null
    private var pendingWrite: WalkLog? = null
    private var choseVisibility = false
    private var pickedHours = false
    private var bounds: List<Long>? = null
    private var recordedPhotos: List<RecordedPhoto> = emptyList()
    private val removedRecordedPhotos = mutableSetOf<Uri>()
    private val recordingWrites = Mutex()
    private var startPlace: StartPlace? = null

    /** [at]의 동 이름 찾기. 만들자마자 찾기 시작한다. */
    private inner class StartPlace(val at: GeoPoint) {
        var name: String? = null
        var done = false
        val job = viewModelScope.launch {
            name = try {
                container.placeNameLookup.dongName(at.latitude, at.longitude)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            done = true
        }
    }

    init {
        if (editLogId == null) viewModelScope.launch {
            var registeredDayStart: Long? = null
            container.walkRecordingRepository.state
                .mapNotNull { recording ->
                    recording.dayToRegister(yesterday, registeredDayStart)?.let { day ->
                        registeredDayStart = day.dayStartMillis
                        day to (day.dayStartMillis == recording.yesterday?.dayStartMillis)
                    }
                }
                .distinctUntilChanged()
                .map { (day, isYesterday) -> DayToRegister(day, isYesterday) }
                .flowOn(Dispatchers.Default)
                .collect(::applyDay)
        }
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
            ).let { it.copy(editBaseline = it.logEdit()) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.update { it.copy(loading = false, canEditLog = false, message = R.string.walk_course_load_failed) }
        }
    }

    private fun applyDay(day: DayToRegister) {
        // 저장 중이거나 등록한 뒤에는 기록이 이어져도 화면의 길을 바꾸지 않는다
        if (!mutableState.value.canEditDraft) return
        bounds = day.bounds
        recordedPhotos = day.photos
        mutableState.update { draft ->
            val hours = if (pickedHours) draft.hours else defaultHours(day.walkedHours)
            draft.copy(
                dayRoute = day.route, walkedHours = day.walkedHours, emptyDay = day.route.distanceMeters <= 0.0, hours = hours,
                route = day.route.cutTo(hours),
                dayStartMillis = day.dayStartMillis, isYesterday = day.yesterday,
            )
        }
    }

    fun setStartHour(hour: Int) = pickHours { it.withStart(hour) }
    fun setEndHour(hour: Int) = pickHours { it.withEnd(hour) }

    private inline fun pickHours(change: (HourRange) -> HourRange) {
        pickedHours = true
        edit { draft ->
            val hours = change(draft.hours)
            draft.copy(hours = hours, route = draft.dayRoute.cutTo(hours))
        }
    }

    /** ① → ②. 기록 중에 넣어 둔 사진 중 고른 시간 안에 찍은(지도에서 코스 위에 놓았으면 놓은) 것을 사진 목록 앞에 채운다. 직접 추가한 사진은 그대로 둔다. */
    fun confirmHours(): Boolean {
        var confirmed = false
        mutableState.update { draft ->
            confirmed = draft.canConfirmHours
            if (confirmed && draft.canEditDraft) withRecordedPhotos(draft) else draft
        }
        if (confirmed) lookUpStartPlace(mutableState.value.route)
        return confirmed
    }

    /** 새 로그의 시작점 동 이름을 미리 찾아 둔다. 같은 시작점이면 다시 찾지 않고, 지난번에 못 찾았으면 다시 찾는다. */
    private fun lookUpStartPlace(route: WalkRoute): StartPlace? {
        if (editLogId != null) return null
        val start = route.segments.firstOrNull()?.firstOrNull()?.position ?: return null
        val current = startPlace
        if (current != null && current.at == start && !(current.done && current.name == null)) return current
        return StartPlace(start).also { startPlace = it }
    }

    private suspend fun startPlaceName(route: WalkRoute): String? {
        val lookup = lookUpStartPlace(route) ?: return null
        withTimeoutOrNull(SAVE_PLACE_WAIT_MS) { lookup.job.join() }
        return lookup.name
    }

    private fun withRecordedPhotos(draft: RecordUiState): RecordUiState {
        val dayBounds = bounds
        // 기록 중 지도에서 코스 위에 놓은 사진은 그 자리를 ②에서 놓은 것처럼 이어 받는다
        val inHours = if (dayBounds == null) emptyList() else recordedInHours(
            recordedPhotos.filter { it.uri !in removedRecordedPhotos },
            dayBounds[draft.hours.start], dayBounds[draft.hours.end], RecordedPhoto::takenAt, RecordedPhoto::placedAt,
        ).map { photo ->
            val recorded = photo.toDraft()
            draft.photos.find { it.id == recorded.id } ?: recorded
        }
        // 핀을 꽂을 수 없는 사진은 ②에 넣지 않는다(빈 칸으로 12장 한도를 먹지 않게). 기록에서는 지우지 않아서 시간을 다시 고르면 들어올 수 있다.
        // 코스 위에 놓은 사진은 고른 시간 밖이 돼도 흐리게 남긴다
        val pinned = logPhotos(inHours, placePhotos(draft.route, inHours.map(RecordPhotoDraft::domainPhoto)), editing = false)
            .mapTo(HashSet(), RecordPhotoDraft::id)
        val chosen = stepTwoPhotos(inHours, draft.photos, pinned) {
            StepTwoSlot(it.id, it.uri.photoKey(), it.recorded, it.placedAt != null, it.timeMillis)
        }
        return draft.copy(
            photos = chosen.photos,
            message = if (chosen.overflow) R.string.walk_record_photo_limit else null,
        )
    }

    /** 아직 넣지 않은 사진만. 사진 선택 창 주소와 사진첩 주소가 달라도 같은 사진이면 뺀다. */
    private fun RecordUiState.newPhotoUris(uris: List<Uri>): List<Uri> {
        val existing = photos.mapTo(HashSet()) { it.uri.photoKey() }
        return uris.distinctBy { it.photoKey() }.filterNot { it.photoKey() in existing }
    }

    private fun WalkRoute.cutTo(hours: HourRange): WalkRoute {
        val dayBounds = bounds ?: return this
        return cutToHours(hours, dayBounds)
    }

    fun setTitle(value: String) = edit { it.copy(title = value.limitTo(MAX_LOG_TITLE)) }
    fun setText(value: String) = edit { it.copy(text = value.limitTo(MAX_LOG_TEXT)) }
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

    fun removePhoto(id: String) = edit { draft ->
        // ②에서 놓아 기록에도 붙인 사진도 기록 사진으로 돌아오지 않게 함께 적어 둔다
        draft.photos.find { it.id == id }?.let { removedRecordedPhotos += it.uri }
        draft.copy(photos = draft.photos.filterNot { it.id == id })
    }

    /**
     * ② 위치 정하기에서 고른 사진을 [placedAt] 시각의 코스 위 자리에 넣는다. 자리를 정했으니 사진 속 시각 · 위치는 읽지 않는다.
     * 실제로 넣은 사진 id 를 돌려준다(12장을 넘으면 앞에서부터 남는 칸만큼).
     */
    fun addPlacedPhotos(uris: List<Uri>, placedAt: Long): List<String> {
        val draft = mutableState.value
        if (!draft.canEditDraft || draft.importingPhotos) return emptyList()
        val candidates = draft.newPhotoUris(uris)
        val added = candidates.take((MAX_WALK_PHOTOS - draft.photos.size).coerceAtLeast(0)).map { uri ->
            RecordPhotoDraft(UUID.randomUUID().toString(), uri, PhotoMetadata(null, null, null), placedAt = placedAt)
        }
        if (added.isEmpty() && candidates.isEmpty()) return emptyList()
        mutableState.update {
            it.copy(
                photos = (it.photos + added).byTime(),
                message = if (candidates.size > added.size) R.string.walk_record_photo_limit else null,
            )
        }
        writePlacement(added.map(RecordPhotoDraft::uri), placedAt, attach = true)
        return added.map(RecordPhotoDraft::id)
    }

    /** ②에서 핀을 끌어 놓은 시각으로 그 핀의 사진들을 옮긴다. */
    fun movePhotos(ids: Collection<String>, placedAt: Long) {
        val draft = mutableState.value
        if (!draft.canEditDraft) return
        val moved = draft.photos.filter { it.id in ids }
        edit { it.copy(photos = it.photos.map { photo -> if (photo.id in ids) photo.copy(placedAt = placedAt) else photo }.byTime()) }
        val (recorded, placed) = moved.partition(RecordPhotoDraft::recorded)
        writePlacement(recorded.map(RecordPhotoDraft::uri), placedAt, attach = false)
        writePlacement(placed.map(RecordPhotoDraft::uri), placedAt, attach = true)
    }

    /**
     * 새 로그 ②에서 놓은 자리를 그날 기록에도 적어 기록 중 지도와 다음 ②에서 같은 자리에 보이게 한다. 로그 수정은 기록을 건드리지 않는다.
     * ②에서 사진을 빼는 것은 기록에 적지 않는다(기록에서 지우지 않는다).
     */
    private fun writePlacement(uris: List<Uri>, placedAt: Long, attach: Boolean) {
        val day = mutableState.value.dayStartMillis
        if (editLogId != null || day == null || uris.isEmpty()) return
        viewModelScope.launch {
            // ②를 바로 나가도 쓰던 것은 끝내고, 빠르게 여러 번 옮겨도 마지막 자리가 남게 차례로 쓴다
            withContext(NonCancellable) {
                recordingWrites.withLock { container.walkRecordingRepository.placePhotos(day, uris, placedAt, attach) }
            }
        }
    }

    fun addPhotos(uris: List<Uri>) {
        val draft = mutableState.value
        if (!draft.canEditDraft || draft.importingPhotos) return
        val candidates = draft.newPhotoUris(uris)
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
        val route = draft.route
        if (draft.title.isBlank() || (editLogId == null && route.distanceMeters <= 0)) return
        if (pendingWrite == null && !draft.hasEdits) return
        val original = originalLog
        val base = pendingWrite ?: buildRecordLog(logId, draft, route, uid, original)
        mutableState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            val uploaded = mutableListOf<LogPhoto>()
            try {
                val log = pendingWrite ?: base.copy(photos = logPhotos(draft.photos, draft.placement(), editLogId != null).map { photo ->
                    val stored = photo.existing ?: container.photoRepository.upload(photo.uri).getOrThrow().also(uploaded::add)
                    photo.withLabels(stored, route)
                }).let { if (original == null) it.copy(place = logPlace(editing = false, draft.place, startPlaceName(route))) else it }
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

    private companion object {
        // ②에서 미리 찾기 시작해서 보통은 이미 끝나 있다. 못 찾으면 장소 없이 저장하므로 오래 붙잡지 않는다
        const val SAVE_PLACE_WAIT_MS = 5_000L
    }
}
