package com.example.walklog.data.auth

import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.RecentLoginRequiredException
import com.example.walklog.data.log.finishEvenIfCancelled
import com.example.walklog.data.mapDataErrors
import com.example.walklog.data.recording.WalkRecordingRepository
import com.example.walklog.data.suspendRunCatching
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val accountDataCleaner: AccountDataCleaner,
    // 기록 저장소는 처음 쓸 때 만들어지도록 로그아웃할 때에만 꺼낸다
    private val walkRecordings: () -> WalkRecordingRepository,
) : AuthRepository {

    override val currentUserId: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged().mapDataErrors()

    override fun currentUserIdNow(): String? = auth.currentUser?.uid

    override suspend fun signUpWithEmail(email: String, password: String): Result<String> = suspendRunCatching {
        signUpInputFailure(email, password)?.let { throw it }
        auth.createUserWithEmailAndPassword(email, password).await().uid()
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<String> = suspendRunCatching {
        signInInputFailure(email, password)?.let { throw it }
        auth.signInWithEmailAndPassword(email, password).await().uid()
    }

    override suspend fun signInWithGoogle(idToken: String): Result<String> = suspendRunCatching {
        googleTokenInputFailure(idToken)?.let { throw it }
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).await().uid()
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = suspendRunCatching {
        passwordResetInputFailure(email)?.let { throw it }
        auth.sendPasswordResetEmail(email).await()
    }

    override fun signOut() {
        val wasSignedIn = auth.currentUser != null
        auth.signOut()
        if (wasSignedIn) walkRecordings().stopAndClear()
    }

    override suspend fun deleteAccount(): Result<Unit> = suspendRunCatching {
        val user = auth.currentUser ?: throw PermissionDeniedException("Not signed in")
        requireRecentSignIn(user)
        // 데이터를 반쯤 지우다 멈추면 계정은 남고 로그만 사라지므로, 사용자가 확인한 삭제는 취소와 상관없이 끝까지 한다
        finishEvenIfCancelled {
            accountDataCleaner.deleteContent(user.uid)
            // 로그를 지우느라 오래 걸렸으면 마지막 계정 삭제가 거절된다. 프로필까지 지운 뒤 거절되면 다시 로그인했을 때
            // 프로필 만들기로 떨어지므로, 프로필을 남겨 둔 채 멈춰서 다시 로그인한 뒤 설정에서 다시 시도하게 한다
            requireRecentSignIn(user)
            accountDataCleaner.deleteProfile(user.uid)
            user.delete().await()
            accountDataCleaner.clearLocalData()
            walkRecordings().stopAndClear()
        }
    }

    // 기기 시계는 틀릴 수 있어서, 새로 받은 토큰에 든 서버 시각끼리 비교한다
    private suspend fun requireRecentSignIn(user: FirebaseUser) {
        val token = user.getIdToken(true).await()
        if (!isRecentSignIn(token.authTimestamp, token.issuedAtTimestamp)) throw RecentLoginRequiredException()
    }

    private fun AuthResult.uid(): String = checkNotNull(user?.uid) { "Auth result has no user" }
}
