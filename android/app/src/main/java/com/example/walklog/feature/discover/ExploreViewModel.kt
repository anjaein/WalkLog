package com.example.walklog.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
) : ViewModel() {

    private val selectedChip = MutableStateFlow<ExploreChip?>(null)
    private val retryCount = MutableStateFlow(0)

    private val request = combine(selectedChip, retryCount) { chip, attempt -> FeedRequest(exploreQueryFor(chip), attempt) }

    // 카드 목록과 작성자 조회가 같은 피드 구독을 나눠 쓰도록 공유한다.
    // 로딩 중인지는 마지막 결과가 지금 요청의 것인지로 판단한다. 다른 화면에 갔다 와서 다시 구독할 때 목록이 로딩으로 깜빡이지 않게 하려는 것
    private val feed = request
        .flatMapLatest { req ->
            logRepository.observeFeed(req.query.tag, req.query.sort)
                .map<List<WalkLog>, FeedLoad> { FeedLoad.Loaded(req, it) }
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
        .map { authorIdsOf(it.logs) }
        .distinctUntilChanged()
        .flatMapLatest(userRepository::observeAuthors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val uiState: StateFlow<ExploreUiState> = combine(selectedChip, request, feed, authors) { chip, req, load, users ->
        ExploreUiState(
            selectedChip = chip,
            feed = if (load.request != req) {
                ExploreFeedState.Loading
            } else {
                when (load) {
                    is FeedLoad.Loaded -> ExploreFeedState.Loaded(toExploreCards(load.logs, users))
                    is FeedLoad.Failed -> ExploreFeedState.Failed(load.error)
                }
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ExploreUiState())

    fun onChipClick(chip: ExploreChip) {
        selectedChip.update { nextChipSelection(it, chip) }
    }

    fun retry() {
        retryCount.update { it + 1 }
    }

    /** attempt 는 다시 시도할 때마다 늘어서, 같은 조건으로 다시 불러올 때도 다른 요청이 된다. */
    private data class FeedRequest(val query: ExploreQuery, val attempt: Int)

    private sealed interface FeedLoad {
        val request: FeedRequest

        data class Loaded(override val request: FeedRequest, val logs: List<WalkLog>) : FeedLoad
        data class Failed(override val request: FeedRequest, val error: ExploreError) : FeedLoad
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as WalkLogApplication).container
                ExploreViewModel(container.logRepository, container.userRepository)
            }
        }
    }
}
