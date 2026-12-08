package com.example.walklog.data.language

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `비어 있으면 시스템 설정`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags(""))
    }

    @Test
    fun `저장한 언어 태그를 그대로 읽는다`() {
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromLanguageTags("ko"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en"))
    }

    @Test
    fun `지역이 붙거나 여러 개면 첫 언어만 본다`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTags("en-US"))
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromLanguageTags("ko-KR,en"))
    }

    @Test
    fun `앱이 모르는 언어면 시스템 설정`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("ja"))
    }

    @Test
    fun `태그로 저장했다가 다시 읽으면 같은 언어`() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromLanguageTags(it.languageTag)) }
    }

    @Test
    fun `앱이 모르는 언어가 저장돼 있으면 시스템 설정을 골라도 아직 적용 안 된 것`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTags("ja"))
        assertFalse(AppLanguage.SYSTEM.isAppliedIn("ja"))
        assertTrue(AppLanguage.SYSTEM.isAppliedIn(""))
    }

    @Test
    fun `고른 언어가 이미 저장돼 있으면 적용된 것`() {
        assertTrue(AppLanguage.KOREAN.isAppliedIn("ko-KR"))
        assertTrue(AppLanguage.ENGLISH.isAppliedIn("en"))
        assertFalse(AppLanguage.ENGLISH.isAppliedIn("ko"))
        assertFalse(AppLanguage.KOREAN.isAppliedIn(""))
    }
}
