package com.example.walklog.feature.auth.permission

import android.Manifest
import com.example.walklog.data.permission.LocationAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStepsTest {
    private val none: (String) -> Boolean = { false }

    @Test
    fun android14AsksAllFourInOrder() {
        val requests = otherPermissionRequests(34, none)
        assertEquals(
            listOf(OtherPermission.ACTIVITY, OtherPermission.PHOTOS, OtherPermission.CAMERA, OtherPermission.NOTIFICATIONS),
            requests.map { it.first },
        )
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
            requests[1].second,
        )
    }

    @Test
    fun android13AsksMediaImagesOnly() {
        val photos = otherPermissionRequests(33, none).first { it.first == OtherPermission.PHOTOS }
        assertEquals(listOf(Manifest.permission.READ_MEDIA_IMAGES), photos.second)
    }

    @Test
    fun android12SkipsNotificationsAndUsesStorage() {
        val requests = otherPermissionRequests(32, none)
        assertEquals(listOf(OtherPermission.ACTIVITY, OtherPermission.PHOTOS, OtherPermission.CAMERA), requests.map { it.first })
        assertEquals(listOf(Manifest.permission.READ_EXTERNAL_STORAGE), requests[1].second)
    }

    @Test
    fun android9AsksOnlyPhotosAndCamera() {
        assertEquals(listOf(OtherPermission.PHOTOS, OtherPermission.CAMERA), otherPermissionRequests(28, none).map { it.first })
    }

    @Test
    fun grantedPermissionsAreSkipped() {
        val granted = setOf(Manifest.permission.CAMERA, Manifest.permission.ACTIVITY_RECOGNITION)
        assertEquals(
            listOf(OtherPermission.PHOTOS, OtherPermission.NOTIFICATIONS),
            otherPermissionRequests(34) { it in granted }.map { it.first },
        )
    }

    @Test
    fun partialPhotoAccessCountsAsGranted() {
        val granted = setOf(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertFalse(otherPermissionRequests(34) { it in granted }.any { it.first == OtherPermission.PHOTOS })
    }

    @Test
    fun deniedPermissionIsNotShownAsGranted() {
        assertFalse(OtherPermission.CAMERA.isGranted(34, none))
        assertTrue(OtherPermission.CAMERA.isGranted(34) { it == Manifest.permission.CAMERA })
        // 일부 사진만 허용해도 받은 것
        assertTrue(OtherPermission.PHOTOS.isGranted(34) { it == Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED })
        // 물을 것이 없는 버전이면 받은 것으로 친다
        assertTrue(OtherPermission.NOTIFICATIONS.isGranted(32, none))
    }

    @Test
    fun alwaysStepOnlyWhenForegroundGrantedOnAndroid10Plus() {
        assertTrue(needsAlwaysStep(sdkInt = 34, foregroundGranted = true, backgroundGranted = false))
        assertTrue(needsAlwaysStep(sdkInt = 29, foregroundGranted = true, backgroundGranted = false))
        assertFalse(needsAlwaysStep(sdkInt = 34, foregroundGranted = false, backgroundGranted = false))
        assertFalse(needsAlwaysStep(sdkInt = 34, foregroundGranted = true, backgroundGranted = true))
        assertFalse(needsAlwaysStep(sdkInt = 28, foregroundGranted = true, backgroundGranted = false))
    }

    @Test
    fun appSettingsOpenOnlyWhenSystemShowedNothing() {
        assertTrue(shouldOpenAppSettings(sdkInt = 34, granted = false, leftApp = false))
        assertFalse(shouldOpenAppSettings(sdkInt = 34, granted = false, leftApp = true))
        assertFalse(shouldOpenAppSettings(sdkInt = 34, granted = true, leftApp = false))
        // 10 은 앱 안 권한 창으로 항상 허용을 고를 수 있어서 거부도 사용자가 고른 것이다
        assertFalse(shouldOpenAppSettings(sdkInt = 29, granted = false, leftApp = false))
    }

    @Test
    fun openSettingsMovesOnOnlyWithPreciseAndAlwaysAllow() {
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAction(34, PRECISE, backgroundGranted = true, deniedBefore = false))
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAction(29, PRECISE, backgroundGranted = true, deniedBefore = true))
        // 받기 전에는 '설정 열기'를 몇 번 눌러도 다시 묻는다(11부터는 시스템이 위치 권한 설정 화면을 연다)
        assertEquals(AlwaysAllowAction.ASK, alwaysAllowAction(34, PRECISE, backgroundGranted = false, deniedBefore = false))
        assertEquals(AlwaysAllowAction.ASK, alwaysAllowAction(34, PRECISE, backgroundGranted = false, deniedBefore = true))
        assertEquals(AlwaysAllowAction.ASK, alwaysAllowAction(29, PRECISE, backgroundGranted = false, deniedBefore = false))
        // 10 은 한 번 거부된 뒤로는 권한 창이 더 안 뜰 수 있어서 앱 정보 설정을 바로 연다
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAction(29, PRECISE, backgroundGranted = false, deniedBefore = true))
    }

    @Test
    fun missingPreciseLocationGoesBackToLocationStep() {
        // 12+ 설정에서 '항상 허용'을 고르며 '정확한 위치 사용'을 끈 경우: 항상 허용이 있어도 ⑥이 아니라 ④로
        for (access in listOf(LocationAccess.APPROXIMATE, LocationAccess.NONE)) {
            for (background in listOf(false, true)) {
                assertEquals(AlwaysAllowAction.BACK_TO_LOCATION, alwaysAllowAction(34, access, background, deniedBefore = true))
                assertEquals(AlwaysAllowAction.BACK_TO_LOCATION, alwaysAllowAfterAsk(34, access, granted = background, leftApp = false))
                assertEquals(AlwaysAllowAction.BACK_TO_LOCATION, alwaysAllowAfterAppSettings(access, background))
                assertEquals(AlwaysAllowAction.BACK_TO_LOCATION, alwaysAllowOnResume(returningFromOutside = true, access, background))
            }
        }
    }

    @Test
    fun deniedAlwaysAllowStaysOnStep() {
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAfterAsk(34, PRECISE, granted = true, leftApp = true))
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAfterAsk(29, PRECISE, granted = true, leftApp = false))
        // 설정에 다녀왔는데 항상 허용을 안 켰으면 ⑥으로 넘기지 않고 ⑤에 머문다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, PRECISE, granted = false, leftApp = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(29, PRECISE, granted = false, leftApp = false))
        // 시스템이 아무것도 안 띄웠으면 앱 정보 설정을 직접 연다
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterAsk(34, PRECISE, granted = false, leftApp = false))

        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAfterAppSettings(PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAppSettings(PRECISE, backgroundGranted = false))
    }

    @Test
    fun leavesAlwaysStepOnResumeOnlyWhenBackFromOutside() {
        // 설정 열기 또는 사용자가 직접 연 설정에서 항상 허용을 켜고 돌아옴
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowOnResume(returningFromOutside = true, PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowOnResume(returningFromOutside = true, PRECISE, backgroundGranted = false))
        // ⑥ · ④에서 뒤로 돌아왔을 때는 무엇이 있든 넘기지 않는다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowOnResume(returningFromOutside = false, PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowOnResume(returningFromOutside = false, LocationAccess.APPROXIMATE, backgroundGranted = true))
    }

    @Test
    fun backFromPermissionsStepDoesNotBounce() {
        // 11+ '설정 열기' → 시스템 위치 권한 설정에서 항상 허용 → 돌아옴. 결과가 ON_RESUME 보다 먼저 와서 바로 ⑥으로 간다
        var visit = AlwaysAllowVisit().asking().appStopped()
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAfterAsk(34, PRECISE, granted = true, leftApp = visit.leftApp))
        visit = visit.asked(granted = true).leaving()

        // ⑥에서 뒤로 돌아와 ⑤가 ON_RESUME 을 받아도 다시 ⑥으로 튕기지 않는다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowOnResume(visit.returning, PRECISE, backgroundGranted = true))

        // 앱 정보 설정에 다녀온 길도 같다
        visit = AlwaysAllowVisit().appStopped()
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAfterAppSettings(PRECISE, backgroundGranted = true))
        visit = visit.leaving()
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowOnResume(visit.returning, PRECISE, backgroundGranted = true))
    }

    @Test
    fun visitTracksAppTripsAndDenials() {
        val stopped = AlwaysAllowVisit().appStopped()
        assertTrue(stopped.leftApp)
        assertTrue(stopped.returning)
        // 다시 물을 때는 앱이 가려졌는지만 새로 본다
        assertFalse(stopped.asking().leftApp)
        assertTrue(stopped.asking().returning)
        assertFalse(stopped.resumed().returning)

        assertTrue(AlwaysAllowVisit().asked(granted = false).deniedBefore)
        assertFalse(AlwaysAllowVisit().asked(granted = true).deniedBefore)
        assertFalse(AlwaysAllowVisit(deniedBefore = true).appSettingsMissing().deniedBefore)
    }

    private companion object {
        val PRECISE = LocationAccess.PRECISE
    }
}
