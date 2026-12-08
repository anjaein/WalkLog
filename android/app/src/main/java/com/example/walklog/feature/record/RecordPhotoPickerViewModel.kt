package com.example.walklog.feature.record

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.photo.GalleryAccess
import com.example.walklog.data.photo.GalleryPhoto
import com.example.walklog.data.photo.GalleryRepository
import com.example.walklog.data.photo.photoKey
import com.example.walklog.data.recording.nextDayStartAfter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.TimeZone
import kotlin.math.abs

/** 놓은 시각 앞뒤로 이만큼 안에 찍은 사진을 '이 시각 즈음'에 모은다 (프로토타입 ±10분). */
internal const val NEAR_PHOTO_WINDOW_MILLIS = 10 * 60_000L

/** [near]는 놓은 시각 즈음, [day]는 그날 나머지. 둘 다 찍은 순서다. */
internal data class PhotoSections<T>(val near: List<T>, val day: List<T>)

internal fun <T> splitAroundTime(items: List<T>, aroundMillis: Long, takenAt: (T) -> Long): PhotoSections<T> {
    val (near, day) = items.sortedBy(takenAt).partition { abs(takenAt(it) - aroundMillis) <= NEAR_PHOTO_WINDOW_MILLIS }
    return PhotoSections(near, day)
}

/** 그날 0시부터 다음 날 0시 전까지. 서머타임이 있는 날도 기기 시간대의 하루 그대로다. */
internal fun photoDayRange(dayStartMillis: Long, zone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> =
    dayStartMillis to nextDayStartAfter(dayStartMillis, zone)

/** 누른 차례대로 고른다. 이미 고른 것을 다시 누르면 빼고, 뒤 번호가 하나씩 당겨진다. [limit]장을 넘게는 고르지 않는다. */
internal fun <T> List<T>.toggled(item: T, limit: Int = Int.MAX_VALUE): List<T> = when {
    item in this -> this - item
    size >= limit -> this
    else -> this + item
}

internal data class RecordPhotoPickerUiState(
    val loading: Boolean = true,
    val near: List<GalleryPhoto> = emptyList(),
    val day: List<GalleryPhoto> = emptyList(),
    val selected: List<Uri> = emptyList(),
)

internal class RecordPhotoPickerViewModel(private val gallery: GalleryRepository) : ViewModel() {
    private val _state = MutableStateFlow(RecordPhotoPickerUiState())
    val state: StateFlow<RecordPhotoPickerUiState> = _state.asStateFlow()

    private var request: Request? = null
    private var loadJob: Job? = null

    private data class Request(val aroundMillis: Long, val dayStartMillis: Long, val excludedKeys: Set<String>)

    fun access(): GalleryAccess = gallery.access()

    fun canReadPhotoLocation(): Boolean = gallery.canReadPhotoLocation()

    /**
     * 판이 열릴 때 부른다. ViewModel 은 ② 화면이 살아 있는 동안 남아 있어서, 새로 열 때([fresh])는 지난번 고른 것을 비운다.
     * 화면을 돌리는 등으로 다시 그려질 때는 고른 것을 그대로 둔다.
     */
    fun open(aroundMillis: Long, dayStartMillis: Long, excluded: Set<Uri>, fresh: Boolean) {
        if (fresh) _state.value = RecordPhotoPickerUiState()
        request = Request(aroundMillis, dayStartMillis, excluded.mapTo(HashSet()) { it.photoKey() })
        reload()
    }

    fun reload() {
        val request = request ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val (from, to) = photoDayRange(request.dayStartMillis)
            // 시안에 실패 문구가 없어서 읽지 못하면 빈 칸으로 둔다
            val photos = gallery.photosTakenBetween(from, to).getOrDefault(emptyList())
                .filterNot { it.uri.photoKey() in request.excludedKeys }
            val sections = splitAroundTime(photos, request.aroundMillis, GalleryPhoto::takenAt)
            val visible = photos.mapTo(HashSet()) { it.uri }
            _state.update { state ->
                state.copy(loading = false, near = sections.near, day = sections.day, selected = state.selected.filter { it in visible })
            }
        }
    }

    fun toggle(uri: Uri, limit: Int) = _state.update { it.copy(selected = it.selected.toggled(uri, limit)) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecordPhotoPickerViewModel((this[APPLICATION_KEY] as WalkLogApplication).container.galleryRepository)
            }
        }
    }
}
