package com.example.walklog.feature.auth.profile

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.walklog.R
import com.example.walklog.data.HandleTakenException
import com.example.walklog.data.InvalidHandleException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.User
import com.example.walklog.data.photo.PhotoRepository
import com.example.walklog.data.user.HandleRules
import com.example.walklog.data.user.UserRepository
import com.example.walklog.feature.mypage.ProfileEditViewModel
import com.example.walklog.feature.mypage.myPageViewModelFactory
import com.example.walklog.feature.mypage.toMessageRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 아이디 중복 확인 상태. 입력하는 동안은 [Idle], 잠깐 멈추면 규칙을 보고 서버에 묻는다. */
sealed interface HandleCheck {
    data object Idle : HandleCheck
    data object Invalid : HandleCheck
    data object Checking : HandleCheck
    data object Available : HandleCheck
    data object Taken : HandleCheck
    data class Failed(@param:StringRes val messageRes: Int) : HandleCheck
}

@Immutable
data class ProfileSetupUiState(
    val name: String = "",
    val handle: String = "",
    val headerColor: HeaderColor = HeaderColor.COBALT,
    val pickedPhoto: Uri? = null,
    // 이미 만든 프로필의 사진. 고른 사진이 없을 때 아치에 보인다
    val savedPhotoUrl: String? = null,
    val handleCheck: HandleCheck = HandleCheck.Idle,
    val saving: Boolean = false,
    // 이미 만든 프로필이 있는지 읽는 중. 그동안은 새로 만들거나 로그아웃하고 나가지 않는다
    val loadingProfile: Boolean = false,
    // 프로필을 만들었음. ④로 넘어가는 사이에는 더 고치거나 다시 만들지 않는다
    val created: Boolean = false,
) {
    val trimmedName: String get() = name.trim()

    /** 사진을 안 골랐을 때 아치에 넣을 이름 첫 글자. 이름이 비었으면 null. */
    val initial: String?
        get() = trimmedName.takeIf { it.isNotEmpty() }?.let { String(Character.toChars(it.codePointAt(0))) }

    /** 프로필을 읽는 중 · 저장 중이거나 이미 만들었으면 이름 · 아이디 · 색 · 사진을 고칠 수 없다. */
    val canEdit: Boolean get() = !loadingProfile && !saving && !created

    /**
     * '다음'은 이름이 있고 아이디 중복 확인을 통과했을 때만 켜진다.
     * 이미 만들었으면 ④에서 뒤로 돌아온 것이라, 다시 만들지 않고 ④로만 보내도록 켜 둔다.
     */
    val canSubmit: Boolean get() = !loadingProfile && (created || (canEdit && trimmedName.isNotEmpty() && handleCheck == HandleCheck.Available))
}

sealed interface ProfileSetupEvent {
    data object Done : ProfileSetupEvent
    data class Message(@param:StringRes val messageRes: Int) : ProfileSetupEvent
}

/**
 * ③ 처음 프로필 만들기. 로그인한 uid 로 [UserRepository.createProfile]을 부른다.
 * 나가기(시스템 뒤로 가기)는 [exit]: 로그아웃은 여기서만 한다.
 * 올린 사진이 프로필에 쓰이지 않고 끝나면(나가기, 사진 바꾸기, 확실한 저장 실패) 지운다.
 * [scope]는 테스트에서 바꿔 끼우려고 받는다. 앱에서는 [Factory]가 기본 viewModelScope 와 같은 것(Main.immediate)을 넘긴다.
 */
class ProfileSetupViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val photoRepository: PhotoRepository,
    scope: CoroutineScope,
    private val handleCheckDelayMs: Long = HANDLE_CHECK_DELAY_MS,
) : ViewModel(scope) {
    private val state = MutableStateFlow(ProfileSetupUiState())
    val uiState: StateFlow<ProfileSetupUiState> = state.asStateFlow()

    init {
        // ④에서 뒤로 왔는데 아래에 ③이 없었으면(앱을 ④부터 열었거나 기존 계정 로그인) ③을 새로 그린 것이다.
        // 이미 만든 프로필을 채워 두고, '다음'은 다시 만들지 않고 ④로만 보낸다
        // 다 읽기 전에 '다음'이나 뒤로 가기를 받으면 있는 프로필을 다시 만들려 하거나 로그아웃해 버린다
        authRepository.currentUserIdNow()?.let { uid ->
            state.update { it.copy(loadingProfile = true) }
            viewModelScope.launch {
                val user = runCatching { userRepository.observeUser(uid).first() }.getOrNull()
                state.update {
                    when {
                        user == null || it.saving || it.created -> it.copy(loadingProfile = false)
                        else -> it.copy(
                            name = user.name,
                            handle = user.handle,
                            headerColor = user.headerColor,
                            savedPhotoUrl = user.photoUrl,
                            handleCheck = HandleCheck.Idle,
                            loadingProfile = false,
                            created = true,
                        )
                    }
                }
            }
        }
    }

    private val eventChannel = Channel<ProfileSetupEvent>(Channel.BUFFERED)
    val events: Flow<ProfileSetupEvent> = eventChannel.receiveAsFlow()

    private var checkJob: Job? = null

    // 화면을 떠나 viewModelScope 가 취소된 뒤에도 사진 지우기는 끝까지 하도록 Job 없는 scope 를 따로 둔다
    private val cleanupScope = CoroutineScope(scope.coroutineContext.minusKey(Job))

    // 아이디가 겹쳐 다시 '다음'을 눌러도 같은 사진을 또 올리지 않게, 올린 사진을 고른 사진과 짝지어 둔다
    private var uploaded: Pair<Uri, LogPhoto>? = null

    // 결과를 모르는 저장 실패(연결 끊김 등)가 있었으면 프로필이 서버에 이미 만들어졌을 수 있다.
    // 그 뒤로는 올린 사진을 지우지 않는다(프로필이 가리키는 사진을 지우느니 주인 없는 파일을 남긴다)
    private var saveOutcomeUnknown = false

    fun onNameChange(value: String) {
        if (!state.value.canEdit) return
        state.update { it.copy(name = value.take(ProfileEditViewModel.NAME_MAX_LENGTH)) }
    }

    fun onHandleChange(value: String) {
        if (!state.value.canEdit) return
        val cleaned = cleanHandle(value)
        if (cleaned == state.value.handle) return
        state.update { it.copy(handle = cleaned, handleCheck = HandleCheck.Idle) }
        scheduleHandleCheck(cleaned)
    }

    /** 확인이 네트워크 등으로 실패했을 때 같은 아이디로 다시 묻는다. */
    fun retryHandleCheck() {
        val handle = state.value.handle
        if (handle.isNotEmpty() && state.value.canEdit) scheduleHandleCheck(handle, delayMs = 0L)
    }

    fun onColorPick(color: HeaderColor) {
        if (!state.value.canEdit) return
        state.update { it.copy(headerColor = color) }
    }

    fun onPhotoPick(uri: Uri?) {
        if (uri != null && state.value.canEdit) state.update { it.copy(pickedPhoto = uri) }
    }

    fun submit() {
        val current = state.value
        if (current.loadingProfile) return
        if (current.created) {
            eventChannel.trySend(ProfileSetupEvent.Done)
            return
        }
        if (!current.canSubmit) return
        state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val uid = authRepository.currentUserIdNow()
            if (uid == null) {
                finishWithMessage(R.string.error_permission)
                return@launch
            }
            val photoUrl = current.pickedPhoto?.let { uri ->
                uploadOnce(uri).getOrElse { error ->
                    finishWithMessage(error.toMessageRes())
                    return@launch
                }.url
            }
            val user = User(
                uid = uid,
                name = current.trimmedName,
                handle = current.handle,
                photoUrl = photoUrl,
                headerColor = current.headerColor,
            )
            userRepository.createProfile(user).fold(
                onSuccess = {
                    state.update { it.copy(saving = false, created = true) }
                    eventChannel.send(ProfileSetupEvent.Done)
                },
                onFailure = { error ->
                    when (error) {
                        // 확인한 뒤 그사이 다른 사람이 차지했으면 아이디 칸에 바로 알린다. 올린 사진은 다시 누를 때 쓴다
                        is HandleTakenException -> state.update { it.copy(saving = false, handleCheck = HandleCheck.Taken) }
                        is InvalidHandleException -> state.update { it.copy(saving = false, handleCheck = HandleCheck.Invalid) }
                        else -> {
                            // 프로필이 안 만들어진 게 확실할 때만 지운다. 연결 끊김 · 한도 초과는 이미 저장됐을 수도 있다
                            if (error is PermissionDeniedException || error is NotFoundException) {
                                discardUploaded()
                            } else {
                                saveOutcomeUnknown = true
                            }
                            finishWithMessage(error.toMessageRes())
                        }
                    }
                },
            )
        }
    }

    /**
     * 시스템 뒤로 가기: ③에는 뒤로 버튼이 없고, 뒤로 가면 로그인을 풀고 시작 화면으로 돌아간다. 나갔으면 true.
     * 프로필을 읽는 중 · 저장 중이거나 이미 만들었으면 아무것도 하지 않고 false.
     * 저장 중에 막는 까닭: 기다리기를 취소해도 Firestore 트랜잭션은 서버에서 커밋될 수 있어,
     * 나가면 '프로필은 있는데 사진은 지워지고 로그아웃된' 상태가 된다.
     */
    fun exit(): Boolean {
        val current = state.value
        if (current.loadingProfile || current.saving || current.created) return false
        checkJob?.cancel()
        discardUploaded()
        authRepository.signOut()
        return true
    }

    override fun onCleared() {
        // 나가기 말고 다른 길로 화면이 사라져도(로그아웃 등) 쓰이지 않은 사진을 남기지 않는다
        if (!state.value.created) discardUploaded()
    }

    private fun scheduleHandleCheck(handle: String, delayMs: Long = handleCheckDelayMs) {
        checkJob?.cancel()
        if (handle.isEmpty()) return
        checkJob = viewModelScope.launch {
            delay(delayMs)
            if (!HandleRules.isValid(handle)) {
                setCheck(handle, HandleCheck.Invalid)
                return@launch
            }
            setCheck(handle, HandleCheck.Checking)
            val result = userRepository.isHandleAvailable(handle).fold(
                onSuccess = { available -> if (available) HandleCheck.Available else HandleCheck.Taken },
                onFailure = { error ->
                    if (error is InvalidHandleException) HandleCheck.Invalid else HandleCheck.Failed(error.toMessageRes())
                },
            )
            setCheck(handle, result)
        }
    }

    // 그사이 아이디를 또 고쳤으면 예전 아이디의 결과는 버린다
    private fun setCheck(handle: String, check: HandleCheck) {
        state.update { if (it.handle == handle) it.copy(handleCheck = check) else it }
    }

    private suspend fun uploadOnce(uri: Uri): Result<LogPhoto> {
        uploaded?.let { (savedUri, photo) -> if (savedUri == uri) return Result.success(photo) }
        // 사진을 바꿨으면 먼저 올린 사진은 더 쓰지 않는다
        discardUploaded()
        return photoRepository.upload(uri).onSuccess { uploaded = uri to it }
    }

    private fun discardUploaded() {
        val photo = uploaded?.second ?: return
        uploaded = null
        if (!saveOutcomeUnknown) cleanupScope.launch { photoRepository.delete(photo) }
    }

    private suspend fun finishWithMessage(@StringRes messageRes: Int) {
        state.update { it.copy(saving = false) }
        eventChannel.send(ProfileSetupEvent.Message(messageRes))
    }

    companion object {
        // 입력을 멈추고 이만큼 지나면 중복 확인을 묻는다
        const val HANDLE_CHECK_DELAY_MS = 500L

        val Factory = myPageViewModelFactory {
            ProfileSetupViewModel(
                it.authRepository,
                it.userRepository,
                it.photoRepository,
                CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            )
        }
    }
}

/** 아이디 칸에서 받을 수 있는 글자만 남긴다(프로필 편집과 같은 규칙). 대문자는 소문자로 바꾼다. */
internal fun cleanHandle(value: String): String =
    HandleRules.normalize(value).filter { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '_' }
        .take(ProfileEditViewModel.HANDLE_MAX_LENGTH)
