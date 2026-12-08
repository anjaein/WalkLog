package com.example.walklog.feature.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.place.AddressSearchRepository
import com.example.walklog.data.place.PlaceResult
import com.example.walklog.data.place.isAddressSearchConfigured
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkRoute
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 코스에서 이보다 먼 주소는 흐리게 두고 고르지 못하게 한다. 사진은 코스 위 가장 가까운 점에 꽂히는데,
 * 300m(걸어서 4~5분)를 넘으면 꽂히는 자리가 찾은 주소와 다른 길이 되기 쉽다.
 */
internal const val ADDRESS_FAR_METERS = 300.0

/** 검색 결과 한 줄. [place]는 찾은 곳, [onCourse]는 코스 위 가장 가까운 점이고 코스가 비어 있으면 null 이다. */
internal data class AddressRow(
    val title: String,
    val subtitle: String,
    val place: GeoPoint,
    val onCourse: GeoPoint?,
    val distanceMeters: Double?,
) {
    val far: Boolean get() = distanceMeters == null || distanceMeters > ADDRESS_FAR_METERS
}

/** 코스까지 가까운 순으로 늘어놓는다. 거리가 같으면 검색이 준 순서를 지킨다. */
internal fun rankByCourse(places: List<PlaceResult>, route: WalkRoute): List<AddressRow> =
    places.map { place ->
        val match = route.geometry.project(place.position)
        AddressRow(place.title, place.subtitle, place.position, match?.position, match?.distanceToRouteMeters)
    }.sortedBy { it.distanceMeters ?: Double.POSITIVE_INFINITY }

/** 검색을 코스 둘레로 좁힐 기준점. 코스 전체를 감싸는 네모의 가운데다. */
internal fun courseCenter(route: WalkRoute): GeoPoint? {
    val points = route.segments.flatten().map(RoutePoint::position)
    if (points.isEmpty()) return null
    return GeoPoint(
        (points.minOf { it.latitude } + points.maxOf { it.latitude }) / 2.0,
        (points.minOf { it.longitude } + points.maxOf { it.longitude }) / 2.0,
    )
}

/** "코스까지" 뒤 숫자. 1km 아래는 m 정수, 그 위는 km 소수 한 자리 (프로토타입 20m · 1.2km). */
internal data class CourseDistance(val number: String, val kilometers: Boolean)

internal fun courseDistance(meters: Double): CourseDistance {
    val rounded = meters.roundToInt()
    return if (rounded < METERS_PER_KM) {
        CourseDistance(rounded.toString(), kilometers = false)
    } else {
        CourseDistance(String.format(Locale.ROOT, "%.1f", meters / METERS_PER_KM), kilometers = true)
    }
}

private const val METERS_PER_KM = 1_000

/**
 * [searched] 는 입력을 비운 뒤로 검색 결과가 한 번이라도 왔는지. 그 전에는 목록 자리를 비워 둔다.
 * 결과가 없거나 검색에 실패하면 [rows] 가 비어 '찾지 못했어요' 문구가 보인다.
 */
internal data class RecordAddressSearchUiState(
    val query: String = "",
    val rows: List<AddressRow> = emptyList(),
    val searched: Boolean = false,
)

@OptIn(FlowPreview::class)
internal class RecordAddressSearchViewModel(private val places: AddressSearchRepository) : ViewModel() {
    private val _state = MutableStateFlow(RecordAddressSearchUiState())
    val state: StateFlow<RecordAddressSearchUiState> = _state.asStateFlow()

    private var route: WalkRoute? = null
    private var lastPlaces: List<PlaceResult> = emptyList()

    init {
        viewModelScope.launch {
            _state.map { it.query.trim() }
                .distinctUntilChanged()
                .debounce(SEARCH_DEBOUNCE_MS)
                .collectLatest(::search)
        }
    }

    /** 판이 열릴 때 부른다. 새로 열 때([fresh])는 지난번 검색을 비운다. */
    fun open(route: WalkRoute, fresh: Boolean) {
        val changed = this.route !== route
        this.route = route
        if (fresh) {
            lastPlaces = emptyList()
            _state.value = RecordAddressSearchUiState()
        } else if (changed) {
            _state.update { it.copy(rows = rankByCourse(lastPlaces, route)) }
        }
    }

    // 치는 동안은 지난 결과를 그대로 두고, 새 결과가 오면 바꾼다. 다 지우면 목록도 바로 비운다
    fun onQueryChange(query: String) = _state.update { state ->
        if (query.isBlank()) state.copy(query = query, rows = emptyList(), searched = false) else state.copy(query = query)
    }

    private suspend fun search(query: String) {
        if (query.isEmpty()) {
            lastPlaces = emptyList()
            _state.update { it.copy(rows = emptyList(), searched = false) }
            return
        }
        val route = route
        val found = if (route == null || !isAddressSearchConfigured()) {
            emptyList()
        } else {
            places.search(query, courseCenter(route)).getOrDefault(emptyList())
        }
        if (_state.value.query.trim() != query) return
        lastPlaces = found
        _state.update { it.copy(rows = route?.let { r -> rankByCourse(found, r) }.orEmpty(), searched = true) }
    }

    companion object {
        // 글자를 칠 때마다 부르지 않고, 손을 멈춘 뒤에 찾는다
        private const val SEARCH_DEBOUNCE_MS = 300L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecordAddressSearchViewModel((this[APPLICATION_KEY] as WalkLogApplication).container.addressSearchRepository)
            }
        }
    }
}
