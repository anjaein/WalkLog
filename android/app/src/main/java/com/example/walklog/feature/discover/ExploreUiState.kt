package com.example.walklog.feature.discover

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.walklog.R
import com.example.walklog.data.model.FeedSort

/**
 * 탐색 필터 칩. tag 는 Firestore 로그에 저장된 태그 값 그대로다(화면 문구는 labelRes).
 * '내 주변 2km'는 위치 검색 방식이 정해지지 않아 아직 넣지 않았다.
 */
enum class ExploreChip(@param:StringRes val labelRes: Int, val tag: String?, val sort: FeedSort) {
    // Repository 에 기간 조건이 없어서 '이번 주'가 아니라 전체 공개 로그를 좋아요 순으로 보여 준다
    POPULAR(R.string.explore_chip_popular, tag = null, sort = FeedSort.POPULAR),
    AUTUMN(R.string.explore_chip_autumn, tag = "단풍", sort = FeedSort.RECENT),
    NIGHT(R.string.explore_chip_night, tag = "야경", sort = FeedSort.RECENT),
    HANGANG(R.string.explore_chip_hangang, tag = "한강", sort = FeedSort.RECENT),
    ALLEY(R.string.explore_chip_alley, tag = "골목", sort = FeedSort.RECENT),
    CAFE(R.string.explore_chip_cafe, tag = "카페", sort = FeedSort.RECENT),
}

/** 피드 카드 한 장에 그릴 값. handle 은 '@'까지 붙인 글자이고, 작성자를 아직 못 불러왔으면 null. */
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
)

enum class ExploreError(@param:StringRes val messageRes: Int) {
    NETWORK(R.string.explore_error_network),
    PERMISSION(R.string.explore_error_permission),
    TOO_MANY_REQUESTS(R.string.explore_error_too_many_requests),
    UNKNOWN(R.string.explore_error_unknown),
}

sealed interface ExploreFeedState {
    data object Loading : ExploreFeedState

    /** cards 가 비어 있으면 빈 화면. */
    @Immutable
    data class Loaded(val cards: List<ExploreCardUi>) : ExploreFeedState

    data class Failed(val error: ExploreError) : ExploreFeedState
}

@Immutable
data class ExploreUiState(
    val chips: List<ExploreChip> = ExploreChip.entries,
    val selectedChip: ExploreChip? = null,
    val feed: ExploreFeedState = ExploreFeedState.Loading,
)
