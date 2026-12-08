package com.example.walklog.data.auth

import com.example.walklog.data.DataException
import com.example.walklog.data.EmailAlreadyInUseException
import com.example.walklog.data.InvalidCredentialsException
import com.example.walklog.data.InvalidEmailException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.RecentLoginRequiredException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.UnknownDataException
import com.example.walklog.data.WeakPasswordException
import kotlinx.coroutines.flow.Flow

/**
 * 모든 실패(Result · Flow 오류)는 [DataException]이다. 아래 함수마다 적은 것 말고도
 * 네트워크가 안 되면 [NetworkException], 너무 자주 시도해 막히면 [TooManyRequestsException],
 * 그 밖은 [UnknownDataException](원래 예외는 cause)으로 실패한다.
 */
interface AuthRepository {
    /** 로그인한 사용자 uid. 로그아웃 상태면 null. 로그인 · 로그아웃 때마다 새 값이 온다. */
    val currentUserId: Flow<String?>

    fun currentUserIdNow(): String?

    /**
     * 이메일 형식이 틀렸거나 비었으면 [InvalidEmailException], 이미 가입된 이메일이면 [EmailAlreadyInUseException],
     * 비밀번호가 약하거나 비었으면 [WeakPasswordException].
     */
    suspend fun signUpWithEmail(email: String, password: String): Result<String>

    /** 이메일 형식이 틀렸거나 비었으면 [InvalidEmailException], 비밀번호가 틀렸거나 비었거나 없는 · 막힌 계정이면 [InvalidCredentialsException]. */
    suspend fun signInWithEmail(email: String, password: String): Result<String>

    /**
     * Google ID 토큰으로 로그인한다. 토큰은 [GoogleIdTokenProvider.requestIdToken]으로 받는다
     * (Credential Manager 를 화면에서 직접 부르지 않도록 data 쪽에 감싼 것).
     * 토큰이 비었거나 잘못됐거나 막힌 계정이면 [InvalidCredentialsException], 같은 이메일이 다른 방식으로 가입돼 있으면 [EmailAlreadyInUseException].
     */
    suspend fun signInWithGoogle(idToken: String): Result<String>

    /**
     * 이메일 형식이 틀렸거나 비었으면 [InvalidEmailException].
     * 없는 계정이면 [InvalidCredentialsException]이 올 수 있다(이메일 열거 보호 설정에 따라 성공으로 끝나기도 한다).
     */
    suspend fun sendPasswordReset(email: String): Result<Unit>

    /** 로그인한 채였으면 이 기기의 산책 기록도 멈추고 지운다([com.example.walklog.data.recording.WalkRecordingRepository.stopAndClear]). */
    fun signOut()

    /**
     * 계정과 이 사용자가 남긴 것을 모두 지운다: 내 좋아요 · 저장 표시(로그의 좋아요 · 저장 수도 줄인다), 나만 보기를 포함한 내 로그와 그 사진,
     * 프로필 사진, 아이디(handles 문서) · 프로필 문서, 마지막으로 로그인 계정. 성공하면 로그아웃 상태가 되고 이 기기의 최근 검색어와 산책 기록도 지운다.
     * 로그인하지 않았으면 [PermissionDeniedException].
     * 마지막 로그인이 오래됐으면(서버 시각 기준) 아무것도 지우기 전에 [RecentLoginRequiredException]으로 실패하므로, 다시 로그인한 뒤 불러야 한다.
     * 로그를 지우느라 오래 걸리면 프로필(아이디 · 프로필 문서 · 프로필 사진)을 지우기 전에 한 번 더 확인해 같은 실패로 멈춘다.
     * 이때 좋아요 · 저장 표시와 로그는 이미 지워졌지만 프로필과 계정은 남아 있어서, 다시 로그인해 앱에 그대로 들어온 뒤 다시 부르면 된다.
     * 쓰기는 연결이 있어야 한다. 중간에 실패해도 이미 지운 것은 건너뛰므로, 다시 부르면 남은 것부터 지운다.
     * 한 번 시작하면 호출한 코루틴이 취소돼도 끝까지 한다. 취소된 쪽은 성공 · 실패 결과 대신 CancellationException 을 받는다.
     * 사진 파일을 못 지워도 실패로 돌리지 않는다(Cloudinary 에 올린 사진은 앱에서 지울 수 없어 남는다).
     */
    suspend fun deleteAccount(): Result<Unit>
}
