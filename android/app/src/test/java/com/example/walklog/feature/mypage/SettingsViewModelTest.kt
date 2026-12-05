package com.example.walklog.feature.mypage

import com.example.walklog.R
import com.example.walklog.data.NetworkException
import com.example.walklog.data.RecentLoginRequiredException
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.language.AppLanguage
import com.example.walklog.data.language.LanguageRepository
import com.example.walklog.feature.auth.login.FakeUserRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {
    // Unconfined 라 launch 가 바로 돌고, 가짜 저장소가 멈추지 않으면 함수가 끝날 때 결과까지 나와 있다
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val auth = FakeAuthRepository()
    private val language = FakeLanguageRepository()
    private val viewModel = SettingsViewModel(auth, FakeUserRepository(), language, scope)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun setLanguageSavesAndShowsChoice() {
        scope.launch { viewModel.uiState.collect {} }

        viewModel.setLanguage(AppLanguage.ENGLISH)

        assertEquals(AppLanguage.ENGLISH, language.current())
        assertEquals(AppLanguage.ENGLISH, (viewModel.uiState.value as SettingsUiState.Ready).language)
    }

    @Test
    fun refreshLanguageReadsChangeMadeOutsideApp() {
        scope.launch { viewModel.uiState.collect {} }

        language.set(AppLanguage.KOREAN)
        viewModel.refreshLanguage()

        assertEquals(AppLanguage.KOREAN, (viewModel.uiState.value as SettingsUiState.Ready).language)
    }

    @Test
    fun repeatCallsWhileDeletingAreIgnored() {
        val pending = CompletableDeferred<Result<Unit>>()
        auth.pendingDelete = pending

        viewModel.deleteAccount()
        viewModel.deleteAccount()

        assertTrue(viewModel.isDeletingAccount.value)
        assertEquals(1, auth.deleteCalls)
        pending.complete(Result.success(Unit))
    }

    @Test
    fun successEmitsAccountDeletedAndStaysDeleting() {
        viewModel.deleteAccount()

        assertEquals(SettingsEvent.AccountDeleted, viewModel.events.firstOrNullNow())
        assertTrue(viewModel.isDeletingAccount.value)
    }

    @Test
    fun recentLoginRequiredEmitsEventAndResetsFlag() {
        auth.deleteResult = Result.failure(RecentLoginRequiredException())

        viewModel.deleteAccount()

        assertEquals(SettingsEvent.RecentLoginRequired, viewModel.events.firstOrNullNow())
        assertFalse(viewModel.isDeletingAccount.value)
        assertNull(viewModel.messages.firstOrNullNow())
    }

    @Test
    fun otherFailureShowsMessageAndAllowsRetry() {
        auth.deleteResult = Result.failure(NetworkException(null))

        viewModel.deleteAccount()

        assertEquals(R.string.error_network, viewModel.messages.firstOrNullNow())
        assertFalse(viewModel.isDeletingAccount.value)
        assertNull(viewModel.events.firstOrNullNow())

        viewModel.deleteAccount()
        assertEquals(2, auth.deleteCalls)
    }
}

private fun <T> Flow<T>.firstOrNullNow(): T? = runBlocking { withTimeoutOrNull(EVENT_WAIT_MS) { first() } }

private const val EVENT_WAIT_MS = 200L

private class FakeAuthRepository : AuthRepository {
    var deleteResult: Result<Unit> = Result.success(Unit)
    var pendingDelete: CompletableDeferred<Result<Unit>>? = null
    var deleteCalls = 0

    override val currentUserId: Flow<String?> = MutableStateFlow("u1")
    override fun currentUserIdNow(): String? = "u1"
    override suspend fun signUpWithEmail(email: String, password: String): Result<String> = error("unused")
    override suspend fun signInWithEmail(email: String, password: String): Result<String> = error("unused")
    override suspend fun signInWithGoogle(idToken: String): Result<String> = error("unused")
    override suspend fun sendPasswordReset(email: String): Result<Unit> = error("unused")
    override fun signOut() = Unit

    override suspend fun deleteAccount(): Result<Unit> {
        deleteCalls++
        return pendingDelete?.await() ?: deleteResult
    }
}

private class FakeLanguageRepository : LanguageRepository {
    private var language = AppLanguage.SYSTEM
    override fun current() = language
    override fun set(language: AppLanguage) {
        this.language = language
    }
}
