package com.example.walklog.feature.discover

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.search.SearchHistoryRepository
import com.example.walklog.data.search.normalizeSearchQuery
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    logRepository: LogRepository,
    private val userRepository: UserRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    authRepository: AuthRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    // 입력창은 StateFlow 를 거쳐 한 박자 늦게 값을 받으면 커서가 튀어서, Compose 상태로 바로 들고 있는다
    var query by mutableStateOf(restoredQuery())
        private set

    /** 마지막으로 검색한 말(다듬은 것). 비었으면 최근 검색어를 보인다. 입력창 글자와 달리 검색할 때만 바뀐다. */
    val submittedQuery: StateFlow<String> = savedStateHandle.getStateFlow(KEY_SUBMITTED, "")

    private val retryCount = MutableStateFlow(0)

    // 검색할 때마다 서버에 묻지 않도록, 화면을 여는 순간 최근 공개 로그를 받아 두고 기기에서 거른다
    private val feed: StateFlow<FeedLoad?> = retryCount
        .flatMapLatest { attempt ->
            logRepository.observeFeed(tag = null, sort = FeedSort.RECENT, limit = SEARCH_FEED_LIMIT)
                .map<List<WalkLog>, FeedLoad> { FeedLoad.Loaded(attempt, it) }
                .catch { e ->
                    if (e !is Exception) throw e
                    emit(FeedLoad.Failed(attempt, exploreErrorFor(e)))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // 검색어와 결과를 한 번에 묶어야, 새 검색어에 이전 결과가 붙은 상태(결과 없음이 깜빡이는 등)가 생기지 않는다
    private val search: StateFlow<SearchStep> = combine(
        submittedQuery,
        retryCount,
        feed,
    ) { text, attempt, load ->
        when {
            text.isEmpty() -> SearchStep.Empty
            load == null || load.attempt != attempt -> SearchStep.Loading
            load is FeedLoad.Failed -> SearchStep.Failed(load.error)
            load is FeedLoad.Loaded -> SearchStep.Done(text, searchLogs(load.logs, text))
            else -> SearchStep.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SearchStep.Empty)

    // 검색어를 지워도 직전 작성자 구독은 남겨 두어, 같은 결과로 돌아왔을 때 아이디가 비지 않게 한다
    private val authors: StateFlow<Map<String, User?>> = search
        .mapNotNull { (it as? SearchStep.Done)?.logs?.let(::authorIdsOf) }
        .filter { it.isNotEmpty() }
        .distinctUntilChanged()
        .flatMapLatest(userRepository::observeAuthors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val uiState: StateFlow<SearchUiState> = combine(
        search,
        authors,
        searchHistoryRepository.observeRecentSearches(),
        authRepository.currentUserId,
    ) { step, users, recents, uid ->
        SearchUiState(
            content = when (step) {
                SearchStep.Empty -> SearchContent.Recent(recents)
                SearchStep.Loading -> SearchContent.Loading
                is SearchStep.Failed -> SearchContent.Failed(step.error)
                is SearchStep.Done -> SearchContent.Results(step.query, toExploreCards(step.logs, users, uid))
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SearchUiState())

    fun onQueryChange(value: TextFieldValue) {
        updateQuery(value)
        savedStateHandle[KEY_SUBMITTED] = submittedQueryAfterEdit(submittedQuery.value, value.text)
    }

    fun onClear() {
        updateQuery(TextFieldValue())
        savedStateHandle[KEY_SUBMITTED] = ""
    }

    /** 키보드의 검색 · 엔터, 검색창의 돋보기. 검색했으면 true, 입력창이 비어 아무것도 안 했으면 false. */
    fun onSubmit(): Boolean {
        val submitted = searchQueryToSubmit(query.text) ?: return false
        savedStateHandle[KEY_SUBMITTED] = submitted
        saveRecent(submitted)
        return true
    }

    fun onRecentClick(recent: String) {
        updateQuery(TextFieldValue(recent, selection = TextRange(recent.length)))
        onSubmit()
    }

    fun onRemoveRecent(recent: String) {
        viewModelScope.launch { searchHistoryRepository.removeRecentSearch(recent) }
    }

    /** 결과 카드를 열 때. 프로토타입처럼 그 결과를 낸 검색어도 최근 검색어로 남긴다(검색 뒤 고친 입력창 글자가 아니라). */
    fun onResultOpen() {
        saveRecent(submittedQuery.value)
    }

    fun retry() {
        retryCount.update { it + 1 }
    }

    private fun updateQuery(value: TextFieldValue) {
        query = value
        savedStateHandle[KEY_TEXT] = value.text
    }

    private fun restoredQuery(): TextFieldValue {
        val text = savedStateHandle.get<String>(KEY_TEXT).orEmpty()
        return TextFieldValue(text, selection = TextRange(text.length))
    }

    private fun saveRecent(text: String) {
        if (normalizeSearchQuery(text).isEmpty()) return
        viewModelScope.launch { searchHistoryRepository.addRecentSearch(text) }
    }

    /** attempt 는 이 결과를 받은 retryCount. 지금 retryCount 와 다르면 다시 불러오는 중이다. */
    private sealed interface FeedLoad {
        val attempt: Int

        data class Loaded(override val attempt: Int, val logs: List<WalkLog>) : FeedLoad
        data class Failed(override val attempt: Int, val error: ExploreError) : FeedLoad
    }

    private sealed interface SearchStep {
        data object Empty : SearchStep
        data object Loading : SearchStep
        data class Failed(val error: ExploreError) : SearchStep
        data class Done(val query: String, val logs: List<WalkLog>) : SearchStep
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val KEY_TEXT = "search_text"
        private const val KEY_SUBMITTED = "search_submitted"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as WalkLogApplication).container
                SearchViewModel(
                    container.logRepository,
                    container.userRepository,
                    container.searchHistoryRepository,
                    container.authRepository,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
