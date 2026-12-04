package com.example.walklog.feature.discover.detail

import com.example.walklog.data.model.Visibility
import org.junit.Assert.assertEquals
import org.junit.Test

class LogMenuStateTest {

    @Test
    fun `닫혀 있고 확인창도 없으면 닫을 겹이 없다`() {
        assertEquals(LogMenuLayer.NONE, logMenuTopLayer(false, LogMenuPage.MAIN, LogMenuDialog.NONE))
        assertEquals(LogMenuLayer.NONE, logMenuTopLayer(false, LogMenuPage.VISIBILITY, LogMenuDialog.NONE))
    }

    @Test
    fun `열려 있으면 확인창 - 하위 페이지 - 사이드바 순으로 맨 위다`() {
        assertEquals(LogMenuLayer.SIDEBAR, logMenuTopLayer(true, LogMenuPage.MAIN, LogMenuDialog.NONE))
        assertEquals(LogMenuLayer.VISIBILITY_PAGE, logMenuTopLayer(true, LogMenuPage.VISIBILITY, LogMenuDialog.NONE))
        assertEquals(
            LogMenuLayer.PRIVATE_CONFIRM,
            logMenuTopLayer(true, LogMenuPage.VISIBILITY, LogMenuDialog.MAKE_PRIVATE),
        )
    }

    @Test
    fun `나만 보기 확인창은 사이드바가 닫히면 맨 위가 아니다`() {
        assertEquals(LogMenuLayer.NONE, logMenuTopLayer(false, LogMenuPage.VISIBILITY, LogMenuDialog.MAKE_PRIVATE))
    }

    @Test
    fun `삭제 확인창은 사이드바가 닫혀도 맨 위다`() {
        assertEquals(LogMenuLayer.DELETE_CONFIRM, logMenuTopLayer(false, LogMenuPage.MAIN, LogMenuDialog.DELETE))
        assertEquals(LogMenuLayer.DELETE_CONFIRM, logMenuTopLayer(true, LogMenuPage.MAIN, LogMenuDialog.DELETE))
    }

    @Test
    fun `나만 보기로 바꿀 때만 확인을 받는다`() {
        assertEquals(VisibilityChoice.CONFIRM, visibilityChoice(Visibility.PUBLIC, Visibility.PRIVATE))
        assertEquals(VisibilityChoice.APPLY, visibilityChoice(Visibility.PRIVATE, Visibility.PUBLIC))
    }

    @Test
    fun `이미 고른 값을 다시 누르면 아무것도 하지 않는다`() {
        assertEquals(VisibilityChoice.IGNORE, visibilityChoice(Visibility.PUBLIC, Visibility.PUBLIC))
        assertEquals(VisibilityChoice.IGNORE, visibilityChoice(Visibility.PRIVATE, Visibility.PRIVATE))
    }

    @Test
    fun `확인창이 떠 있는 동안 라디오는 나만 보기를 가리킨다`() {
        assertEquals(Visibility.PRIVATE, shownVisibility(Visibility.PUBLIC, LogMenuDialog.MAKE_PRIVATE))
        assertEquals(Visibility.PUBLIC, shownVisibility(Visibility.PUBLIC, LogMenuDialog.NONE))
        assertEquals(Visibility.PRIVATE, shownVisibility(Visibility.PRIVATE, LogMenuDialog.NONE))
    }

    @Test
    fun `메뉴가 막 닫혔으면 토스트는 닫힘 애니메이션이 끝날 때까지 기다린다`() {
        assertEquals(240L, toastWaitAfterMenuClose(closedAtMillis = 1_000L, nowMillis = 1_000L, closeMillis = 240L))
        assertEquals(140L, toastWaitAfterMenuClose(closedAtMillis = 1_000L, nowMillis = 1_100L, closeMillis = 240L))
    }

    @Test
    fun `메뉴가 닫힌 지 오래면 토스트는 바로 뜬다`() {
        assertEquals(0L, toastWaitAfterMenuClose(closedAtMillis = 1_000L, nowMillis = 1_240L, closeMillis = 240L))
        assertEquals(0L, toastWaitAfterMenuClose(closedAtMillis = 1_000L, nowMillis = 9_000L, closeMillis = 240L))
    }
}
