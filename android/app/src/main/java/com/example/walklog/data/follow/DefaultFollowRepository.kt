package com.example.walklog.data.follow

import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.location.LocationRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.model.isMyLog
import com.example.walklog.data.model.toGeoPoint
import com.example.walklog.data.model.toSharedCourse
import com.example.walklog.data.user.UserRepository
import com.example.walklog.domain.isUsableFollowFix
import com.example.walklog.domain.updateCourseProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [scope]는 앱과 함께 사는 스코프다. 메인 스레드에서만 부른다. */
class DefaultFollowRepository(
    private val logRepository: LogRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val locationRepository: LocationRepository,
    private val scope: CoroutineScope,
) : FollowRepository {
    private val mutableSession = MutableStateFlow<FollowSession?>(null)
    override val session: StateFlow<FollowSession?> = mutableSession.asStateFlow()

    private var loading: Job? = null
    private var collection: Job? = null
    private var locationAllowed = false
    private var foreground = false
    private var sessionUserId: String? = null

    init {
        // 앱 범위라 로그아웃 · 계정 전환으로는 저절로 끝나지 않는다. 남겨 두면 온보딩에서도 위치를 받고, 다음 계정 홈에 앞 계정의 따라 걷기가 뜬다
        scope.launch {
            try {
                authRepository.currentUserId.collect { userId ->
                    if (mutableSession.value != null && userId != sessionUserId) {
                        stop()
                        mutableSession.value = null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 로그인 상태를 더는 못 받으면 지금 따라 걷기는 그대로 둔다. 앱 범위 스코프라 여기서 던지면 앱이 죽는다
            }
        }
    }

    override fun open(courseId: String) {
        val current = mutableSession.value
        if (current?.courseId == courseId && current.walking) return
        stop()
        locationAllowed = false
        sessionUserId = authRepository.currentUserIdNow()
        mutableSession.value = FollowSession(courseId)
        loading = scope.launch { load(courseId) }
    }

    override fun allowLocation() {
        locationAllowed = true
        refreshLocation()
    }

    override fun setForeground(foreground: Boolean) {
        this.foreground = foreground
        refreshLocation()
    }

    override fun end(courseId: String) {
        if (mutableSession.value?.courseId != courseId) return
        stop()
        mutableSession.value = null
    }

    private fun stop() {
        loading?.cancel()
        loading = null
        collection?.cancel()
        collection = null
    }

    private suspend fun load(courseId: String) {
        try {
            val log = logRepository.observeLog(courseId).first()
            val course = log?.toSharedCourse()
            if (log == null || course == null) {
                updateIfCurrent(courseId) { it.copy(status = FollowStatus.MISSING) }
                return
            }
            val mine = isMyLog(log.authorId, sessionUserId)
            updateIfCurrent(courseId) { it.copy(status = FollowStatus.READY, log = log, course = course, mine = mine) }
            refreshLocation()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateIfCurrent(courseId) { it.copy(status = FollowStatus.FAILED) }
            return
        }
        try {
            val handle = userRepository.observeUser(mutableSession.value?.log?.authorId ?: return).first()?.handle
            updateIfCurrent(courseId) { it.copy(authorHandle = handle) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 작성자 아이디는 홈 위젯에만 쓴다. 못 받아도 따라 걷기는 그대로 한다
        }
    }

    private fun refreshLocation() {
        val current = mutableSession.value
        val course = current?.course
        if (course == null || current.arrived || !locationAllowed || !foreground) {
            collection?.cancel()
            collection = null
            return
        }
        if (collection?.isActive == true) return
        val courseId = current.courseId
        collection = scope.launch {
            try {
                locationRepository.locationUpdates().collect { fix ->
                    if (!isUsableFollowFix(fix.accuracyMeters)) return@collect
                    val point = fix.toGeoPoint() ?: return@collect
                    updateIfCurrent(courseId) { it.copy(position = point, progress = updateCourseProgress(course, point, it.progress)) }
                    if (mutableSession.value?.arrived == true) refreshLocation()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 권한이 사라졌거나 위치를 못 받으면 마지막 진행을 그대로 둔다. 따라 걷기 화면에 다시 들어와 권한을 받으면 새로 시작한다
                locationAllowed = false
            }
        }
    }

    private inline fun updateIfCurrent(courseId: String, change: (FollowSession) -> FollowSession) {
        mutableSession.update { current -> if (current?.courseId == courseId) change(current) else current }
    }
}
