package com.example.walklog.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.FeedSort
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModel(
    private val logRepository: LogRepository,
    private val userRepository: UserRepository,
    authRepository: AuthRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    // 칩 · 재시도 · 불러올 개수를 한 값으로 묶어, 칩을 바꾸면서 개수를 되돌릴 때 중간 요청이 한 번 더 나가지 않게 한다
    private val request = MutableStateFlow(FeedRequest(chip = null, attempt = 0, limit = FEED_PAGE_SIZE))

    // 카드 목록과 작성자 조회가 같은 피드 구독을 나눠 쓰도록 공유한다.
    // 로딩 중인지는 마지막 결과가 지금 요청의 것인지로 판단한다. 다른 화면에 갔다 와서 다시 구독할 때 목록이 로딩으로 깜빡이지 않게 하려는 것
    private val feed = request
        .flatMapLatest { req ->
            observeFeedFor(req)
                .map<FeedPage, FeedLoad> { FeedLoad.Loaded(req, it) }
                .catch { e ->
                    if (e !is Exception) throw e
                    emit(FeedLoad.Failed(req, exploreErrorFor(e)))
                }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    // 좋아요 수만 바뀌어도 피드가 다시 오므로, 작성자 목록이 바뀔 때만 프로필 구독을 새로 건다.
    // StateFlow 로 마지막 값을 들고 있어서, 다시 구독할 때 아이디가 잠깐 비지 않는다
    private val authors: StateFlow<Map<String, User?>> = feed
        .filterIsInstance<FeedLoad.Loaded>()
        .map { authorIdsOf(it.page.logs) }
        .distinctUntilChanged()
        .flatMapLatest(userRepository::observeAuthors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val uiState: StateFlow<ExploreUiState> = combine(request, feed, authors, authRepository.currentUserId) { req, load, users, uid ->
        ExploreUiState(selectedChip = req.chip, feed = feedStateFor(req, load, users, uid))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ExploreUiState())

    fun onChipClick(chip: ExploreChip) {
        request.update { FeedRequest(nextChipSelection(it.chip, chip), it.attempt, FEED_PAGE_SIZE) }
    }

    fun retry() {
        request.update { it.copy(attempt = it.attempt + 1) }
    }

    /** 목록 끝에 가까워지면 화면이 부른다. 지금 개수의 결과가 아직 안 왔거나 더 없으면 아무것도 하지 않는다. */
    fun loadMore() {
        val current = request.value
        val last = feed.replayCache.lastOrNull() as? FeedLoad.Loaded ?: return
        if (last.request != current || !last.page.hasMore) return
        request.value = current.copy(limit = nextFeedLimit(current.limit))
    }

    private fun observeFeedFor(req: FeedRequest): Flow<FeedPage> {
        val query = exploreQueryFor(req.chip)
        if (query.sort == FeedSort.POPULAR) {
            // 구독을 시작할 때마다 기준 시각을 새로 잡는다. 화면을 오래 켜 두면 그동안은 7일보다 조금 더 넓게 보일 수 있다
            val since = popularSince(nowMillis())
            return logRepository.observeFeedSince(since, POPULAR_FETCH_LIMIT)
                .map { FeedPage(popularThisWeek(it, since), hasMore = false) }
        }
        return logRepository.observeFeed(query.tag, query.sort, req.limit)
            .map { FeedPage(it, hasMore = feedHasMore(it.size, req.limit)) }
    }

    private fun feedStateFor(req: FeedRequest, load: FeedLoad, users: Map<String, User?>, uid: String?): ExploreFeedState = when {
        load.request == req -> when (load) {
            is FeedLoad.Loaded -> ExploreFeedState.Loaded(toExploreCards(load.page.logs, users, uid), hasMore = load.page.hasMore)
            is FeedLoad.Failed -> ExploreFeedState.Failed(load.error)
        }
        // 개수만 늘린 요청이면 다음 쪽이 올 때까지 지금 목록을 그대로 보여 준다
        load is FeedLoad.Loaded && load.request.limit < req.limit && load.request == req.copy(limit = load.request.limit) ->
            ExploreFeedState.Loaded(toExploreCards(load.page.logs, users, uid), hasMore = true, loadingMore = true)
        else -> ExploreFeedState.Loading
    }

    /** attempt 는 다시 시도할 때마다 늘어서, 같은 조건으로 다시 불러올 때도 다른 요청이 된다. */
    private data class FeedRequest(val chip: ExploreChip?, val attempt: Int, val limit: Long)

    private data class FeedPage(val logs: List<WalkLog>, val hasMore: Boolean)

    private sealed interface FeedLoad {
        val request: FeedRequest

        data class Loaded(override val request: FeedRequest, val page: FeedPage) : FeedLoad
        data class Failed(override val request: FeedRequest, val error: ExploreError) : FeedLoad
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as WalkLogApplication).container
                ExploreViewModel(container.logRepository, container.userRepository, container.authRepository)
            }
        }
    }
}
