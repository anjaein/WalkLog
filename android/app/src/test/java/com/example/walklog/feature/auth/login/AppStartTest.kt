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
        for (finished in listOf(false, true)) {
            for (precise in listOf(false, true)) {
                for (profile in profiles) {
                    val expected = when {
                        profile == AfterSignIn.PROFILE -> AppStart.PROFILE
                        // 프로필 확인을 못 했어도(null) 위치 단계는 막는다
                        !finished && !precise -> AppStart.LOCATION
                        // 끝낸 뒤 위치를 껐거나 정확한 위치가 있으면 홈
                        else -> AppStart.HOME
                    }
                    val label = "finished=$finished precise=$precise profile=$profile"
                    assertEquals(label, expected, appStartFor(true, profile, finished, precise))
                    assertEquals(label, AppStart.ONBOARDING, appStartFor(false, profile, finished, precise))
                }
            }
        }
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
        users.user = User(uid = FakeAuthRepository.UID, name = "석두", handle = "seokdu")
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun profileReadFailureStartsHome() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        users.failure = NetworkException(null)
        assertEquals(AppStart.HOME, resolve())
    }

    @Test
    fun slowProfileReadStartsHomeAfterTimeout() {
        auth.currentUid = FakeAuthRepository.UID
        location.access = LocationAccess.PRECISE
        users.hang = true
        assertEquals(AppStart.HOME, resolve(timeoutMs = 50L))
    }
}
