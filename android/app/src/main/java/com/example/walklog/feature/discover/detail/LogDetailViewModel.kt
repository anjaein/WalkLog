package com.example.walklog.feature.discover.detail

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.R
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.NetworkException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.like.LikeRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.feature.discover.ExploreError
import com.example.walklog.feature.discover.exploreErrorFor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.TimeZone

/**
 * 내 로그(log/{logId})와 남의 로그(post/{postId})가 같이 쓰는 상세 ViewModel.
 * 내 로그인지는 주소가 아니라 작성자와 로그인한 uid 로 가린다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LogDetailViewModel(
    private val logId: String,
    initialPhotoIndex: Int,
    private val authRepository: AuthRepository,
    private val logRepository: LogRepository,
    private val userRepository: UserRepository,
    private val likeRepository: LikeRepository,
    private val saveRepository: SaveRepository,
    private val timeZone: TimeZone = TimeZone.getDefault(),
) : ViewModel() {

    private val attempt = MutableStateFlow(0)
    private val local = MutableStateFlow(LocalState())
    private val eventChannel = Channel<LogDetailEvent>(Channel.BUFFERED)
    val events: Flow<LogDetailEvent> = eventChannel.receiveAsFlow()

    private val uid: StateFlow<String?> = authRepository.currentUserId
        .catch { e ->
            if (e !is Exception) throw e
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, authRepository.currentUserIdNow())

    private val logLoad: StateFlow<LogLoad> = attempt
        .flatMapLatest { n ->
            logRepository.observeLog(logId)
                .map<WalkLog?, LogLoad> { LogLoad.Loaded(it) }
                .onStart { if (n > 0) emit(LogLoad.Loading) }
                .catch { e ->
                    if (e !is Exception) throw e
                    emit(LogLoad.Failed(exploreErrorFor(e)))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LogLoad.Loading)

    // 좋아요 수만 바뀌어도 로그가 다시 오므로, 작성자가 바뀔 때만 프로필을 새로 구독한다
    private val author: Flow<User?> = logLoad.map { load -> (load as? LogLoad.Loaded)?.log?.authorId }
        .distinctUntilChanged()
        .flatMapLatest { authorId ->
            if (authorId == null) {
                flowOf(null)
            } else {
                userRepository.observeUser(authorId).catch { e ->
                    if (e !is Exception) throw e
                    emit(null)
                }
            }
        }

    private val serverLiked: StateFlow<Boolean> = uid
        .flatMapLatest { me ->
            if (me == null) flowOf(false) else likeRepository.observeIsLiked(me, logId).falseOnError()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val serverSaved: StateFlow<Boolean> = uid
        .flatMapLatest { me ->
            if (me == null) flowOf(false) else saveRepository.observeIsSaved(me, logId).falseOnError()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val loadWithAuthor = combine(logLoad, author, uid) { load, user, me -> Triple(load, user, me) }

    // 삭제가 끝나 로그가 사라져도 화면을 닫기 전까지는 마지막 내용을 그대로 둔다
    private var lastLoaded: LogDetailContent.Loaded? = null

    val uiState: StateFlow<LogDetailUiState> = combine(
        loadWithAuthor,
        serverLiked,
        serverSaved,
        local,
    ) { (load, user, me), liked, saved, state ->
        val like = displayReaction(liked, (load as? LogLoad.Loaded)?.log?.likeCount ?: 0, state.like.pending)
        val save = displayReaction(saved, (load as? LogLoad.Loaded)?.log?.saveCount ?: 0, state.save.pending)
        val content = when (load) {
            LogLoad.Loading -> LogDetailContent.Loading
            is LogLoad.Failed -> LogDetailContent.Failed(load.error)
            is LogLoad.Loaded -> {
                val log = load.log
                when {
                    log != null -> LogDetailContent.Loaded(
                        log.toLogDetailUi(
                            isMine = isMyLog(log.authorId, me),
                            author = user,
                            timeZone = timeZone,
                            like = like,
                            save = save,
                            visibilityOverride = state.visibility.pending,
                        ),
                    ).also { lastLoaded = it }
                    state.deleting -> lastLoaded ?: LogDetailContent.NotFound
                    else -> LogDetailContent.NotFound
                }
            }
        }
        LogDetailUiState(
            content = content,
            isLiked = like.active,
            isSaved = save.active,
            viewerStartIndex = state.viewerStartIndex,
            menuOpen = state.menuOpen,
            visibilityUpdating = state.visibility.inFlight,
            deleting = state.deleting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LogDetailUiState())

    init {
        // 주소에 photo 가 있으면(예: 사진을 눌러 들어옴) 처음 불러왔을 때 한 번만 그 사진부터 사진 보기를 연다
        // 없는 로그 · 실패에서도 끝내야 화면이 백 스택에 남아 있는 동안 로그 구독을 붙잡지 않는다
        if (initialPhotoIndex > 0) {
            viewModelScope.launch {
                val log = (logLoad.first { it !is LogLoad.Loading } as? LogLoad.Loaded)?.log ?: return@launch
                val count = log.photos.count { it.url.isNotBlank() }
                initialViewerIndex(initialPhotoIndex, count)?.let { index ->
                    local.update { it.copy(viewerStartIndex = index) }
                }
            }
        }
    }

    fun retry() {
        attempt.update { it + 1 }
    }

    fun onPhotoClick(index: Int) {
        local.update { it.copy(viewerStartIndex = index.coerceAtLeast(0)) }
    }

    fun onViewerDismiss() {
        local.update { it.copy(viewerStartIndex = null) }
    }

    fun onMenuClick() {
        if (uiState.value.detail?.isMine != true || local.value.deleting) return
        local.update { it.copy(menuOpen = true) }
    }

    fun onMenuDismiss() {
        local.update { it.copy(menuOpen = false) }
    }

    fun onLikeClick() {
        toggleReaction(
            read = { it.like },
            write = { state, toggle -> state.copy(like = toggle) },
            server = serverLiked,
            request = { me, target -> likeRepository.setLiked(me, logId, target) },
            messageFor = { null },
            failure = R.string.log_detail_toast_like_failed,
        )
    }

    fun onSaveClick() {
        toggleReaction(
            read = { it.save },
            write = { state, toggle -> state.copy(save = toggle) },
            server = serverSaved,
            request = { me, target -> saveRepository.setSaved(me, logId, target) },
            messageFor = { target -> if (target) R.string.log_detail_toast_saved else R.string.log_detail_toast_unsaved },
            failure = R.string.log_detail_toast_save_failed,
        )
    }

    /** 메뉴의 공개 범위. 나만 보기로 바꾸기 전 확인은 메뉴가 먼저 묻고, 바꾸기 시작하면 사이드바를 닫는다. */
    fun setVisibility(visibility: Visibility) {
        val log = currentLog() ?: return
        val state = local.value
        if (!isMyLog(log.authorId, uid.value) || state.visibility.inFlight || state.deleting) return
        if ((state.visibility.pending ?: log.visibility) == visibility) return

        // 고르는 즉시 사이드바를 닫는다. 서버 응답 때 닫으면 그사이 메뉴를 만지던 사람에게서 갑자기 사라진다(피그마 ⑦)
        local.update { it.copy(visibility = PendingToggle(pending = visibility, inFlight = true), menuOpen = false) }
        viewModelScope.launch {
            logRepository.updateVisibility(log.id, visibility)
                .onSuccess {
                    local.update { it.copy(visibility = it.visibility.copy(inFlight = false)) }
                    sendAfterMenuClose(
                        if (visibility == Visibility.PRIVATE) R.string.log_detail_toast_private else R.string.log_detail_toast_public,
                    )
                    // 쓰기가 트랜잭션이라 구독 값이 조금 늦게 온다. 그 사이 예전 값으로 깜빡이지 않게 기다렸다가 내 값을 내린다
                    withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                        logLoad.filterIsInstance<LogLoad.Loaded>().first { it.log?.visibility == visibility }
                    }
                    local.update {
                        if (!it.visibility.inFlight && it.visibility.pending == visibility) it.copy(visibility = PendingToggle()) else it
                    }
                }
                .onFailure { e ->
                    // 그사이 메뉴를 다시 열었다면 닫지 않는다. 토스트는 사람이 메뉴를 닫은 뒤에 뜬다
                    local.update { it.copy(visibility = PendingToggle()) }
                    sendAfterMenuClose(failureMessage(e, R.string.log_detail_toast_visibility_failed))
                }
        }
    }

    /** 메뉴에서 삭제를 확인한 뒤 부른다. 끝나면 [LogDetailEvent.Deleted]. */
    fun deleteLog() {
        val log = currentLog() ?: return
        if (!isMyLog(log.authorId, uid.value) || local.value.deleting) return
        local.update { it.copy(deleting = true, menuOpen = false) }
        viewModelScope.launch {
            logRepository.deleteLog(logId)
                .onSuccess { eventChannel.trySend(LogDetailEvent.Deleted) }
                .onFailure { e ->
                    local.update { it.copy(deleting = false) }
                    send(failureMessage(e, R.string.log_detail_toast_delete_failed))
                }
        }
    }

    /**
     * 누르자마자 화면을 바꾸고(낙관적 반영), 실패하면 되돌리며 토스트를 띄운다.
     * 요청이 끝나기 전에 다시 누르면 무시한다(두 번 눌림 막기).
     */
    private fun toggleReaction(
        read: (LocalState) -> PendingToggle<Boolean>,
        write: (LocalState, PendingToggle<Boolean>) -> LocalState,
        server: StateFlow<Boolean>,
        request: suspend (uid: String, target: Boolean) -> Result<Unit>,
        messageFor: (target: Boolean) -> Int?,
        @StringRes failure: Int,
    ) {
        val toggle = read(local.value)
        if (toggle.inFlight || currentLog() == null) return
        val me = authRepository.currentUserIdNow()
        if (me == null) {
            eventChannel.trySend(LogDetailEvent.LoginRequired)
            return
        }
        val target = !(toggle.pending ?: server.value)
        local.update { write(it, PendingToggle(pending = target, inFlight = true)) }
        messageFor(target)?.let { send(it) }
        viewModelScope.launch {
            request(me, target)
                .onSuccess {
                    local.update { write(it, read(it).copy(inFlight = false)) }
                    withTimeoutOrNull(SYNC_TIMEOUT_MS) { server.first { it == target } }
                    local.update {
                        val now = read(it)
                        if (!now.inFlight && now.pending == target) write(it, PendingToggle()) else it
                    }
                }
                .onFailure { e ->
                    local.update { write(it, PendingToggle()) }
                    send(failureMessage(e, failure))
                }
        }
    }

    private fun currentLog(): WalkLog? = (logLoad.value as? LogLoad.Loaded)?.log

    private fun send(@StringRes messageRes: Int) {
        eventChannel.trySend(LogDetailEvent.ShowMessage(messageRes))
    }

    // 메뉴가 열려 있으면 토스트가 어두운 막 아래에 깔리므로 닫힐 때까지 쥐고 있다.
    // 화면이 아니라 여기서 기다려야 그사이 화면이 다시 만들어져도(회전 등) 토스트를 잃지 않는다
    private fun sendAfterMenuClose(@StringRes messageRes: Int) {
        viewModelScope.launch {
            local.first { !it.menuOpen }
            eventChannel.trySend(LogDetailEvent.ShowMessage(messageRes, afterMenuClose = true))
        }
    }

    @StringRes
    private fun failureMessage(error: Throwable, @StringRes fallback: Int): Int =
        if (error is NetworkException) R.string.log_detail_toast_network else fallback

    private fun Flow<Boolean>.falseOnError(): Flow<Boolean> = catch { e ->
        if (e !is Exception) throw e
        emit(false)
    }

    /** pending 은 서버에 보냈지만 아직 구독 값에 안 들어온 내 값, inFlight 는 요청이 아직 안 끝났다는 뜻. */
    private data class PendingToggle<T>(val pending: T? = null, val inFlight: Boolean = false)

    private data class LocalState(
        val like: PendingToggle<Boolean> = PendingToggle(),
        val save: PendingToggle<Boolean> = PendingToggle(),
        val visibility: PendingToggle<Visibility> = PendingToggle(),
        val viewerStartIndex: Int? = null,
        val menuOpen: Boolean = false,
        val deleting: Boolean = false,
    )

    private sealed interface LogLoad {
        data object Loading : LogLoad
        data class Loaded(val log: WalkLog?) : LogLoad
        data class Failed(val error: ExploreError) : LogLoad
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        // 쓰기가 끝난 뒤 구독 값이 따라올 때까지 내 값을 얹어 두는 최대 시간
        private const val SYNC_TIMEOUT_MS = 5_000L

        fun factory(logId: String, initialPhotoIndex: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as WalkLogApplication).container
                LogDetailViewModel(
                    logId = logId,
                    initialPhotoIndex = initialPhotoIndex,
                    authRepository = container.authRepository,
                    logRepository = container.logRepository,
                    userRepository = container.userRepository,
                    likeRepository = container.likeRepository,
                    saveRepository = container.saveRepository,
                )
            }
        }
    }
}
