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

    private val all = OtherPermission.entries

    @Test
    fun allowDisabledUntilSomethingSelected() {
        assertFalse(otherPermissionsAllowEnabled(emptyList(), 34, none))
        assertTrue(otherPermissionsAllowEnabled(listOf(OtherPermission.CAMERA), 34, none))
        // 고른 것을 이미 다 받았으면 물을 것이 없어 꺼진다
        assertFalse(otherPermissionsAllowEnabled(listOf(OtherPermission.CAMERA), 34) { it == Manifest.permission.CAMERA })
    }

    @Test
    fun onlySelectedPermissionsAreAskedInOrder() {
        // 고른 순서와 상관없이 신체 활동 → 사진 → 카메라 → 알림 순서로 묻는다
        assertEquals(
            listOf(OtherPermission.PHOTOS, OtherPermission.NOTIFICATIONS),
            otherPermissionsToAsk(listOf(OtherPermission.NOTIFICATIONS, OtherPermission.PHOTOS), 34, none),
        )
        assertEquals(emptyList<OtherPermission>(), otherPermissionsToAsk(emptyList(), 34, none))
    }

    @Test
    fun toggleKeepsAskOrder() {
        val selected = toggleOtherPermission(toggleOtherPermission(emptyList(), OtherPermission.CAMERA), OtherPermission.ACTIVITY)
        assertEquals(listOf(OtherPermission.ACTIVITY, OtherPermission.CAMERA), selected)
        assertEquals(listOf(OtherPermission.ACTIVITY), toggleOtherPermission(selected, OtherPermission.CAMERA))
    }

    @Test
    fun grantedPermissionLeavesSelectionButDeniedStays() {
        val granted = setOf(Manifest.permission.CAMERA)
        assertEquals(
            listOf(OtherPermission.PHOTOS),
            otherPermissionsSelectionAfterCheck(listOf(OtherPermission.PHOTOS, OtherPermission.CAMERA), 34) { it in granted },
        )
    }

    @Test
    fun allowAsksFirstMissingSelectedPermission() {
        assertEquals(OtherPermissionsAction.Ask(OtherPermission.ACTIVITY), otherPermissionsOnAllow(all, 34, none))
        assertEquals(OtherPermissionsAction.Ask(OtherPermission.CAMERA), otherPermissionsOnAllow(listOf(OtherPermission.CAMERA), 34, none))
        // 다시 누르면 받은 것은 건너뛰고 받지 않은 것부터 묻는다
        val granted = setOf(Manifest.permission.ACTIVITY_RECOGNITION, Manifest.permission.READ_MEDIA_IMAGES)
        assertEquals(OtherPermissionsAction.Ask(OtherPermission.CAMERA), otherPermissionsOnAllow(all, 34) { it in granted })
    }

    @Test
    fun allowWithNothingToAskStays() {
        assertEquals(OtherPermissionsAction.Stay, otherPermissionsOnAllow(emptyList(), 34, none))
        assertEquals(OtherPermissionsAction.Stay, otherPermissionsOnAllow(all, 34) { true })
    }

    @Test
    fun grantedAskContinuesToNextSelected() {
        val granted = setOf(Manifest.permission.ACTIVITY_RECOGNITION)
        // 사진은 고르지 않았으니 건너뛰고 카메라를 묻는다
        assertEquals(
            OtherPermissionsAction.Ask(OtherPermission.CAMERA),
            otherPermissionsAfterAsk(OtherPermission.ACTIVITY, listOf(OtherPermission.ACTIVITY, OtherPermission.CAMERA), 34, { it in granted }, paused = true),
        )
    }

    @Test
    fun allSelectedGrantedGoesNextWithoutAskingUnselected() {
        val granted = setOf(Manifest.permission.CAMERA)
        assertEquals(
            OtherPermissionsAction.Next,
            otherPermissionsAfterAsk(OtherPermission.CAMERA, listOf(OtherPermission.CAMERA), 34, { it in granted }, paused = true),
        )
        // 받은 권한이 선택에서 먼저 빠져 있어도 ⑦로 간다
        assertEquals(
            OtherPermissionsAction.Next,
            otherPermissionsAfterAsk(OtherPermission.CAMERA, emptyList(), 34, { it in granted }, paused = true),
        )
    }

    @Test
    fun deniedAskStopsWithoutAskingNext() {
        val granted = setOf(Manifest.permission.ACTIVITY_RECOGNITION)
        assertEquals(OtherPermissionsAction.Stay, otherPermissionsAfterAsk(OtherPermission.PHOTOS, all, 34, { it in granted }, paused = true))
    }

    @Test
    fun deniedWithoutDialogOpensAppSettings() {
        // 여러 번 거부해 창 없이 바로 거부가 왔다(일시정지 없음)
        assertEquals(OtherPermissionsAction.OpenAppSettings, otherPermissionsAfterAsk(OtherPermission.CAMERA, all, 34, none, paused = false))
        // 받았으면 일시정지가 없었어도 앱 정보 설정을 열지 않는다
        val granted = setOf(Manifest.permission.CAMERA)
        assertEquals(
            OtherPermissionsAction.Ask(OtherPermission.ACTIVITY),
            otherPermissionsAfterAsk(OtherPermission.CAMERA, all, 34, { it in granted }, paused = false),
        )
    }

    @Test
    fun returnFromSettingsGoesNextOnlyWhenSelectedGranted() {
        assertEquals(OtherPermissionsAction.Next, otherPermissionsAfterSettings(all, 34) { true })
        val granted = setOf(Manifest.permission.CAMERA)
        // 고른 것(카메라)만 받았으면 나머지는 묻지 않고 ⑦로
        assertEquals(OtherPermissionsAction.Next, otherPermissionsAfterSettings(listOf(OtherPermission.CAMERA), 34) { it in granted })
        // 고른 것을 다 받지 않았으면 다음 권한을 저절로 묻지 않고 머문다
        assertEquals(
            OtherPermissionsAction.Stay,
            otherPermissionsAfterSettings(listOf(OtherPermission.CAMERA, OtherPermission.NOTIFICATIONS), 34) { it in granted },
        )
    }

    @Test
    fun alwaysStepSkippedWhenAlwaysAllowAlreadyGranted() {
        // 10 은 ④ 권한 창에서 바로 항상 허용을 고를 수 있고, 이미 항상 허용을 켜 둔 기기도 있다: ⑤ 없이 ⑥으로
        assertFalse(needsAlwaysStep(sdkInt = 29, foregroundGranted = true, backgroundGranted = true))
        assertFalse(needsAlwaysStep(sdkInt = 34, foregroundGranted = true, backgroundGranted = true))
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
        // 11+ 는 위치 권한 설정 화면이 떠서 앱이 멈췄는지로 본다
        assertTrue(shouldOpenAppSettings(sdkInt = 34, granted = false, leftApp = false, paused = false))
        assertFalse(shouldOpenAppSettings(sdkInt = 34, granted = false, leftApp = true, paused = true))
        assertFalse(shouldOpenAppSettings(sdkInt = 34, granted = true, leftApp = false, paused = false))
        // 11+ 는 일시정지만으로는 설정 화면이 떴다고 보지 않는다
        assertTrue(shouldOpenAppSettings(sdkInt = 34, granted = false, leftApp = false, paused = true))
        // 10 은 앱 위에 권한 창이 떠서 일시정지만 된다. 창이 떴으면 거부도 사용자가 고른 것이다
        assertFalse(shouldOpenAppSettings(sdkInt = 29, granted = false, leftApp = false, paused = true))
        assertTrue(shouldOpenAppSettings(sdkInt = 29, granted = false, leftApp = false, paused = false))
        assertFalse(shouldOpenAppSettings(sdkInt = 29, granted = true, leftApp = false, paused = false))
        // 9 이하는 ⑤가 없다
        assertFalse(shouldOpenAppSettings(sdkInt = 28, granted = false, leftApp = false, paused = false))
    }

    @Test
    fun openSettingsMovesOnOnlyWithPreciseAndAlwaysAllow() {
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAction(PRECISE, backgroundGranted = true))
        // 받기 전에는 거부한 적이 있어도 '설정 열기'를 누를 때마다 먼저 묻는다(앱 정보 설정은 시스템이 막았을 때만)
        assertEquals(AlwaysAllowAction.ASK_ALWAYS, alwaysAllowAction(PRECISE, backgroundGranted = false))
    }

    @Test
    fun noLocationStaysOnAlwaysStepAndAsksLocationFirst() {
        // ④에서 위치 권한 창이 막혀 넘어왔거나 설정에서 위치 권한을 아예 껐다: ④로 돌려보내지 않고 ⑤에서 위치부터 묻는다
        for (background in listOf(false, true)) {
            assertEquals(AlwaysAllowAction.ASK_LOCATION, alwaysAllowAction(NONE, background))
            assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(NONE, background))
            assertEquals(AlwaysAllowPills(precise = false, always = background), alwaysAllowPills(NONE, background))
        }
        // 위치 권한 창이 떴는데 거절함: ⑤에 머문다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterLocationAsk(NONE, paused = true))
        // 시스템이 막아 창 없이 바로 거부가 옴: 앱 정보 설정으로
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterLocationAsk(NONE, paused = false))
        // 항상 허용을 묻는 사이 설정에서 위치 권한을 아예 꺼도 ⑤에 머문다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = false, leftApp = true, paused = true))
    }

    @Test
    fun approximateOnlyStaysOnAlwaysStep() {
        // 12+ 설정에서 '항상 허용'을 고르며 '정확한 위치 사용'을 끈 경우: ⑤에 머문다
        for (background in listOf(false, true)) {
            assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = background, leftApp = true, paused = true))
            assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(APPROXIMATE, background))
        }
    }

    @Test
    fun asksPreciseFirstThenAlwaysAllow() {
        // 대략적인 위치만 있으면 항상 허용이 있어도 정확한 위치부터 다시 묻는다
        assertEquals(AlwaysAllowAction.ASK_LOCATION, alwaysAllowAction(APPROXIMATE, backgroundGranted = false))
        assertEquals(AlwaysAllowAction.ASK_LOCATION, alwaysAllowAction(APPROXIMATE, backgroundGranted = true))
        // 정확한 위치를 받고 돌아오면 머물고, 다음 누름부터 항상 허용을 묻는다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterLocationAsk(PRECISE, paused = true))
        assertEquals(AlwaysAllowAction.ASK_ALWAYS, alwaysAllowAction(PRECISE, backgroundGranted = false))
        // 항상 허용은 이미 있었으면 바로 '완료'
        assertEquals(AlwaysAllowButton.DONE, alwaysAllowButton(PRECISE, backgroundGranted = true))
    }

    @Test
    fun locationAskOpensAppSettingsOnlyWhenBlocked() {
        // 정확한 위치로 바꾸는 창이 떴는데 거절함: ⑤에 머문다
        var visit = AlwaysAllowVisit().asking().appPaused()
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterLocationAsk(APPROXIMATE, visit.paused))
        // 시스템이 막아 창 없이 바로 거부가 옴: 앱 정보 설정으로
        visit = visit.asking()
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterLocationAsk(APPROXIMATE, visit.paused))
        // 창 없이 와도 정확한 위치가 있으면 머문다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterLocationAsk(PRECISE, paused = false))
    }

    @Test
    fun pillsFollowEachGrant() {
        assertEquals(AlwaysAllowPills(precise = true, always = true), alwaysAllowPills(PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowPills(precise = true, always = false), alwaysAllowPills(PRECISE, backgroundGranted = false))
        assertEquals(AlwaysAllowPills(precise = false, always = true), alwaysAllowPills(APPROXIMATE, backgroundGranted = true))
        assertEquals(AlwaysAllowPills(precise = false, always = false), alwaysAllowPills(APPROXIMATE, backgroundGranted = false))
        assertEquals(AlwaysAllowPills(precise = false, always = false), alwaysAllowPills(NONE, backgroundGranted = false))
    }

    @Test
    fun deniedAlwaysAllowStaysOnStep() {
        // 항상 허용을 받고 돌아와도 넘기지 않는다. '완료'를 눌러야 ⑥으로 간다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = true, leftApp = true, paused = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(29, granted = true, leftApp = false, paused = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = true, leftApp = false, paused = false))
        // 설정 화면 · 권한 창이 떴는데 항상 허용을 안 골랐으면 ⑥으로 넘기지 않고 ⑤에 머문다
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = false, leftApp = true, paused = true))
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(29, granted = false, leftApp = false, paused = true))
        // 시스템이 요청을 막아 아무것도 안 띄웠으면 앱 정보 설정을 직접 연다
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterAsk(34, granted = false, leftApp = false, paused = false))
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterAsk(29, granted = false, leftApp = false, paused = false))
    }

    @Test
    fun buttonTurnsDoneOnlyWithPreciseAndAlwaysAllow() {
        assertEquals(AlwaysAllowButton.DONE, alwaysAllowButton(PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(PRECISE, backgroundGranted = false))
        assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(APPROXIMATE, backgroundGranted = true))
        assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(NONE, backgroundGranted = true))
    }

    @Test
    fun doneButtonFollowsSettingsAfterAppInfo() {
        // 앱 정보에서 정확한 위치와 항상 허용을 다 켜고 돌아옴: ⑤에 머물고 버튼이 '완료'가 된다. 누르면 ⑥으로
        assertEquals(AlwaysAllowButton.DONE, alwaysAllowButton(PRECISE, backgroundGranted = true))
        assertEquals(AlwaysAllowAction.NEXT, alwaysAllowAction(PRECISE, backgroundGranted = true))
        // 하나라도 빠졌으면 '설정 열기' 그대로이고 빠진 것부터 묻는다
        assertEquals(AlwaysAllowButton.OPEN_SETTINGS, alwaysAllowButton(PRECISE, backgroundGranted = false))
        assertEquals(AlwaysAllowAction.ASK_ALWAYS, alwaysAllowAction(PRECISE, backgroundGranted = false))
        assertEquals(AlwaysAllowAction.ASK_LOCATION, alwaysAllowAction(NONE, backgroundGranted = false))
    }

    @Test
    fun visitTracksAppTrips() {
        val stopped = AlwaysAllowVisit().appStopped()
        assertTrue(stopped.leftApp)
        assertTrue(stopped.paused)
        // 다시 물을 때는 앱이 가려졌는지 · 일시정지됐는지만 새로 본다
        assertFalse(stopped.asking().leftApp)
        assertFalse(stopped.asking().paused)

        // 10 의 앱 안 권한 창은 일시정지만 시킨다
        val paused = AlwaysAllowVisit().asking().appPaused()
        assertTrue(paused.paused)
        assertFalse(paused.leftApp)
    }

    @Test
    fun askFirstEveryPressThenAppSettingsOnlyWhenBlocked() {
        // 11+ 첫 누름: 위치 권한 설정 화면이 떴다가 항상 허용 없이 돌아옴 → ⑤에 머묾
        var visit = AlwaysAllowVisit()
        assertEquals(AlwaysAllowAction.ASK_ALWAYS, alwaysAllowAction(PRECISE, backgroundGranted = false))
        visit = visit.asking().appPaused().appStopped()
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(34, granted = false, leftApp = visit.leftApp, paused = visit.paused))

        // 두 번째 누름도 먼저 묻는다. 시스템이 막아 아무것도 안 띄웠을 때만 앱 정보 설정으로
        assertEquals(AlwaysAllowAction.ASK_ALWAYS, alwaysAllowAction(PRECISE, backgroundGranted = false))
        visit = visit.asking()
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterAsk(34, granted = false, leftApp = visit.leftApp, paused = visit.paused))

        // 10 도 같다: 권한 창에서 거부하면 머물고, 창이 더 안 뜨면 앱 정보 설정으로
        visit = AlwaysAllowVisit().asking().appPaused()
        assertEquals(AlwaysAllowAction.STAY, alwaysAllowAfterAsk(29, granted = false, leftApp = visit.leftApp, paused = visit.paused))
        visit = visit.asking()
        assertEquals(AlwaysAllowAction.OPEN_APP_SETTINGS, alwaysAllowAfterAsk(29, granted = false, leftApp = visit.leftApp, paused = visit.paused))
    }

    private companion object {
        val PRECISE = LocationAccess.PRECISE
        val APPROXIMATE = LocationAccess.APPROXIMATE
        val NONE = LocationAccess.NONE
    }
}
