package com.example.walklog.feature.discover

import androidx.compose.runtime.Immutable

/**
 * 검색창 아래에 보일 것. 입력창 글자는 SearchViewModel.query(입력창이 바로 읽도록),
 * 결과를 낸 검색어는 SearchViewModel.submittedQuery 에 있다.
 */
sealed interface SearchContent {
    /** 최근 검색어를 아직 기기에서 읽는 중. 아무것도 그리지 않는다. */
    data object Starting : SearchContent

    /** 아직 검색하지 않았거나 입력창을 비웠을 때. */
    @Immutable
    data class Recent(val queries: List<String>) : SearchContent

    data object Loading : SearchContent

    /** query 는 검색한 말(다듬은 것). cards 가 비면 결과 없음 화면. */
    @Immutable
    data class Results(val query: String, val cards: List<ExploreCardUi>) : SearchContent

    data class Failed(val error: ExploreError) : SearchContent
}

@Immutable
data class SearchUiState(
    val content: SearchContent = SearchContent.Starting,
)
