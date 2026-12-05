package com.example.walklog.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogOwnershipTest {

    @Test
    fun `내 로그는 작성자와 로그인한 uid 가 같을 때만이다`() {
        assertTrue(isMyLog("me", "me"))
        assertFalse(isMyLog("other", "me"))
        assertFalse(isMyLog("me", null))
        assertFalse(isMyLog("me", ""))
        assertFalse(isMyLog("", ""))
    }
}
