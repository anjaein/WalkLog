package com.example.walklog.feature.auth.login

import android.content.Context
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.auth.GoogleIdTokenProvider
import com.example.walklog.data.model.User
import com.example.walklog.data.onboarding.OnboardingRepository
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** 가짜 Repository 가 바로 끝나므로, 바로 실행되는 scope 로 돌리면 ViewModel 동작이 호출 안에서 끝난다. */
internal fun immediateScope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

/** 이미 보낸 이벤트 하나. 보낸 게 없으면 null. */
internal fun Flow<LoginEvent>.firstOrNullNow(): LoginEvent? = runBlocking { withTimeoutOrNull(EVENT_WAIT_MS) { first() } }

private const val EVENT_WAIT_MS = 200L

internal class FakeAuthRepository : AuthRepository {
    var signInResult: Result<String> = Result.success(UID)
    var signUpResult: Result<String> = Result.success(UID)
    var googleResult: Result<String> = Result.success(UID)
    var resetResult: Result<Unit> = Result.success(Unit)

    val signInCalls = mutableListOf<Pair<String, String>>()
    val signUpCalls = mutableListOf<Pair<String, String>>()
    val googleTokens = mutableListOf<String>()
    val resetEmails = mutableListOf<String>()
    var signOutCount = 0
    var currentUid: String? = null

    override val currentUserId: Flow<String?> = MutableStateFlow(null)

    override fun currentUserIdNow(): String? = currentUid

    override suspend fun signUpWithEmail(email: String, password: String): Result<String> {
        signUpCalls += email to password
        return signUpResult
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<String> {
        signInCalls += email to password
        return signInResult
    }

    override suspend fun signInWithGoogle(idToken: String): Result<String> {
        googleTokens += idToken
        return googleResult
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        resetEmails += email
        return resetResult
    }

    override fun signOut() {
        signOutCount++
    }

    override suspend fun deleteAccount(): Result<Unit> = error("unused")

    companion object {
        const val UID = "u1"
    }
}

internal class FakeUserRepository : UserRepository {
    var user: User? = null
    var failure: Exception? = null

    // 서버가 답하지 않는 것처럼 프로필 읽기를 멈춰 둔다
    var hang = false
    val observed = mutableListOf<String>()

    override fun observeUser(uid: String): Flow<User?> = flow {
        observed += uid
        if (hang) awaitCancellation()
        failure?.let { throw it }
        emit(user)
    }

    override suspend fun isHandleAvailable(handle: String): Result<Boolean> = Result.success(true)

    override suspend fun createProfile(user: User): Result<Unit> = Result.success(Unit)

    override suspend fun updateProfile(user: User): Result<Unit> = Result.success(Unit)
}

internal class FakeGoogleIdTokenProvider(var result: Result<String> = Result.success("token")) : GoogleIdTokenProvider {
    override suspend fun requestIdToken(activityContext: Context): Result<String> = result
}

internal class FakeOnboardingRepository : OnboardingRepository {
    val finished = mutableSetOf<String>()

    override suspend fun isFinished(uid: String): Boolean = uid in finished

    override fun markFinished(uid: String) {
        finished += uid
    }
}

internal class FakePermissionRepository(
    var access: LocationAccess = LocationAccess.NONE,
    var background: Boolean = false,
    val granted: MutableSet<String> = mutableSetOf(),
) : PermissionRepository {
    override fun isGranted(permission: String): Boolean = permission in granted

    override fun locationAccess(): LocationAccess = access

    override fun hasBackgroundLocation(): Boolean = background

    var locationRequested = false

    override fun wasLocationRequested(): Boolean = locationRequested

    override fun markLocationRequested() {
        locationRequested = true
    }
}
