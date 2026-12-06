package com.example.walklog.data.auth

import android.content.Context
import com.example.walklog.data.DataException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.SignInCancelledException
import com.example.walklog.data.UnknownDataException

/**
 * Google 계정 고르기 창을 띄워 Firebase 로그인에 넘길 ID 토큰을 받는다. 받은 토큰은 [AuthRepository.signInWithGoogle]에 넘긴다.
 * 실패는 [DataException]이다. 사용자가 창을 닫으면 [SignInCancelledException], 토큰이 아닌 값이 오면 [InvalidCredentialsException],
 * 네트워크가 안 되면 [NetworkException], 그 밖(기기에 Google Play 서비스가 없음 등)은 [UnknownDataException].
 */
interface GoogleIdTokenProvider {
    /** [activityContext]는 창을 띄울 Activity 여야 한다(Application context 는 안 된다). 붙잡아 두지 않는다. */
    suspend fun requestIdToken(activityContext: Context): Result<String>
}
