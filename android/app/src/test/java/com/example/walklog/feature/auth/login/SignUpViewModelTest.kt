package com.example.walklog.feature.auth.login

import com.example.walklog.R
import com.example.walklog.data.EmailAlreadyInUseException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.WeakPasswordException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignUpViewModelTest {
    private val auth = FakeAuthRepository()
    private val viewModel = SignUpViewModel(auth, immediateScope())

    private fun fill(email: String, password: String) {
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
    }

    @Test
    fun passwordRuleIsEightCharactersWithADigit() {
        assertFalse(AuthFormRules.isNewPasswordValid("walklog"))
        assertFalse(AuthFormRules.isNewPasswordValid("walk123"))
        assertFalse(AuthFormRules.isNewPasswordValid("walklogs!"))
        assertTrue(AuthFormRules.isNewPasswordValid("walklog2"))
        assertTrue(AuthFormRules.isNewPasswordValid("12345678"))
    }

    @Test
    fun emailFormat() {
        assertTrue(AuthFormRules.isEmailValid("seokdu@walklog.kr"))
        assertTrue(AuthFormRules.isEmailValid(" seokdu@walklog.kr "))
        assertFalse(AuthFormRules.isEmailValid("seokdu@walklog"))
        assertFalse(AuthFormRules.isEmailValid("seokdu walklog.kr"))
        assertFalse(AuthFormRules.isEmailValid("@walklog.kr"))
        assertFalse(AuthFormRules.isEmailValid("seokdu@walklog.k"))
    }

    @Test
    fun buttonWaitsForThePasswordRule() {
        fill("seokdu@walklog.kr", "walklog")
        assertFalse(viewModel.uiState.value.canSubmit)

        viewModel.submit()
        assertTrue(auth.signUpCalls.isEmpty())

        viewModel.onPasswordChange("walklog2")
        assertTrue(viewModel.uiState.value.canSubmit)
    }

    @Test
    fun malformedEmailIsCaughtBeforeAskingFirebase() {
        fill("seokdu@walklog", "walklog2")

        viewModel.submit()

        assertEquals(R.string.onboarding_email_invalid, viewModel.uiState.value.emailError)
        assertTrue(auth.signUpCalls.isEmpty())
    }

    @Test
    fun newAccountGoesToProfileStep() {
        fill(" new@walklog.kr", "walklog2")

        viewModel.submit()

        assertEquals("new@walklog.kr" to "walklog2", auth.signUpCalls.single())
        assertEquals(LoginEvent.SignedIn(AfterSignIn.PROFILE), viewModel.events.firstOrNullNow())
    }

    @Test
    fun takenEmailMarksTheEmailField() {
        auth.signUpResult = Result.failure(EmailAlreadyInUseException())
        fill("seokdu@walklog.kr", "walklog2")

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(R.string.onboarding_email_in_use, state.emailError)
        assertFalse(state.busy)
        assertNull(viewModel.events.firstOrNullNow())
    }

    @Test
    fun failuresBecomeFormMessages() {
        auth.signUpResult = Result.failure(WeakPasswordException())
        fill("seokdu@walklog.kr", "walklog2")
        viewModel.submit()
        assertEquals(R.string.onboarding_password_weak, viewModel.uiState.value.formError)

        auth.signUpResult = Result.failure(TooManyRequestsException())
        viewModel.submit()
        assertEquals(R.string.error_too_many, viewModel.uiState.value.formError)
    }
}
