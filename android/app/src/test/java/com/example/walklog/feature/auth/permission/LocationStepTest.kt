package com.example.walklog.feature.auth.permission

import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.locationAccessOf
import org.junit.Assert.assertEquals
import org.junit.Test

class LocationStepTest {
    @Test
    fun preciseOnlyWithFineLocation() {
        assertEquals(LocationAccess.PRECISE, locationAccessOf(fineGranted = true, coarseGranted = true))
        assertEquals(LocationAccess.APPROXIMATE, locationAccessOf(fineGranted = false, coarseGranted = true))
        assertEquals(LocationAccess.NONE, locationAccessOf(fineGranted = false, coarseGranted = false))
    }

    @Test
    fun preciseLocationGoesToAlwaysStepOrSkipsIt() {
        assertEquals(LocationStepAction.ALWAYS_STEP, after(PRECISE, backgroundGranted = false))
        // 항상 허용까지 이미 있으면 ⑤를 건너뛰고 ⑥으로
        assertEquals(LocationStepAction.OTHER_PERMISSIONS, after(PRECISE, backgroundGranted = true))
        // 9 이하는 ⑤가 없다
        assertEquals(LocationStepAction.OTHER_PERMISSIONS, locationStepAfterAsk(28, PRECISE, backgroundGranted = false))
    }

    @Test
    fun withoutPreciseLocationGoesToAlwaysStep() {
        // 거절, 대략적인 위치만, 시스템이 창 없이 막음: 모두 ⑤로 넘기고 빠진 권한은 ⑤에서 다시 묻는다
        for (access in listOf(NONE, APPROXIMATE)) {
            for (background in listOf(false, true)) {
                assertEquals(LocationStepAction.ALWAYS_STEP, after(access, backgroundGranted = background))
            }
        }
        // 9 이하도 ⑤에서 위치부터 다시 묻는다
        assertEquals(LocationStepAction.ALWAYS_STEP, locationStepAfterAsk(28, NONE, backgroundGranted = true))
    }

    private fun after(access: LocationAccess, backgroundGranted: Boolean) =
        locationStepAfterAsk(34, access, backgroundGranted)

    private companion object {
        val PRECISE = LocationAccess.PRECISE
        val APPROXIMATE = LocationAccess.APPROXIMATE
        val NONE = LocationAccess.NONE
    }
}
