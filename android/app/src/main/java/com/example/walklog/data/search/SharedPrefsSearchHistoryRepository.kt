package com.example.walklog.data.search

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

/** 최근 검색어를 SharedPreferences 에 JSON 배열 글자 하나로 둔다. */
class SharedPrefsSearchHistoryRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SearchHistoryRepository {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    private val mutex = Mutex()

    // null 이면 아직 파일에서 읽지 않은 것
    private val recents = MutableStateFlow<List<String>?>(null)

    override fun observeRecentSearches(): Flow<List<String>> =
        recents.onStart { mutex.withLock { loadedLocked() } }.filterNotNull()

    override suspend fun addRecentSearch(query: String) {
        update { addRecentSearch(it, query) }
    }

    override suspend fun removeRecentSearch(query: String) {
        update { removeRecentSearch(it, query) }
    }

    override suspend fun clearRecentSearches() {
        update { emptyList() }
    }

    private suspend fun update(transform: (List<String>) -> List<String>) {
        mutex.withLock {
            val current = loadedLocked()
            val next = transform(current)
            if (next != current) {
                recents.value = next
                withContext(ioDispatcher) { prefs.edit { putString(KEY_RECENT, encode(next)) } }
            }
        }
    }

    private suspend fun loadedLocked(): List<String> =
        recents.value ?: withContext(ioDispatcher) { decode(prefs.getString(KEY_RECENT, null)) }.also { recents.value = it }

    private fun encode(list: List<String>): String = JSONArray(list).toString()

    // 저장된 값이 깨져 있으면 최근 검색어 없이 시작한다
    private fun decode(raw: String?): List<String> {
        if (raw.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length())
                .mapNotNull { array.optString(it, "").takeIf(String::isNotBlank) }
                .take(MAX_RECENT_SEARCHES)
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private companion object {
        const val PREFS_NAME = "search_history"
        const val KEY_RECENT = "recent"
    }
}
