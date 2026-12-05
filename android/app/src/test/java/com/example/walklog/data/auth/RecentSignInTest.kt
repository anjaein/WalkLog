package com.example.walklog.data.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentSignInTest {

    private val issuedAt = 1_700_000_000L

    @Test
    fun justSignedIn_isRecent() {
        assertTrue(isRecentSignIn(issuedAt - 1L, issuedAt))
        assertTrue(isRecentSignIn(issuedAt, issuedAt))
    }

    @Test
    fun exactlyAtWindow_isRecent() {
        assertTrue(isRecentSignIn(issuedAt - RECENT_SIGN_IN_WINDOW_SECONDS, issuedAt))
    }

    @Test
    fun pastWindow_isStale() {
        assertFalse(isRecentSignIn(issuedAt - RECENT_SIGN_IN_WINDOW_SECONDS - 1L, issuedAt))
    }

    @Test
    fun windowLeavesMarginBeforeFirebaseFiveMinutes() {
        assertFalse(isRecentSignIn(issuedAt - 5 * 60L, issuedAt))
    }

    @Test
    fun unknownSignInTime_isStale() {
        assertFalse(isRecentSignIn(0L, issuedAt))
        assertFalse(isRecentSignIn(-1L, issuedAt))
    }
}
