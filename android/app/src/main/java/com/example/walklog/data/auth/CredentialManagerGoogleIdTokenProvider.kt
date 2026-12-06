package com.example.walklog.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.walklog.data.DataException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.SignInCancelledException
import com.example.walklog.data.suspendRunCatching
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** [webClientId]는 google-services 플러그인이 만드는 R.string.default_web_client_id(웹 OAuth 클라이언트)다. */
class CredentialManagerGoogleIdTokenProvider(private val webClientId: String) : GoogleIdTokenProvider {

    override suspend fun requestIdToken(activityContext: Context): Result<String> = suspendRunCatching {
        // 'Google로 계속하기' 버튼을 눌러 부르는 흐름이라, 저장된 계정만 보여 주는 GetGoogleIdOption 대신 계정 추가까지 되는 버튼용 옵션을 쓴다
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        } catch (e: GetCredentialException) {
            throw credentialFailureFor(e) ?: e
        }
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw InvalidCredentialsException()
        }
        try {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } catch (e: GoogleIdTokenParsingException) {
            throw InvalidCredentialsException(e)
        }
    }
}

/** 종류를 알 수 있는 Credential Manager 실패. null 이면 [suspendRunCatching]이 원인 사슬을 보고 네트워크 · 알 수 없음으로 바꾼다. */
internal fun credentialFailureFor(e: GetCredentialException): DataException? = when (e) {
    is GetCredentialCancellationException -> SignInCancelledException(e)
    // 고를 수 있는 Google 계정이 없음
    is NoCredentialException -> InvalidCredentialsException(e)
    else -> null
}
