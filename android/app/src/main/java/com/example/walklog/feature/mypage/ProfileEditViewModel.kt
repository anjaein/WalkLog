package com.example.walklog.feature.mypage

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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ProfileForm(
    val original: User,
    val name: String = original.name,
    val handle: String = original.handle,
    val headerColor: HeaderColor = original.headerColor,
    val area: String = original.area,
    val pickedPhoto: Uri? = null,
) {
    val trimmedName: String get() = name.trim()
    val trimmedArea: String get() = area.trim()
    val isDirty: Boolean
        get() = trimmedName != original.name || handle != original.handle ||
            headerColor != original.headerColor || trimmedArea != original.area || pickedPhoto != null
    val canSave: Boolean get() = isDirty && trimmedName.isNotEmpty() && handle.isNotEmpty()

    /** 화면에 보일 사진: 새로 고른 사진이 있으면 그것, 없으면 지금 프로필 사진. */
    val previewPhoto: String? get() = pickedPhoto?.toString() ?: original.photoUrl
}

sealed interface ProfileEditUiState {
    data object Loading : ProfileEditUiState
    data object SignedOut : ProfileEditUiState
    data object Missing : ProfileEditUiState
    data class Error(@param:StringRes val messageRes: Int) : ProfileEditUiState
    data class Editing(
        val form: ProfileForm,
        val saving: Boolean = false,
        @param:StringRes val handleError: Int? = null,
    ) : ProfileEditUiState
}

sealed interface ProfileEditEvent {
    data object Saved : ProfileEditEvent
    data class Message(@param:StringRes val messageRes: Int) : ProfileEditEvent
}

class ProfileEditViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val photoRepository: PhotoRepository,
) : ViewModel() {
    private val state = MutableStateFlow<ProfileEditUiState>(ProfileEditUiState.Loading)
    val uiState: StateFlow<ProfileEditUiState> = state.asStateFlow()

    private val eventChannel = Channel<ProfileEditEvent>(Channel.BUFFERED)
    val events: Flow<ProfileEditEvent> = eventChannel.receiveAsFlow()

    init {
        // 편집 중에 서버 값이 바뀌어도 입력이 덮이지 않게 처음 한 번만 읽는다
        viewModelScope.launch {
            val uid = authRepository.currentUserId.first()
            state.value = if (uid == null) {
                ProfileEditUiState.SignedOut
            } else {
                runCatching { userRepository.observeUser(uid).first() }.fold(
                    onSuccess = { user -> user?.let { ProfileEditUiState.Editing(ProfileForm(it)) } ?: ProfileEditUiState.Missing },
                    onFailure = { ProfileEditUiState.Error(it.toMessageRes()) },
                )
            }
        }
    }

    fun onNameChange(value: String) = edit { it.copy(name = value.take(NAME_MAX_LENGTH)) }

    fun onHandleChange(value: String) {
        val cleaned = HandleRules.normalize(value).filter { it in HANDLE_CHARS }.take(HANDLE_MAX_LENGTH)
        updateEditing { it.copy(form = it.form.copy(handle = cleaned), handleError = null) }
    }

    fun onColorPick(color: HeaderColor) = edit { it.copy(headerColor = color) }

    fun onAreaChange(value: String) = edit { it.copy(area = value.take(AREA_MAX_LENGTH)) }

    fun onPhotoPick(uri: Uri?) {
        if (uri != null) edit { it.copy(pickedPhoto = uri) }
    }

    fun save() {
        val editing = state.value as? ProfileEditUiState.Editing ?: return
        val form = editing.form
        if (!form.canSave || editing.saving) return
        if (!HandleRules.isValid(form.handle)) {
            updateEditing { it.copy(handleError = R.string.error_handle_invalid) }
            return
        }
        updateEditing { it.copy(saving = true) }
        viewModelScope.launch {
            val result = runCatching { saveForm(form) }
            result.onSuccess { eventChannel.send(ProfileEditEvent.Saved) }
            result.onFailure { error ->
                val handleError = when (error) {
                    is HandleTakenException -> R.string.error_handle_taken
                    is InvalidHandleException -> R.string.error_handle_invalid
                    else -> null
                }
                updateEditing { it.copy(saving = false, handleError = handleError) }
                if (handleError == null) eventChannel.send(ProfileEditEvent.Message(error.toMessageRes()))
            }
        }
    }

    private suspend fun saveForm(form: ProfileForm) {
        val original = form.original
        // 아이디는 다른 사람과 겹치면 안 돼서 updateProfile 로는 못 바꾸고, 아이디를 차지하는 createProfile 로 바꾼다
        if (form.handle != original.handle) {
            userRepository.createProfile(original.copy(name = form.trimmedName, handle = form.handle)).getOrThrow()
        }
        val uploaded = form.pickedPhoto?.let { photoRepository.upload(it).getOrThrow() }
        userRepository.updateProfile(
            original.copy(
                name = form.trimmedName,
                handle = form.handle,
                headerColor = form.headerColor,
                area = form.trimmedArea,
                photoUrl = uploaded?.url ?: original.photoUrl,
            ),
        ).onFailure { error ->
            // 프로필이 안 바뀐 게 확실할 때만 방금 올린 사진을 지운다. 연결 끊김 · 한도 초과는 이미 저장됐거나 다시 시도할 수 있다
            if (uploaded != null && (error is NotFoundException || error is PermissionDeniedException)) photoRepository.delete(uploaded)
            throw error
        }
        val oldPhoto = original.photoUrl
        if (uploaded != null && oldPhoto != null) photoRepository.delete(LogPhoto(url = oldPhoto))
    }

    private fun edit(change: (ProfileForm) -> ProfileForm) = updateEditing { it.copy(form = change(it.form)) }

    private fun updateEditing(change: (ProfileEditUiState.Editing) -> ProfileEditUiState.Editing) {
        state.update { current -> if (current is ProfileEditUiState.Editing) change(current) else current }
    }

    companion object {
        const val NAME_MAX_LENGTH = 12
        const val HANDLE_MAX_LENGTH = 20
        const val AREA_MAX_LENGTH = 20
        private val HANDLE_CHARS = ('a'..'z').toSet() + ('0'..'9').toSet() + setOf('.', '_')

        val Factory = myPageViewModelFactory {
            ProfileEditViewModel(it.authRepository, it.userRepository, it.photoRepository)
        }
    }
}
