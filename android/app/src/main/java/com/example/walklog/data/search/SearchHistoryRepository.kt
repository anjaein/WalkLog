package com.example.walklog.data.search

import kotlinx.coroutines.flow.Flow

/**
 * 이 기기에서 검색한 말(최근 검색어). 서버에 올리지 않고 기기에만 둔다.
 * 검색어는 [normalizeSearchQuery]로 다듬어 저장하고, 빈 검색어는 무시한다.
 */
interface SearchHistoryRepository {
    /** 최근 검색어, 마지막에 검색한 것부터. 최대 [MAX_RECENT_SEARCHES]개. */
    fun observeRecentSearches(): Flow<List<String>>

    /** 맨 앞에 넣는다. 이미 있던 검색어면 맨 앞으로 옮긴다. */
    suspend fun addRecentSearch(query: String)

    suspend fun removeRecentSearch(query: String)

    /** 최근 검색어를 모두 지운다(계정 삭제). */
    suspend fun clearRecentSearches()
}
