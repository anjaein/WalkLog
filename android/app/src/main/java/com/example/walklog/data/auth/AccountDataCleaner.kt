package com.example.walklog.data.auth

import com.example.walklog.data.DataException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.firebase.FirestorePaths
import com.example.walklog.data.like.LikeRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.photo.PhotoRepository
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.search.SearchHistoryRepository
import com.example.walklog.data.user.HandleRules
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 계정을 지울 때 그 사용자가 남긴 데이터를 정리한다([AuthRepository.deleteAccount]에서만 쓴다).
 * 단계마다 이미 지워진 것은 건너뛰므로, 중간에 실패해도 처음부터 다시 부르면 남은 것부터 지운다.
 * 실패는 [DataException]으로 던지거나 SDK 예외 그대로 던진다(부르는 쪽이 suspendRunCatching 으로 바꾼다).
 */
class AccountDataCleaner(
    private val firestore: FirebaseFirestore,
    private val logRepository: LogRepository,
    private val likeRepository: LikeRepository,
    private val saveRepository: SaveRepository,
    private val photoRepository: PhotoRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
) {
    private fun userDoc(uid: String) = firestore.collection(FirestorePaths.USERS).document(uid)

    /** 좋아요 · 저장 표시(로그의 수도 줄인다)를 지운 뒤, 나만 보기를 포함한 내 로그와 그 사진을 지운다. */
    suspend fun deleteContent(uid: String) {
        removeMarks(uid, FirestorePaths.LIKES, LIKE_COUNT) { likeRepository.setLiked(uid, it, false) }
        removeMarks(uid, FirestorePaths.SAVES, SAVE_COUNT) { saveRepository.setSaved(uid, it, false) }
        // 캐시에서 읽으면 빠진 로그가 남을 수 있어서, 지울 목록은 서버에서 읽는다
        val myLogs = firestore.collection(FirestorePaths.LOGS).whereEqualTo("authorId", uid).get(Source.SERVER).await()
        myLogs.documents.forEach { logRepository.deleteLog(it.id).getOrThrow() }
    }

    suspend fun clearLocalData() {
        searchHistoryRepository.clearRecentSearches()
    }

    private suspend fun removeMarks(uid: String, kind: String, countField: String, unmark: suspend (String) -> Result<Unit>) {
        val marks = userDoc(uid).collection(kind).get(Source.SERVER).await()
        marks.documents.forEach { mark ->
            val error = unmark(mark.id).exceptionOrNull() ?: return@forEach
            if (error !is PermissionDeniedException) throw error
            // 표시한 남의 로그가 나만 보기로 바뀌면 트랜잭션이 그 로그를 읽지 못해 막힌다.
            // 보안 규칙은 로그를 읽지 않고 수를 1 줄이면서 표시를 지우는 쓰기는 허용한다(표시가 이미 없으면 거절돼 수가 두 번 줄지 않는다)
            val logRef = firestore.collection(FirestorePaths.LOGS).document(mark.id)
            try {
                firestore.batch()
                    .delete(mark.reference)
                    .update(logRef, countField, FieldValue.increment(-1L))
                    .commit()
                    .awaitWrite()
            } catch (e: FirebaseFirestoreException) {
                // 그사이 로그가 지워졌으면 줄일 수가 없다. 보안 규칙은 로그가 없을 때 표시만 지우는 것을 허용한다
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                mark.reference.delete().awaitWrite()
            }
        }
    }

    // 일반 쓰기는 오프라인이면 서버 응답을 끝없이 기다려, 뒤로 가기도 막힌 삭제 화면에 갇힌다. 정해진 시간이 지나면 연결 실패로 돌린다
    private suspend fun Task<Void>.awaitWrite() {
        withTimeoutOrNull(WRITE_TIMEOUT_MS) { await(); Unit } ?: throw NetworkException(null)
    }

    /** 프로필 사진 → 아이디(handles 문서, 내 것일 때만) · 프로필 문서 순으로 지운다. */
    suspend fun deleteProfile(uid: String) {
        val userRef = userDoc(uid)
        // 문서를 지운 뒤에는 사진 주소를 알 수 없어서, 다시 시도해도 찾을 수 있게 문서보다 먼저 지운다. 못 지워도 계정 삭제는 막지 않는다
        val photoUrl = userRef.get(Source.SERVER).await().getString("photoUrl")
        if (photoUrl != null) {
            withTimeoutOrNull(PHOTO_CLEANUP_TIMEOUT_MS) { photoRepository.delete(LogPhoto(url = photoUrl)) }
        }
        firestore.runTransaction { tx ->
            val handle = tx.get(userRef).getString("handle")?.takeIf(HandleRules::isValid)
            val handleRef = handle?.let { firestore.collection(FirestorePaths.HANDLES).document(it) }
            // 문서가 어긋나 남의 아이디를 가리키면 보안 규칙이 삭제를 거절해 트랜잭션 전체가 막히므로, 내 것일 때만 지운다
            if (handleRef != null && tx.get(handleRef).getString("uid") == uid) tx.delete(handleRef)
            tx.delete(userRef)
        }.await()
    }

    private companion object {
        const val LIKE_COUNT = "likeCount"
        const val SAVE_COUNT = "saveCount"
        const val PHOTO_CLEANUP_TIMEOUT_MS = 10_000L
        const val WRITE_TIMEOUT_MS = 15_000L
    }
}
