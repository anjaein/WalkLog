package com.example.walklog.data.recording

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.walklog.data.location.LocationRepository
import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.photo.PhotoProcessor
import com.example.walklog.data.photo.photoKey
import com.example.walklog.data.suspendRunCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 기록 파일 · 위치 수집 · 사진 목록을 한 줄로 세운 작업([serial])에서만 고친다. 그래서 아래 var 들에는 잠금이 없다.
 * [start] · [stop]은 버튼에서 바로 불리므로 [recordingRequested]만 그 자리에서 바꾸고, 나머지는 [serial]에 맡긴다.
 */
class AndroidWalkRecordingRepository internal constructor(
    context: Context,
    private val locationRepository: LocationRepository,
    private val photoProcessor: PhotoProcessor,
    private val placeNames: PlaceNameLookup,
    private val clock: () -> Long,
) : WalkRecordingRepository {

    constructor(context: Context, locationRepository: LocationRepository, photoProcessor: PhotoProcessor) :
        this(context, locationRepository, photoProcessor, GeocoderPlaceNameLookup(context), System::currentTimeMillis)

    private val appContext = context.applicationContext
    private val storage = RecordingStorage(File(appContext.filesDir, STORAGE_DIR))
    private val notifications = RecordingNotifications(appContext)
    private val serial = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + serial)

    private val mutableState = MutableStateFlow(RecordingState())
    override val state: StateFlow<RecordingState> = mutableState.asStateFlow()
    private val recordingRequested = AtomicBoolean(false)

    private var todayKey: String? = null
    private var yesterdayKey: String? = null
    private var today = LoadedDay(0L, emptyList(), emptyList())
    private var yesterday = LoadedDay(0L, emptyList(), emptyList())
    private var session: Session? = null
    private var placeName: String? = null

    // 사진을 읽는 동안에는 serial 을 놓으므로, 그 사이 [stopAndClear]가 지웠는지 이 수로 알아챈다
    private var clearCount = 0

    // 앞 계정 기록을 다 지우지 못한 동안에는 기록을 빈 것으로 보이고, 남은 폴더에 새 점 · 사진을 쓰지 않는다
    private var clearPending = false

    private class Session(val dayKey: String, val rules: RecordingSegment, val appender: PointAppender) {
        var collection: Job? = null
        var placeLookup: Job? = null
        var lastLookupAt: Long? = null
        var lastLookupPoint: RoutePoint? = null
    }

    private class LoadedDay(val dayStartMillis: Long, val points: List<RoutePoint>, val photos: List<StoredPhoto>) {
        val summary: RecordedDaySummary? = summarizeRecordedDay(points)
    }

    init {
        scope.launch {
            reloadDays()
            watchDayChange()
        }
    }

    override fun start(): Boolean {
        if (!hasLocationPermission()) return false
        if (!recordingRequested.compareAndSet(false, true)) return true
        mutableState.update { it.copy(recording = true) }
        try {
            ContextCompat.startForegroundService(appContext, WalkRecordingService.startIntent(appContext))
        } catch (e: IllegalStateException) {
            // API 31+ 에서 앱이 백그라운드일 때 부르면 ForegroundServiceStartNotAllowedException(IllegalStateException)
            recordingRequested.set(false)
            mutableState.update { it.copy(recording = false) }
            return false
        }
        scope.launch { beginSession() }
        return true
    }

    override fun stop(discardIfNoWalk: Boolean) {
        // 이미 멈춘 뒤 다시 불린 것이면(버튼 두 번 등) 그날을 지우지 않는다
        val wasRecording = recordingRequested.getAndSet(false)
        mutableState.update { it.copy(recording = false, placeName = null) }
        scope.launch { endSession(discardIfNoWalk = discardIfNoWalk && wasRecording) }
    }

    override fun stopAndClear() {
        recordingRequested.set(false)
        mutableState.value = RecordingState()
        // 지우기는 serial 에서 뒤에 하므로, 그 전에 앱이 죽어도 다음에 켤 때 지우도록 부른 스레드(메인)에서 바로 표시 파일 하나를 남긴다
        try {
            storage.markClearPending()
        } catch (e: IOException) {
            // 표시를 못 남겨도 아래 지우기는 한다
        }
        scope.launch { clearAll() }
    }

    override suspend fun addPhotos(uris: List<Uri>, placedAt: Long?): Result<Int> = suspendRunCatching {
        val (known, clearsBefore) = withContext(serial) {
            ensureCurrentDay()
            if (clearPending) throw IOException("Previous recording is not cleared yet")
            today.photos.map(StoredPhoto::uri).toSet() to clearCount
        }
        val requested = uris.map(Uri::toString).distinct().filter { it !in known }
        val (read, unreadable) = readPhotos(requested, placedAt)
        withContext(serial) {
            ensureCurrentDay()
            if (clearCount != clearsBefore) {
                releaseUnused(unreadable + read.map(StoredPhoto::uri))
                return@withContext
            }
            // 권한은 주소마다 하나라서, 어제 기록이 같은 사진을 쓰고 있으면 놓지 않는다
            val inUse = (today.photos + yesterday.photos).map(StoredPhoto::uri).toSet()
            val otherDay = placedAt != null && dayStartOf(placedAt) != today.dayStartMillis
            (if (otherDay) unreadable + read.map(StoredPhoto::uri) else unreadable)
                .filter { it !in inUse }.forEach { releaseReadPermission(it.toUri()) }
            val fresh = if (otherDay) emptyList() else read.filter { photo -> today.photos.none { it.uri == photo.uri } }
            if (fresh.isNotEmpty()) {
                val key = checkNotNull(todayKey)
                val photos = today.photos + fresh
                try {
                    storage.writePhotos(key, photos)
                } catch (e: Exception) {
                    val kept = (today.photos + yesterday.photos).map(StoredPhoto::uri).toSet()
                    fresh.filter { it.uri !in kept }.forEach { releaseReadPermission(it.uri.toUri()) }
                    throw e
                }
                today = LoadedDay(today.dayStartMillis, today.points, photos)
                publish()
            }
        }
        requested.size - read.size
    }

    override suspend fun placePhotos(dayStartMillis: Long, uris: List<Uri>, placedAt: Long, attach: Boolean): Result<Unit> = suspendRunCatching {
        if (dayStartOf(placedAt) != dayStartMillis) return@suspendRunCatching
        val requested = uris.map(Uri::toString).distinctBy(::photoKey)
        val (missing, clearsBefore) = withContext(serial) {
            ensureCurrentDay()
            val known = recordedDay(dayStartMillis)?.second?.photos?.mapTo(HashSet()) { photoKey(it.uri) } ?: return@withContext null
            requested.filter { photoKey(it) !in known } to clearCount
        } ?: return@suspendRunCatching
        val (read, unreadable) = if (attach) readPhotos(missing, placedAt) else emptyList<StoredPhoto>() to emptyList()
        withContext(serial) {
            ensureCurrentDay()
            val target = recordedDay(dayStartMillis)?.takeIf { clearCount == clearsBefore }
            try {
                if (target != null) {
                    val (key, day) = target
                    val photos = day.photos.withPlacedAt(requested, placedAt, read)
                    if (photos != day.photos) writeDayPhotos(key, photos)
                }
            } finally {
                releaseUnused(unreadable + read.map(StoredPhoto::uri))
            }
        }
    }

    override suspend fun removePhoto(uri: Uri): Result<Unit> = suspendRunCatching {
        val uriText = uri.toString()
        withContext(serial) {
            ensureCurrentDay()
            val todayKey = checkNotNull(todayKey)
            if (today.photos.any { it.uri == uriText }) {
                val photos = today.photos.filterNot { it.uri == uriText }
                storage.writePhotos(todayKey, photos)
                today = LoadedDay(today.dayStartMillis, today.points, photos)
            }
            if (yesterday.photos.any { it.uri == uriText }) {
                val photos = yesterday.photos.filterNot { it.uri == uriText }
                storage.writePhotos(checkNotNull(yesterdayKey), photos)
                yesterday = LoadedDay(yesterday.dayStartMillis, yesterday.points, photos)
            }
            publish()
        }
        releaseReadPermission(uri)
    }

    /** 사진을 읽어 기록에 넣을 줄로 만든다. 앱이 꺼져도 읽게 계속 읽기 권한을 먼저 받는다. 못 읽은 주소는 따로 돌려준다. */
    private suspend fun readPhotos(uriTexts: List<String>, placedAt: Long?): Pair<List<StoredPhoto>, List<String>> {
        val unreadable = mutableListOf<String>()
        val read = uriTexts.mapNotNull { uriText ->
            val uri = uriText.toUri()
            takeReadPermission(uri)
            try {
                val metadata = photoProcessor.metadata(uri)
                StoredPhoto(uriText, metadata.takenAt, metadata.lat, metadata.lng, placedAt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                unreadable += uriText
                null
            }
        }
        return read to unreadable
    }

    /** [dayStartMillis]가 오늘 · 어제 중 하나이고 그날 점이나 사진이 남아 있으면 그날 열쇠와 기록. */
    private fun recordedDay(dayStartMillis: Long): Pair<String, LoadedDay>? {
        val found = when (dayStartMillis) {
            today.dayStartMillis -> todayKey?.let { it to today }
            yesterday.dayStartMillis -> yesterdayKey?.let { it to yesterday }
            else -> null
        }
        return found?.takeIf { (_, day) -> day.points.isNotEmpty() || day.photos.isNotEmpty() }
    }

    private fun writeDayPhotos(key: String, photos: List<StoredPhoto>) {
        storage.writePhotos(key, photos)
        if (key == todayKey) {
            today = LoadedDay(today.dayStartMillis, today.points, photos)
        } else {
            yesterday = LoadedDay(yesterday.dayStartMillis, yesterday.points, photos)
        }
        publish()
    }

    // 권한은 주소마다 하나라서, 오늘 · 어제 기록이 쓰고 있는 주소는 놓지 않는다
    private fun releaseUnused(uriTexts: List<String>) {
        val inUse = (today.photos + yesterday.photos).mapTo(HashSet(), StoredPhoto::uri)
        uriTexts.distinct().filter { it !in inUse }.forEach { releaseReadPermission(it.toUri()) }
    }

    private fun beginSession() {
        if (!recordingRequested.get() || session != null) return
        // 시작할 때마다 날짜를 다시 보고 오래된 날을 지운다
        reloadDays()
        if (clearPending) {
            failSession()
            return
        }
        val key = checkNotNull(todayKey)
        val appender = try {
            storage.openPointAppender(key)
        } catch (e: IOException) {
            failSession()
            return
        }
        // reloadDays 뒤에 자정이 지났어도 조각은 key 날의 자정에 끝나야 새 날 점이 어제 파일에 붙지 않는다
        val dayEnd = nextDayStartAfter(checkNotNull(dayStartOfKey(key)))
        val started = Session(key, startSegment(minOf(clock(), dayEnd - 1), today.points), appender)
        session = started
        started.collection = scope.launch {
            try {
                locationRepository.locationUpdates().collect { onFix(started, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 위치 권한이 꺼졌거나 위치를 못 받음. 받은 점까지는 이미 저장돼 있다
                if (session === started) failSession()
            }
        }
        publish()
    }

    private fun onFix(current: Session, fix: RoutePoint) {
        if (session !== current) return
        val point = when (val decision = current.rules.decide(fix, clock())) {
            FixDecision.End -> {
                failSession(midnight = true)
                return
            }
            FixDecision.Skip -> return
            is FixDecision.Keep -> decision.point
        }
        try {
            current.appender.append(point)
        } catch (e: IOException) {
            // 저장 공간이 꽉 찼을 때 등. 더 받아도 남길 수 없으니 여기서 끝낸다
            failSession()
            return
        }
        today = LoadedDay(today.dayStartMillis, today.points + point, today.photos)
        publish()
        notifications.update(today.summary)
        refreshPlaceName(current, point)
    }

    private fun refreshPlaceName(current: Session, point: RoutePoint) {
        if (current.placeLookup?.isActive == true) return
        val moved = current.lastLookupPoint?.let { distanceMeters(it, point) }
        if (!shouldRefreshPlaceName(current.lastLookupAt, clock(), moved)) return
        current.lastLookupAt = clock()
        current.lastLookupPoint = point
        current.placeLookup = scope.launch {
            val name = try {
                placeNames.dongName(point.lat, point.lng)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (session === current) {
                placeName = name
                publish()
            }
        }
    }

    /**
     * 기록을 끝낸다. 버튼 말고도 자정 · 위치 실패 · 저장 실패로 끝날 때 쓴다.
     * 자정이면 버튼으로 멈출 때처럼 0m 인 그날을 지우고, 실패로 끝날 때는 지우지 않는다(사용자가 멈춘 것이 아니라서 다시 시작하면 이어 붙는다).
     */
    private fun failSession(midnight: Boolean = false) {
        recordingRequested.set(false)
        endSession(discardIfNoWalk = midnight)
    }

    private fun endSession(discardIfNoWalk: Boolean = false) {
        val ended = session ?: run {
            // 버튼을 눌렀지만 조각이 아직 열리기 전이면 오늘이 그날이다
            if (discardIfNoWalk) todayKey?.let(::discardDayWithoutWalk)
            publish()
            return
        }
        session = null
        ended.collection?.cancel()
        ended.placeLookup?.cancel()
        try {
            ended.appender.close()
        } catch (e: IOException) {
            // 점은 쓸 때마다 바로 써 두어서 닫다가 실패해도 잃는 것이 없다
        }
        if (discardIfNoWalk) discardDayWithoutWalk(ended.dayKey)
        placeName = null
        publish()
        notifications.cancel()
    }

    private fun clearAll() {
        wipeDays()
        reloadDays()
    }

    private fun wipeDays() {
        val photos = today.photos + yesterday.photos
        today = LoadedDay(today.dayStartMillis, emptyList(), emptyList())
        yesterday = LoadedDay(yesterday.dayStartMillis, emptyList(), emptyList())
        clearCount++
        // 세션을 먼저 끝내 위치 수집과 점 쓰기를 멈춘 뒤 지운다. 둘 다 serial 에서만 돌아서 지운 폴더에 늦게 온 점이 다시 쓰이지 않는다.
        // recordingRequested 는 stopAndClear 가 이미 내렸다. 여기서 또 내리면 그 뒤 새 계정이 누른 시작이 지워진다
        endSession()
        (photos + storage.deleteAllDays()).map(StoredPhoto::uri).distinct().forEach { releaseReadPermission(it.toUri()) }
    }

    private suspend fun watchDayChange(): Nothing {
        while (true) {
            val now = clock()
            session?.let { if (now >= it.rules.endsAt) failSession(midnight = true) }
            if (dayKeyOf(now) != todayKey) reloadDays()
            // 잠든 동안 멈추는 시계로 기다리므로, 한 번에 길게 기다리지 않고 1분마다 벽시계를 다시 본다
            delay((nextDayStartAfter(now) - now).coerceIn(MIN_DAY_CHECK_MS, MAX_DAY_CHECK_MS))
        }
    }

    private fun ensureCurrentDay() {
        if (clearPending || todayKey == null || dayKeyOf(clock()) != todayKey) reloadDays()
    }

    private fun reloadDays() {
        val now = clock()
        val key = dayKeyOf(now)
        val previousKey = previousDayKeyOf(now)
        // 기록은 자정에 끝난다. 시계를 바꿔 날짜가 넘어간 경우에도 지난 날 파일에 이어 쓰지 않게 여기서 끊는다
        session?.let { if (it.dayKey != key) failSession(midnight = true) }
        // 로그아웃 뒤 지우기를 마치기 전에 앱이 죽었거나 일부를 못 지웠으면 다시 지운다. 그래도 남으면 loadDay 가 읽지 않는다
        if (storage.isClearPending()) wipeDays()
        clearPending = storage.isClearPending()
        today = loadDay(key, now)
        yesterday = loadDay(previousKey, now)
        todayKey = key
        yesterdayKey = previousKey
        val kept = (today.photos + yesterday.photos).map(StoredPhoto::uri).toSet()
        // 기기는 앱마다 계속 읽기 권한 수에 한도(512개)가 있어서, 지운 날의 사진 권한은 놓아 준다
        storage.deleteDaysBefore(previousKey).map(StoredPhoto::uri).filter { it !in kept }.distinct()
            .forEach { releaseReadPermission(it.toUri()) }
        publish()
    }

    /**
     * [dayKey] 날(오늘 · 어제)을 조각 모두 걸러도 걸은 길이 없으면 그날 점 · 사진 목록 파일을 지운다.
     * 사진은 갤러리 주소만 적어 두므로 원본은 그대로 두고, 다른 날이 쓰지 않는 사진의 읽기 권한만 놓아 준다.
     */
    private fun discardDayWithoutWalk(dayKey: String) {
        val day = when (dayKey) {
            todayKey -> today
            yesterdayKey -> yesterday
            else -> return
        }
        if (day.summary != null || (day.points.isEmpty() && day.photos.isEmpty())) return
        // stopAndClear 가 표시만 남기고 clearAll 이 아직 serial 에 줄 서 있으면, 메모리의 앞 계정 기록을 보고 지우거나 파일에서 다시 읽지 않는다. 곧 모두 지워진다
        if (clearPending || storage.isClearPending()) return
        val removed = storage.deleteDay(dayKey)
        // 지우다 일부만 남았을 수 있어 파일에서 다시 읽는다
        val reloaded = loadDay(dayKey, clock())
        if (dayKey == todayKey) today = reloaded else yesterday = reloaded
        releaseUnused((removed + day.photos).map(StoredPhoto::uri))
    }

    private fun loadDay(key: String, now: Long): LoadedDay {
        val dayStart = dayStartOfKey(key) ?: dayStartOf(now)
        if (clearPending) return LoadedDay(dayStart, emptyList(), emptyList())
        val stored = try {
            storage.read(key)
        } catch (e: IOException) {
            return LoadedDay(dayStart, emptyList(), emptyList())
        }
        val (readable, gone) = stored.photos.partition { canOpen(it.uri.toUri()) }
        // 못 여는 사진은 목록에서 빠지므로 읽기 권한도 놓아 준다(앱마다 권한 수 한도가 있다)
        gone.map(StoredPhoto::uri).distinct().forEach { releaseReadPermission(it.toUri()) }
        return LoadedDay(dayStart, stored.points, readable)
    }

    private fun publish() {
        val todayRecording = today.toDayRecording()
        val yesterdayRecording = yesterday.toDayRecording()
        val name = placeName
        // stop() 이 다른 스레드에서 recording 을 먼저 내릴 수 있다. update 는 그 사이 바뀌면 다시 계산해서 recording 을 되살리지 않는다
        mutableState.update {
            RecordingState(
                recording = recordingRequested.get(),
                today = todayRecording,
                yesterday = yesterdayRecording,
                placeName = name.takeIf { recordingRequested.get() },
            )
        }
    }

    private fun LoadedDay.toDayRecording(): DayRecording? {
        if (points.isEmpty() && photos.isEmpty()) return null
        return DayRecording(
            dayStartMillis = dayStartMillis,
            points = points,
            photos = photos.map { photo -> RecordedPhoto(photo.uri.toUri(), photo.takenAt, photo.lat, photo.lng, photo.placedAt) },
            hasWalk = summary != null,
        )
    }

    private fun hasLocationPermission(): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
        }

    private fun canOpen(uri: Uri): Boolean = try {
        appContext.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: true
    } catch (e: FileNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    } catch (e: Exception) {
        // 부팅 직후 미디어 저장소가 덜 뜬 경우처럼 잠깐 못 여는 것일 수 있어 목록과 권한을 그대로 둔다
        true
    }

    // 사진 고르기 창이 준 주소만 계속 읽기 권한을 받을 수 있다. 못 받는 주소는 앱이 켜져 있는 동안만 읽힌다
    private fun takeReadPermission(uri: Uri) {
        try {
            appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // 위 설명대로 넘어간다
        }
    }

    private fun releaseReadPermission(uri: Uri) {
        try {
            appContext.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // 처음부터 계속 읽기 권한을 못 받은 주소
        }
    }

    private fun distanceMeters(from: RoutePoint, to: RoutePoint): Double {
        val result = FloatArray(1)
        Location.distanceBetween(from.lat, from.lng, to.lat, to.lng, result)
        return result[0].toDouble()
    }

    private companion object {
        const val STORAGE_DIR = "recording"
        const val MIN_DAY_CHECK_MS = 1_000L
        const val MAX_DAY_CHECK_MS = 60_000L
    }
}
