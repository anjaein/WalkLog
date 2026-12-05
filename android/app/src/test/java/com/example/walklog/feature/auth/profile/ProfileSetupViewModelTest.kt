package com.example.walklog.feature.auth.profile

import android.net.Uri
import com.example.walklog.R
import com.example.walklog.data.HandleTakenException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.User
import com.example.walklog.data.photo.PhotoRepository
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSetupViewModelTest {
    // Unconfined 라 launch 가 바로 돌고, 가짜 저장소가 멈추지 않으면 함수가 끝날 때 결과까지 나와 있다
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val auth = FakeAuthRepository(uid = "u1")
    private val users = FakeUserRepository()
    private val photos = FakePhotoRepository()
    private val viewModel = ProfileSetupViewModel(auth, users, photos, scope, handleCheckDelayMs = 0L)

    @After
    fun tearDown() = scope.cancel()

    private fun fillValidForm() {
        viewModel.onNameChange("석두")
        viewModel.onHandleChange("seokdu.walks")
    }

    @Test
    fun startsEmptyAndCannotSubmit() {
        val state = viewModel.uiState.value
        assertEquals("", state.name)
        assertEquals("", state.handle)
        assertEquals(HandleCheck.Idle, state.handleCheck)
        assertFalse(state.canSubmit)
    }

    @Test
    fun handleInputIsLowercasedAndStripped() {
        viewModel.onHandleChange(" Seokdu-Walks!_1 ")
        assertEquals("seokduwalks_1", viewModel.uiState.value.handle)
    }

    @Test
    fun nameIsCutAtMaxLength() {
        viewModel.onNameChange("가나다라마바사아자차카타파하")
        assertEquals(12, viewModel.uiState.value.name.length)
    }

    @Test
    fun availableHandleWithNameEnablesNext() {
        fillValidForm()
        assertEquals(HandleCheck.Available, viewModel.uiState.value.handleCheck)
        assertTrue(viewModel.uiState.value.canSubmit)
        assertEquals(listOf("seokdu.walks"), users.checkedHandles)
    }

    @Test
    fun blankNameKeepsNextOff() {
        viewModel.onNameChange("   ")
        viewModel.onHandleChange("seokdu.walks")
        assertEquals(HandleCheck.Available, viewModel.uiState.value.handleCheck)
        assertFalse(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun invalidHandleIsNotSentToServer() {
        viewModel.onNameChange("석두")
        viewModel.onHandleChange("ab")
        assertEquals(HandleCheck.Invalid, viewModel.uiState.value.handleCheck)
        assertFalse(viewModel.uiState.value.canSubmit)
        assertTrue(users.checkedHandles.isEmpty())
    }

    @Test
    fun takenHandleKeepsNextOff() {
        users.takenHandles += "seokdu.walks"
        fillValidForm()
        assertEquals(HandleCheck.Taken, viewModel.uiState.value.handleCheck)
        assertFalse(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun checkFailureShowsMessageAndRetryWorks() {
        users.availabilityFailure = NetworkException(null)
        fillValidForm()
        assertEquals(HandleCheck.Failed(R.string.error_network), viewModel.uiState.value.handleCheck)

        users.availabilityFailure = null
        viewModel.retryHandleCheck()
        assertEquals(HandleCheck.Available, viewModel.uiState.value.handleCheck)
    }

    @Test
    fun showsCheckingWhileServerAnswers() {
        val answer = CompletableDeferred<Boolean>()
        users.pendingAnswer = answer
        fillValidForm()
        assertEquals(HandleCheck.Checking, viewModel.uiState.value.handleCheck)
        assertFalse(viewModel.uiState.value.canSubmit)

        answer.complete(true)
        assertEquals(HandleCheck.Available, viewModel.uiState.value.handleCheck)
    }

    @Test
    fun editingHandleDropsOldAnswer() {
        val answer = CompletableDeferred<Boolean>()
        users.pendingAnswer = answer
        fillValidForm()
        users.pendingAnswer = null
        users.takenHandles += "seokdu.walk"
        viewModel.onHandleChange("seokdu.walk")
        answer.complete(true)

        assertEquals("seokdu.walk", viewModel.uiState.value.handle)
        assertEquals(HandleCheck.Taken, viewModel.uiState.value.handleCheck)
    }

    @Test
    fun editingHandleResetsCheckUntilPause() {
        val slowScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val slow = ProfileSetupViewModel(auth, users, photos, slowScope, handleCheckDelayMs = 60_000L)
        slow.onHandleChange("seokdu")
        assertEquals(HandleCheck.Idle, slow.uiState.value.handleCheck)
        assertTrue(users.checkedHandles.isEmpty())
        slowScope.cancel()
    }

    @Test
    fun submitCreatesProfileForSignedInUser() = runBlocking {
        fillValidForm()
        viewModel.onColorPick(HeaderColor.MINT)
        viewModel.submit()

        assertEquals(ProfileSetupEvent.Done, withTimeout(1_000) { viewModel.events.first() })
        val created = users.created.single()
        assertEquals("u1", created.uid)
        assertEquals("석두", created.name)
        assertEquals("seokdu.walks", created.handle)
        assertEquals(HeaderColor.MINT, created.headerColor)
        assertNull(created.photoUrl)
        assertTrue(photos.uploads.isEmpty())
    }

    @Test
    fun submitTrimsName() {
        viewModel.onNameChange("  석두 ")
        viewModel.onHandleChange("seokdu.walks")
        viewModel.submit()
        assertEquals("석두", users.created.single().name)
    }

    @Test
    fun handleTakenOnSubmitMarksHandleField() {
        fillValidForm()
        users.createFailure = HandleTakenException("seokdu.walks")
        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(HandleCheck.Taken, state.handleCheck)
        assertFalse(state.saving)
        assertFalse(state.canSubmit)
    }

    @Test
    fun otherFailureOnSubmitShowsMessage() = runBlocking {
        fillValidForm()
        users.createFailure = NetworkException(null)
        viewModel.submit()

        assertEquals(ProfileSetupEvent.Message(R.string.error_network), withTimeout(1_000) { viewModel.events.first() })
        assertFalse(viewModel.uiState.value.saving)
        assertTrue(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun signedOutSubmitShowsPermissionMessage() = runBlocking {
        auth.uid = null
        fillValidForm()
        viewModel.submit()

        assertEquals(ProfileSetupEvent.Message(R.string.error_permission), withTimeout(1_000) { viewModel.events.first() })
        assertTrue(users.created.isEmpty())
    }

    @Test
    fun submitIsIgnoredBeforeHandleIsChecked() {
        viewModel.onNameChange("석두")
        viewModel.submit()
        assertTrue(users.created.isEmpty())
    }

    @Test
    fun exitSignsOut() {
        assertTrue(viewModel.exit())
        assertEquals(1, auth.signOutCount)
    }

    @Test
    fun successClearsSavingAndLocksForm() = runBlocking {
        fillValidForm()
        viewModel.submit()
        assertEquals(ProfileSetupEvent.Done, withTimeout(1_000) { viewModel.events.first() })

        val state = viewModel.uiState.value
        assertFalse(state.saving)
        assertTrue(state.created)
        assertFalse(state.canEdit)

        viewModel.onNameChange("다른 이름")
        assertEquals("석두", viewModel.uiState.value.name)
    }

    @Test
    fun nextAfterComingBackFromLocationStepOnlyMovesOn() = runBlocking {
        fillValidForm()
        viewModel.submit()
        assertEquals(ProfileSetupEvent.Done, withTimeout(1_000) { viewModel.events.first() })

        // ④에서 뒤로 돌아와 '다음'을 다시 누르면 프로필은 그대로 두고 ④로만 간다
        assertTrue(viewModel.uiState.value.canSubmit)
        viewModel.submit()
        assertEquals(ProfileSetupEvent.Done, withTimeout(1_000) { viewModel.events.first() })
        assertEquals(1, users.created.size)
    }

    @Test
    fun existingProfileIsFilledAndNextOnlyMovesOn() = runBlocking {
        // 앱을 ④부터 열고 뒤로 와서 ③을 새로 그렸다: 이미 있는 프로필을 채우고, '다음'은 다시 만들지 않고 ④로 간다
        users.existing = User(uid = "u1", name = "석두", handle = "seokdu.walks", photoUrl = null, headerColor = HeaderColor.COBALT)
        val reopened = ProfileSetupViewModel(auth, users, photos, scope, handleCheckDelayMs = 0L)

        val state = reopened.uiState.value
        assertEquals("석두", state.name)
        assertEquals("seokdu.walks", state.handle)
        assertTrue(state.created)
        assertTrue(state.canSubmit)
        reopened.submit()
        assertEquals(ProfileSetupEvent.Done, withTimeout(1_000) { reopened.events.first() })
        assertEquals(0, users.created.size)
    }

    @Test
    fun backAndNextAreIgnoredWhileLoadingProfile() = runBlocking {
        val answer = CompletableDeferred<User?>()
        users.pendingUser = answer
        val reopened = ProfileSetupViewModel(auth, users, photos, scope, handleCheckDelayMs = 0L)

        val loading = reopened.uiState.value
        assertTrue(loading.loadingProfile)
        assertFalse(loading.canEdit)
        assertFalse(loading.canSubmit)
        // 읽는 중에 시스템 뒤로 가기를 눌러도 로그아웃하지 않는다
        assertFalse(reopened.exit())
        assertEquals(0, auth.signOutCount)
        reopened.submit()
        assertNull(withTimeoutOrNull(100) { reopened.events.first() })

        answer.complete(User(uid = "u1", name = "석두", handle = "seokdu.walks", photoUrl = null, headerColor = HeaderColor.COBALT))
        val loaded = reopened.uiState.value
        assertFalse(loaded.loadingProfile)
        assertTrue(loaded.created)
        assertTrue(loaded.canSubmit)
        assertEquals(0, users.created.size)
    }

    @Test
    fun newAccountUnlocksAfterLoadingFindsNoProfile() {
        val answer = CompletableDeferred<User?>()
        users.pendingUser = answer
        val fresh = ProfileSetupViewModel(auth, users, photos, scope, handleCheckDelayMs = 0L)
        fresh.onNameChange("석두")
        assertEquals("", fresh.uiState.value.name)

        answer.complete(null)
        val state = fresh.uiState.value
        assertFalse(state.loadingProfile)
        assertFalse(state.created)
        assertTrue(state.canEdit)
        assertTrue(fresh.exit())
        assertEquals(1, auth.signOutCount)
    }

    @Test
    fun backAfterCreatingDoesNotSignOut() {
        fillValidForm()
        viewModel.submit()

        assertFalse(viewModel.exit())
        assertEquals(0, auth.signOutCount)
        assertEquals("u1", auth.uid)
    }

    @Test
    fun inputIsLockedWhileSaving() {
        val answer = CompletableDeferred<Unit>()
        users.pendingCreate = answer
        fillValidForm()
        viewModel.submit()
        assertTrue(viewModel.uiState.value.saving)

        viewModel.onNameChange("다른 이름")
        viewModel.onHandleChange("other.walks")
        viewModel.onColorPick(HeaderColor.LEMON)
        val state = viewModel.uiState.value
        assertEquals("석두", state.name)
        assertEquals("seokdu.walks", state.handle)
        assertEquals(HeaderColor.COBALT, state.headerColor)
        assertFalse(state.canEdit)

        answer.complete(Unit)
        assertTrue(viewModel.uiState.value.created)
    }

    @Test
    fun backWhileSavingIsIgnored() {
        val answer = CompletableDeferred<Unit>()
        users.pendingCreate = answer
        fillValidForm()
        viewModel.submit()

        // 트랜잭션은 취소해도 서버에서 커밋될 수 있어서, 저장 중에는 나가지도 로그아웃하지도 않는다
        assertFalse(viewModel.exit())
        assertEquals(0, auth.signOutCount)

        answer.complete(Unit)
        assertTrue(viewModel.uiState.value.created)
        assertEquals(1, users.created.size)
    }

    @Test
    fun exitAfterUncertainFailureStillSignsOut() {
        fillValidForm()
        users.createFailure = NetworkException(null)
        viewModel.submit()

        assertFalse(viewModel.uiState.value.saving)
        assertTrue(viewModel.exit())
        assertEquals(1, auth.signOutCount)
    }

    @Test
    fun initialIsFirstLetterOfTrimmedName() {
        assertEquals("석", ProfileSetupUiState(name = " 석두").initial)
        assertNull(ProfileSetupUiState(name = "  ").initial)
        assertEquals("🐾", ProfileSetupUiState(name = "🐾발자국").initial)
    }
}

private class FakeAuthRepository(var uid: String?) : AuthRepository {
    var signOutCount = 0
    override val currentUserId: Flow<String?> get() = MutableStateFlow(uid)
    override fun currentUserIdNow(): String? = uid
    override suspend fun signUpWithEmail(email: String, password: String): Result<String> = error("unused")
    override suspend fun signInWithEmail(email: String, password: String): Result<String> = error("unused")
    override suspend fun signInWithGoogle(idToken: String): Result<String> = error("unused")
    override suspend fun sendPasswordReset(email: String): Result<Unit> = error("unused")
    override fun signOut() {
        signOutCount++
        uid = null
    }
    override suspend fun deleteAccount(): Result<Unit> = error("unused")
}

private class FakeUserRepository : UserRepository {
    val takenHandles = mutableSetOf<String>()
    val checkedHandles = mutableListOf<String>()
    val created = mutableListOf<User>()
    var availabilityFailure: Exception? = null
    var createFailure: Exception? = null
    var pendingAnswer: CompletableDeferred<Boolean>? = null
    var pendingCreate: CompletableDeferred<Unit>? = null

    var existing: User? = null

    // 있으면 프로필 읽기가 이것이 끝날 때까지 멈춘다
    var pendingUser: CompletableDeferred<User?>? = null

    override fun observeUser(uid: String): Flow<User?> = flow { emit(pendingUser?.await() ?: existing) }

    override suspend fun isHandleAvailable(handle: String): Result<Boolean> {
        checkedHandles += handle
        availabilityFailure?.let { return Result.failure(it) }
        pendingAnswer?.let { return Result.success(it.await()) }
        return Result.success(handle !in takenHandles)
    }

    override suspend fun createProfile(user: User): Result<Unit> {
        pendingCreate?.await()
        createFailure?.let { return Result.failure(it) }
        created += user
        return Result.success(Unit)
    }

    override suspend fun updateProfile(user: User): Result<Unit> = error("unused")
}

private class FakePhotoRepository : PhotoRepository {
    val uploads = mutableListOf<Uri>()
    override suspend fun upload(uri: Uri): Result<LogPhoto> {
        uploads += uri
        return Result.success(LogPhoto(url = "https://example.com/p.jpg"))
    }

    override suspend fun delete(photo: LogPhoto): Result<Unit> = Result.success(Unit)
}
