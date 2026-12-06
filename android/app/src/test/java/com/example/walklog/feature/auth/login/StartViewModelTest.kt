package com.example.walklog.feature.auth.login

import com.example.walklog.R
import com.example.walklog.data.EmailAlreadyInUseException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.SignInCancelledException
import com.example.walklog.data.model.User
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StartViewModelTest {
    private val auth = FakeAuthRepository()
    private val users = FakeUserRepository()
    private val viewModel = StartViewModel(auth, users, FakeGoogleIdTokenProvider(), immediateScope())

    @Test
    fun cancelledGooglePickerIsSilent() {
        viewModel.signInWithGoogle { Result.failure(SignInCancelledException()) }

        assertNull(viewModel.events.firstOrNullNow())
        assertFalse(viewModel.uiState.value.busy)
        assertTrue(auth.googleTokens.isEmpty())
        assertEquals(0, auth.signOutCount)
    }

    @Test
    fun googleTokenSignsInAndExistingProfileFinishes() {
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")

        viewModel.signInWithGoogle { Result.success("id-token") }

        assertEquals("id-token", auth.googleTokens.single())
        assertEquals(LoginEvent.SignedIn(AfterSignIn.DONE), viewModel.events.firstOrNullNow())
        // ③에서 로그아웃하고 돌아오면 다시 누를 수 있어야 한다
        assertFalse(viewModel.uiState.value.busy)
    }

    @Test
    fun firstGoogleSignInGoesToProfileStep() {
        viewModel.signInWithGoogle { Result.success("id-token") }

        assertEquals(LoginEvent.SignedIn(AfterSignIn.PROFILE), viewModel.events.firstOrNullNow())
    }

    @Test
    fun rejectedGoogleSignInShowsMessage() {
        auth.googleResult = Result.failure(InvalidCredentialsException())

        viewModel.signInWithGoogle { Result.success("id-token") }

        assertEquals(LoginEvent.Message(R.string.onboarding_google_failed), viewModel.events.firstOrNullNow())
        assertFalse(viewModel.uiState.value.busy)
        assertEquals(0, auth.signOutCount)
    }

    @Test
    fun profileLookupFailureSignsOutAgain() {
        users.failure = NetworkException(null)

        viewModel.signInWithGoogle { Result.success("id-token") }

        assertEquals(1, auth.signOutCount)
        assertEquals(LoginEvent.Message(R.string.error_network), viewModel.events.firstOrNullNow())
    }

    @Test
    fun leavingDuringProfileCheckSignsOut() {
        val scope = immediateScope()
        val leaving = StartViewModel(auth, users, FakeGoogleIdTokenProvider(), scope)
        users.hang = true

        leaving.signInWithGoogle { Result.success("id-token") }
        assertEquals(0, auth.signOutCount)
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }

        assertEquals(1, auth.signOutCount)
    }

    @Test
    fun leavingGooglePickerDoesNotSignOut() {
        val scope = immediateScope()
        val leaving = StartViewModel(auth, users, FakeGoogleIdTokenProvider(), scope)

        leaving.signInWithGoogle { awaitCancellation() }
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }

        assertEquals(0, auth.signOutCount)
    }

    @Test
    fun googleFailureMessages() {
        assertNull(googleFailureMessage(SignInCancelledException()))
        assertEquals(R.string.onboarding_google_failed, googleFailureMessage(InvalidCredentialsException()))
        assertEquals(R.string.onboarding_google_email_in_use, googleFailureMessage(EmailAlreadyInUseException()))
        assertEquals(R.string.error_network, googleFailureMessage(NetworkException(null)))
        assertEquals(R.string.error_unknown, googleFailureMessage(IllegalStateException()))
    }
}
