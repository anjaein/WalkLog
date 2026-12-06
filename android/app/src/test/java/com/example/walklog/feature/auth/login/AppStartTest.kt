package com.example.walklog.feature.auth.login

import com.example.walklog.data.NetworkException
import com.example.walklog.data.model.User
import com.example.walklog.data.permission.LocationAccess
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStartTest {
    private val auth = FakeAuthRepository()
    private val users = FakeUserRepository()
    private val onboarding = FakeOnboardingRepository()
    private val location = FakePermissionRepository()

    private fun resolve(timeoutMs: Long = 1_000L) = runBlocking { resolveAppStart(auth, users, onboarding, location, timeoutMs) }

    @Test
    fun startScreenTable() {
        val profiles = listOf(null, AfterSignIn.PROFILE, AfterSignIn.DONE)
        val flags = listOf(false, true)
        for (finished in flags) {
            for (precise in flags) {
                for (background in flags) {
                    for (profile in profiles) {
                        val expected = when {
                            profile == AfterSignIn.PROFILE -> AppStart.PROFILE
                            // 프로필 확인을 못 했어도(null) 위치 단계(④ · ⑤)는 막는다
                            !finished && !precise -> AppStart.LOCATION
                            !finished && !background -> AppStart.ALWAYS_ALLOW
                            // 끝낸 뒤 위치 · 항상 허용을 껐거나 다 있으면 홈
                            else -> AppStart.HOME
                        }
                        val label = "finished=$finished precise=$precise background=$background profile=$profile"
                        assertEquals(label, expected, appStartFor(true, profile, finished, precise, background))
                        assertEquals(label, AppStart.ONBOARDING, appStartFor(false, profile, finished, precise, background))
                    }
                }
            }
        }
    }

    @Test
    fun preciseWithoutAlwaysAndNotFinishedStartsAtAlwaysStep() {
        // ⑤에서 앱을 껐다가 다시 열면 ⑥으로 건너뛰지 않고 ⑤로 돌아온다
        auth.currentUid = FakeAuthRepository.UID
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        location.access = LocationAccess.PRECISE
        location.background = false
        assertEquals(AppStart.ALWAYS_ALLOW, resolve())

        // 항상 허용이 있으면(9 이하는 저장소가 늘 true 로 준다) 홈
        location.background = true
        assertEquals(AppStart.HOME, resolve())

        // 정확한 위치가 없으면 항상 허용보다 ④가 먼저
        location.access = LocationAccess.APPROXIMATE
        location.background = false
        assertEquals(AppStart.LOCATION, resolve())
    }

    @Test
    fun profileReadFailureWithoutAlwaysStartsAtAlwaysStep() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        users.failure = NetworkException(null)
        assertEquals(AppStart.ALWAYS_ALLOW, resolve())
    }

    @Test
    fun finishedOnboardingStartsHomeEvenIfAlwaysTurnedOff() {
        auth.currentUid = FakeAuthRepository.UID
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        location.access = LocationAccess.PRECISE
        onboarding.markFinished(FakeAuthRepository.UID)
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun profileWithoutPreciseLocationAndNotFinishedStartsAtLocationStep() {
        auth.currentUid = FakeAuthRepository.UID
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        location.access = LocationAccess.APPROXIMATE
        assertEquals(AppStart.LOCATION, resolve())

        location.access = LocationAccess.NONE
        assertEquals(AppStart.LOCATION, resolve())

        location.access = LocationAccess.PRECISE
        location.background = true
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun profileReadFailureWithoutPreciseLocationStartsAtLocationStep() {
        auth.currentUid = FakeAuthRepository.UID
        users.failure = NetworkException(null)
        assertEquals(AppStart.LOCATION, resolve())

        users.failure = null
        users.hang = true
        assertEquals(AppStart.LOCATION, resolve(timeoutMs = 50L))

        onboarding.markFinished(FakeAuthRepository.UID)
        assertEquals(AppStart.HOME, resolve(timeoutMs = 50L))
    }

    @Test
    fun finishedOnboardingStartsHomeEvenIfLocationTurnedOff() {
        auth.currentUid = FakeAuthRepository.UID
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        onboarding.markFinished(FakeAuthRepository.UID)
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun finishedRecordIsPerAccount() {
        auth.currentUid = FakeAuthRepository.UID
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        onboarding.markFinished("someone-else")
        assertEquals(AppStart.LOCATION, resolve())
    }

    @Test
    fun signedOutStartsOnboardingWithoutReadingProfile() {
        assertEquals(AppStart.ONBOARDING, resolve())
        assertTrue(users.observed.isEmpty())
    }

    @Test
    fun signedInWithoutProfileStartsAtProfileStep() {
        auth.currentUid = FakeAuthRepository.UID
        assertEquals(AppStart.PROFILE, resolve())
        assertEquals(FakeAuthRepository.UID, users.observed.single())
    }

    @Test
    fun signedInWithProfileStartsHome() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        location.background = true
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun profileReadFailureStartsHome() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        location.background = true
        users.failure = NetworkException(null)
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun slowProfileReadStartsHomeAfterTimeout() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        location.background = true
        users.hang = true
        assertEquals(AppStart.HOME, resolve(timeoutMs = 50L))
    }
}
