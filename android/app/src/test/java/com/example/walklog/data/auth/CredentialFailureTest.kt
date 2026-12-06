package com.example.walklog.data.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.SignInCancelledException
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialFailureTest {
    @Test
    fun closingTheAccountPickerIsCancellation() {
        assertTrue(credentialFailureFor(GetCredentialCancellationException()) is SignInCancelledException)
    }

    @Test
    fun noGoogleAccountIsAFailedSignIn() {
        assertTrue(credentialFailureFor(NoCredentialException()) is InvalidCredentialsException)
    }

    @Test
    fun otherCredentialFailuresAreLeftToTheCommonMapping() {
        assertNull(credentialFailureFor(GetCredentialUnknownException()))
    }
}
