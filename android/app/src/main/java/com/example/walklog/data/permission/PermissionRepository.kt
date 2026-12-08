package com.example.walklog.data.permission

/**
 * 지금 받은 런타임 권한. 화면 · ViewModel 이 Android 권한 API 를 직접 부르지 않게 이 뒤로 숨긴다.
 * 권한을 묻는 시스템 창은 Activity 가 있어야 해서 화면이 띄운다.
 */
interface PermissionRepository {
    fun isGranted(permission: String): Boolean

    /** 앱 사용 중 위치를 어느 정도로 받았는지. */
    fun locationAccess(): LocationAccess

    /** '항상 허용'을 받았는지. 9 이하는 앱 사용 중 허용이 곧 항상 허용이라 true. */
    fun hasBackgroundLocation(): Boolean

    /**
     * 앱 안에서 위치 권한 창을 띄운 적이 있는지. 첫 창을 아무것도 고르지 않고 닫으면 '이유 안내' 값이 그대로 false 라서,
     * 그 값만으로는 처음 묻는 것과 시스템이 더 묻지 않는 것을 가를 수 없다.
     */
    fun wasLocationRequested(): Boolean

    fun markLocationRequested()
}

enum class LocationAccess {
    NONE,

    // 12부터 권한 창에서 '대략적인 위치'를 고르면 COARSE 만 받는다
    APPROXIMATE,

    PRECISE,
}

fun locationAccessOf(fineGranted: Boolean, coarseGranted: Boolean): LocationAccess = when {
    fineGranted -> LocationAccess.PRECISE
    coarseGranted -> LocationAccess.APPROXIMATE
    else -> LocationAccess.NONE
}
