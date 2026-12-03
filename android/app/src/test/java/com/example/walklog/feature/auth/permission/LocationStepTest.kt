package com.example.walklog.feature.auth.permission

import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.locationAccessOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationStepTest {
    @Test
    fun preciseOnlyWithFineLocation() {
        assertEquals(LocationAccess.PRECISE, locationAccessOf(fineGranted = true, coarseGranted = true))
        assertEquals(LocationAccess.APPROXIMATE, locationAccessOf(fineGranted = false, coarseGranted = true))
        assertEquals(LocationAccess.NONE, locationAccessOf(fineGranted = false, coarseGranted = false))
    }

    @Test
    fun firstDenialAsksAgain() {
        // 11+ 처음 거부(또는 대략적만 줌): 묻고 나서 rationale 이 true
        assertEquals(LocationAsk.RETRY, after(LocationAsk.FIRST, dialogShown = true, before = false, after = true))
        assertEquals(LocationAsk.RETRY, after(LocationAsk.RETRY, dialogShown = true, before = true, after = true))
    }

    @Test
    fun secondDenialOpensSettings() {
        // 두 번째 거부 · '대략적인 위치 유지': 창이 뜬 뒤 rationale 이 false 로 돌아가고 이제 창이 더 뜨지 않는다
        assertEquals(LocationAsk.SETTINGS, after(LocationAsk.RETRY, dialogShown = true, before = true, after = false))
        assertEquals(LocationAsk.SETTINGS, after(LocationAsk.FIRST, dialogShown = true, before = true, after = false))
    }

    @Test
    fun noDialogOpensSettingsAtOnce() {
        // 이미 다시 묻지 않음 상태(앱을 다시 열어 ④부터 시작 등): 창 없이 바로 거부가 온다
        for (ask in LocationAsk.entries) {
            for (before in listOf(false, true)) {
                for (afterValue in listOf(false, true)) {
                    assertEquals(LocationAsk.SETTINGS, after(ask, dialogShown = false, before = before, after = afterValue))
                }
            }
        }
    }

    @Test
    fun dismissedFirstDialogAsksOnceMoreThenSettings() {
        // 창이 떴는데 전후 모두 false: 처음 뜬 창을 바깥 눌러 닫음. 처음엔 한 번 더, 그다음은 설정
        assertEquals(LocationAsk.RETRY, after(LocationAsk.FIRST, dialogShown = true, before = false, after = false))
        assertEquals(LocationAsk.SETTINGS, after(LocationAsk.RETRY, dialogShown = true, before = false, after = false))
    }

    @Test
    fun leavesOnResumeOnlyWhenBackFromAskingWithPreciseLocation() {
        // 권한 창 · 앱 설정에서 정확한 위치를 켜고 돌아옴
        assertTrue(shouldLeaveLocationStepOnResume(returningFromAsk = true, access = LocationAccess.PRECISE))
        assertFalse(shouldLeaveLocationStepOnResume(returningFromAsk = true, access = LocationAccess.APPROXIMATE))
        assertFalse(shouldLeaveLocationStepOnResume(returningFromAsk = true, access = LocationAccess.NONE))
        // ⑤ · ⑥에서 뒤로 돌아오거나 앱을 다시 열었을 때는 정확한 위치가 있어도 넘기지 않는다
        assertFalse(shouldLeaveLocationStepOnResume(returningFromAsk = false, access = LocationAccess.PRECISE))
    }

    private fun after(ask: LocationAsk, dialogShown: Boolean, before: Boolean, after: Boolean) =
        locationAskAfterDenied(ask, dialogShown, rationaleBefore = before, rationaleAfter = after)
}
