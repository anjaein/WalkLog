package com.example.walklog.feature.auth.login

import com.example.walklog.R
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.InvalidEmailException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.model.User
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailLoginViewModelTest {
    private val auth = FakeAuthRepository()
    private val users = FakeUserRepository()
    private val viewModel = EmailLoginViewModel(auth, users, immediateScope())

    private fun fill(email: String, password: String) {
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
    }

    @Test
    fun nextNeedsBothFieldsButNoPasswordRule() {
        assertFalse(viewModel.uiState.value.canSubmit)
        fill("seokdu@walklog.kr", "")
        assertFalse(viewModel.uiState.value.canSubmit)
        // 예전 계정 보호: 로그인은 가입 규칙(8자 · 숫자)으로 막지 않는다
        fill("seokdu@walklog.kr", "a")
        assertTrue(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun malformedEmailIsCaughtBeforeAskingFirebase() {
        fill("seokdu@walklog", "walklog2")

        viewModel.submit()

        assertEquals(R.string.onboarding_email_invalid, viewModel.uiState.value.emailError)
        assertFalse(viewModel.uiState.value.canSubmit)
        assertTrue(auth.signInCalls.isEmpty())

        viewModel.onEmailChange("seokdu@walklog.kr")
        assertNull(viewModel.uiState.value.emailError)
    }

    @Test
    fun signInWithProfileFinishesOnboarding() {
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        fill("  seokdu@walklog.kr ", "walklog2")

        viewModel.submit()

        assertEquals(LoginEvent.SignedIn(AfterSignIn.DONE), viewModel.events.firstOrNullNow())
        assertEquals("seokdu@walklog.kr" to "walklog2", auth.signInCalls.single())
        assertEquals(FakeAuthRepository.UID, users.observed.single())
    }

    @Test
    fun signInWithoutProfileGoesToProfileStep() {
        fill("new@walklog.kr", "walklog2")

        viewModel.submit()

        assertEquals(LoginEvent.SignedIn(AfterSignIn.PROFILE), viewModel.events.firstOrNullNow())
    }

    @Test
    fun wrongPasswordShowsCredentialsMessage() {
        auth.signInResult = Result.failure(InvalidCredentialsException())
        fill("seokdu@walklog.kr", "nope")

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(R.string.onboarding_login_failed, state.formError)
        assertFalse(state.busy)
        assertNull(viewModel.events.firstOrNullNow())

        viewModel.onPasswordChange("walklog2")
        assertNull(viewModel.uiState.value.formError)
    }

    @Test
    fun firebaseEmailRejectionMarksTheEmailField() {
        auth.signInResult = Result.failure(InvalidEmailException())
        fill("seokdu@walklog.kr", "walklog2")

        viewModel.submit()

        assertEquals(R.string.onboarding_email_invalid, viewModel.uiState.value.emailError)
    }

    @Test
    fun otherFailuresUseCommonErrorMessages() {
        auth.signInResult = Result.failure(NetworkException(null))
        fill("seokdu@walklog.kr", "walklog2")

        viewModel.submit()

        assertEquals(R.string.error_network, viewModel.uiState.value.formError)
    }

    @Test
    fun profileLookupFailureSignsOutAgain() {
        users.failure = NetworkException(null)
        fill("seokdu@walklog.kr", "walklog2")

        viewModel.submit()

        assertEquals(1, auth.signOutCount)
        assertEquals(R.string.error_network, viewModel.uiState.value.formError)
        assertNull(viewModel.events.firstOrNullNow())
    }

    @Test
    fun leavingDuringProfileCheckSignsOut() {
        val scope = immediateScope()
        val leaving = EmailLoginViewModel(auth, users, scope)
        users.hang = true
        leaving.onEmailChange("seokdu@walklog.kr")
        leaving.onPasswordChange("walklog2")

        leaving.submit()
        assertEquals(0, auth.signOutCount)
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }

        assertEquals(1, auth.signOutCount)
    }

    @Test
    fun passwordResetNeedsAValidEmail() {
        viewModel.onEmailChange("seokdu")

        viewModel.sendPasswordReset()

        assertEquals(R.string.onboarding_email_invalid, viewModel.uiState.value.emailError)
        assertTrue(auth.resetEmails.isEmpty())
    }

    @Test
    fun passwordResetReportsTheResult() {
        viewModel.onEmailChange("seokdu@walklog.kr ")

        viewModel.sendPasswordReset()

        assertEquals("seokdu@walklog.kr", auth.resetEmails.single())
        assertEquals(LoginEvent.Message(R.string.onboarding_reset_sent), viewModel.events.firstOrNullNow())

        auth.resetResult = Result.failure(InvalidCredentialsException())
        viewModel.sendPasswordReset()
        assertEquals(LoginEvent.Message(R.string.onboarding_reset_no_account), viewModel.events.firstOrNullNow())
        assertFalse(viewModel.uiState.value.sendingReset)
    }
}
