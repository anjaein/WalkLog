package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.User
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.user.UserRepository
import com.example.walklog.ui.components.LogCardAuthor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ArchiveItem(val log: LogItem, val author: LogCardAuthor?)

sealed interface ArchiveUiState {
    data object Loading : ArchiveUiState
    data object SignedOut : ArchiveUiState
    data class Error(@param:StringRes val messageRes: Int) : ArchiveUiState
    data class Ready(val items: List<ArchiveItem>) : ArchiveUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveViewModel(
    private val authRepository: AuthRepository,
    private val logRepository: LogRepository,
    private val userRepository: UserRepository,
    private val saveRepository: SaveRepository,
) : ViewModel() {
    // 빼기를 누르면 서버 답을 기다리지 않고 바로 목록에서 숨긴다. 실패하면 다시 보인다
    private val removing = MutableStateFlow<Set<String>>(emptySet())
    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<ArchiveUiState> = authRepository.currentUserId
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(ArchiveUiState.SignedOut)
            } else {
                combine(savedItems(uid), removing) { items, hidden ->
                    ArchiveUiState.Ready(items.filterNot { it.log.id in hidden }) as ArchiveUiState
                }.catch { emit(ArchiveUiState.Error(it.toMessageRes())) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ArchiveUiState.Loading)

    private fun savedItems(uid: String): Flow<List<ArchiveItem>> =
        saveRepository.observeSavedLogIds(uid)
            .flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    // 지워졌거나 나만 보기로 바뀐 로그는 null 로 와서 목록에서 빠진다
                    combine(ids.map { logRepository.observeLog(it) }) { logs -> logs.filterNotNull().map { it.toLogItem() } }
                }
            }
            .flatMapLatest { logs ->
                val authorIds = logs.map { it.authorId }.distinct()
                if (authorIds.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(authorIds.map { id -> userRepository.observeUser(id).map { id to it } }) { pairs ->
                        val authors = pairs.toMap()
                        logs.map { ArchiveItem(it, authors[it.authorId]?.toAuthor()) }
                    }
                }
            }

    fun remove(logId: String) {
        viewModelScope.launch {
            val uid = authRepository.currentUserId.first() ?: return@launch
            removing.update { it + logId }
            saveRepository.setSaved(uid, logId, saved = false)
                .onSuccess { messageChannel.send(R.string.archive_removed) }
                .onFailure { error ->
                    removing.update { it - logId }
                    messageChannel.send(error.toMessageRes())
                }
        }
    }

    companion object {
        val Factory = myPageViewModelFactory {
            ArchiveViewModel(it.authRepository, it.logRepository, it.userRepository, it.saveRepository)
        }
    }
}

internal fun User.toAuthor() = LogCardAuthor(name = name, handle = handle, photoUrl = photoUrl)
