package com.example.walklog.feature.discover

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.walklog.R
import com.example.walklog.data.model.FeedSort
import com.example.walklog.domain.GeoPoint

/**
 * 탐색 필터 칩. tag 는 Firestore 로그에 저장된 태그 값 그대로다(화면 문구는 labelRes).
 * '내 주변 2km'는 위치 검색 방식이 정해지지 않아 아직 넣지 않았다.
 */
enum class ExploreChip(@param:StringRes val labelRes: Int, val tag: String?, val sort: FeedSort) {
    // 최근 7일 공개 로그를 좋아요 순으로. 기간 안 로그를 받아 앱에서 정렬하므로 더 불러오기는 없다(popularThisWeek)
    POPULAR(R.string.explore_chip_popular, tag = null, sort = FeedSort.POPULAR),
    AUTUMN(R.string.explore_chip_autumn, tag = "단풍", sort = FeedSort.RECENT),
    NIGHT(R.string.explore_chip_night, tag = "야경", sort = FeedSort.RECENT),
    HANGANG(R.string.explore_chip_hangang, tag = "한강", sort = FeedSort.RECENT),
    ALLEY(R.string.explore_chip_alley, tag = "골목", sort = FeedSort.RECENT),
    CAFE(R.string.explore_chip_cafe, tag = "카페", sort = FeedSort.RECENT),
}

/**
 * 피드 카드 한 장에 그릴 값. handle 은 '@'까지 붙인 글자이고, 작성자를 아직 못 불러왔으면 null.
 * isMine 이면 사진 없는 카드가 내 로그 색으로 그려진다.
 */
@Immutable
data class ExploreCardUi(
    val logId: String,
    val authorId: String,
    val title: String,
    val handle: String?,
    val photoUrl: String?,
    val minutes: Int,
    val distanceText: String,
    val likeCount: Int,
    val routeSegments: List<List<GeoPoint>>,
    val isMine: Boolean,
)

/** detailRes 가 있으면 messageRes 는 제목, detailRes 는 설명으로 보인다. canRetry 가 false 면 다시 시도 버튼이 없다. */
enum class ExploreError(
    @param:StringRes val messageRes: Int,
    @param:StringRes val detailRes: Int? = null,
    val canRetry: Boolean = true,
) {
    NETWORK(R.string.explore_error_network),
    TOO_MANY_REQUESTS(R.string.explore_error_too_many_requests),
    UNKNOWN(R.string.explore_error_unknown),

    // 권한 · 없는 로그 오류는 로그인 여부와 관계없이 404 로 보인다(팀 결정)
    NOT_FOUND(R.string.explore_not_found_title, R.string.explore_not_found_body, canRetry = false),
}

sealed interface ExploreFeedState {
    data object Loading : ExploreFeedState

    /**
     * cards 가 비어 있으면 빈 화면. hasMore 면 목록 끝에서 다음 쪽을 부를 수 있고,
     * loadingMore 는 지금 다음 쪽을 불러오는 중이라 지금 cards 를 그대로 두고 목록 아래에 로딩을 그린다.
     */
    @Immutable
    data class Loaded(
        val cards: List<ExploreCardUi>,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
    ) : ExploreFeedState {
        val canLoadMore: Boolean get() = hasMore && !loadingMore
    }

    data class Failed(val error: ExploreError) : ExploreFeedState
}

@Immutable
data class ExploreUiState(
    val chips: List<ExploreChip> = ExploreChip.entries,
    val selectedChip: ExploreChip? = null,
    val feed: ExploreFeedState = ExploreFeedState.Loading,
)
