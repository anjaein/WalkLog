package com.example.walklog.feature.auth.permission

import android.Manifest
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
}
