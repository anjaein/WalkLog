package com.example.walklog.feature.auth.permission

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.photo.mediaLocationPermissions

/** ⑥에서 묻는 권한. 순서가 곧 묻는 순서다(신체 활동 → 사진 → 카메라 → 알림, 개발 메모 795:5493). */
enum class OtherPermission { ACTIVITY, PHOTOS, CAMERA, NOTIFICATIONS }

/** 이 OS 버전에서 [OtherPermission]을 받으려고 한 번에 물을 런타임 권한. 이 버전에는 물을 것이 없으면 빈 목록. */
// 버전은 Build.VERSION.SDK_INT 대신 받은 sdkInt 로 가리므로 Lint 가 알아보지 못한다
@SuppressLint("InlinedApi")
internal fun OtherPermission.runtimePermissions(sdkInt: Int): List<String> = when (this) {
    // 9 이하는 신체 활동이 설치 때 주는 권한이라 물을 것이 없다
    OtherPermission.ACTIVITY ->
        if (sdkInt >= Build.VERSION_CODES.Q) listOf(Manifest.permission.ACTIVITY_RECOGNITION) else emptyList()
    OtherPermission.PHOTOS -> when {
        // 14부터는 '일부 사진만 허용'도 고를 수 있어서, 그 결과를 받으려면 둘을 같이 묻는다
        sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt >= Build.VERSION_CODES.TIRAMISU -> listOf(Manifest.permission.READ_MEDIA_IMAGES)
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    OtherPermission.CAMERA -> listOf(Manifest.permission.CAMERA)
    // 12 이하는 알림 권한이 따로 없다
    OtherPermission.NOTIFICATIONS ->
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
}

/** ⑥에서 [OtherPermission]을 물을 때 실제로 띄우는 권한. 사진은 찍은 위치를 읽는 권한도 함께 묻는다(창 없이 같이 받는다). */
internal fun OtherPermission.requestPermissions(sdkInt: Int): List<String> =
    runtimePermissions(sdkInt) + if (this == OtherPermission.PHOTOS) mediaLocationPermissions(sdkInt).toList() else emptyList()

/**
 * ⑥에서 아직 물어야 할 권한 묻기(묻는 순서대로). 이 버전에 없는 권한과 이미 받은 권한은 뺀다.
 * 사진은 일부만 허용해도 받은 것으로 친다.
 */
internal fun otherPermissionRequests(sdkInt: Int, isGranted: (String) -> Boolean): List<Pair<OtherPermission, List<String>>> =
    OtherPermission.entries.mapNotNull { kind ->
        if (kind.isGranted(sdkInt, isGranted)) null else kind to kind.runtimePermissions(sdkInt)
    }

/** 이 버전에서 [OtherPermission]을 받은 상태인지. 물을 것이 없는 버전이면 받은 것으로 친다. 사진은 일부만 허용해도 받은 것이다. */
internal fun OtherPermission.isGranted(sdkInt: Int, isGranted: (String) -> Boolean): Boolean {
    val permissions = runtimePermissions(sdkInt)
    return permissions.isEmpty() || permissions.any(isGranted)
}

/** ⑥에서 할 일. */
sealed interface OtherPermissionsAction {
    // 이 권한을 묻는다
    data class Ask(val permission: OtherPermission) : OtherPermissionsAction

    // 고른 권한을 다 받음: ⑦로
    data object Next : OtherPermissionsAction

    // ⑥에 머문다. '허용하기'를 다시 누르면 고른 것 중 아직 받지 않은 것부터 다시 묻는다
    data object Stay : OtherPermissionsAction

    // 앱 정보 설정을 연다(시스템이 요청을 막아 아무것도 띄우지 않았을 때)
    data object OpenAppSettings : OtherPermissionsAction
}

/** ⑥에서 [selected]로 고른 것 중 아직 받지 않아 물어야 할 권한(묻는 순서대로). */
internal fun otherPermissionsToAsk(
    selected: Collection<OtherPermission>,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
): List<OtherPermission> = otherPermissionRequests(sdkInt, isGranted).map { it.first }.filter { it in selected }

/** ⑥ '허용하기'가 눌리는지. 고른 것 중 아직 받지 않은 권한이 하나라도 있어야 한다. */
internal fun otherPermissionsAllowEnabled(selected: Collection<OtherPermission>, sdkInt: Int, isGranted: (String) -> Boolean): Boolean =
    otherPermissionsToAsk(selected, sdkInt, isGranted).isNotEmpty()

/** ⑥ 카드 선택에서 받은 권한을 뺀다. 받은 카드는 '받음' 표시로 바뀌고 고를 수 없다. 거부한 권한은 고른 채로 남는다. */
internal fun otherPermissionsSelectionAfterCheck(
    selected: Collection<OtherPermission>,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
): List<OtherPermission> = selected.filterNot { it.isGranted(sdkInt, isGranted) }

/** ⑥ 카드를 눌렀을 때 선택을 켜고 끈다. 순서는 늘 묻는 순서로 둔다. */
internal fun toggleOtherPermission(selected: Collection<OtherPermission>, kind: OtherPermission): List<OtherPermission> =
    OtherPermission.entries.filter { if (it == kind) it !in selected else it in selected }

/** ⑥ '허용하기'를 눌렀을 때. 고른 것 중 아직 받지 않은 첫 번째를 묻는다. 물을 것이 없으면(버튼이 꺼져 있어야 하는 상태) 머문다. */
internal fun otherPermissionsOnAllow(
    selected: Collection<OtherPermission>,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
): OtherPermissionsAction =
    otherPermissionsToAsk(selected, sdkInt, isGranted).firstOrNull()?.let { OtherPermissionsAction.Ask(it) }
        ?: OtherPermissionsAction.Stay

/**
 * ⑥에서 [asked]를 물은 결과로 할 일. 받았으면 고른 것 중 다음 것을 묻고(다 받았으면 ⑦), 거부했으면 다음 것은 묻지 않고 멈춘다.
 * 여러 번 거부해 시스템이 창 없이 바로 거부를 돌려줬으면([paused]가 false) 앱 정보 설정을 연다. 판단 방식은 ⑤와 같다.
 */
internal fun otherPermissionsAfterAsk(
    asked: OtherPermission,
    selected: Collection<OtherPermission>,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
    paused: Boolean,
): OtherPermissionsAction = when {
    asked.isGranted(sdkInt, isGranted) ->
        otherPermissionsToAsk(selected, sdkInt, isGranted).firstOrNull()?.let { OtherPermissionsAction.Ask(it) }
            ?: OtherPermissionsAction.Next
    paused -> OtherPermissionsAction.Stay
    else -> OtherPermissionsAction.OpenAppSettings
}

/** ⑥이 앱 정보 설정에서 돌아왔을 때. 고른 권한을 다 받았으면 ⑦로 가고, 아니면 다음 권한을 저절로 묻지 않고 머문다. */
internal fun otherPermissionsAfterSettings(
    selected: Collection<OtherPermission>,
    sdkInt: Int,
    isGranted: (String) -> Boolean,
): OtherPermissionsAction =
    if (otherPermissionsToAsk(selected, sdkInt, isGranted).isEmpty()) OtherPermissionsAction.Next else OtherPermissionsAction.Stay

/**
 * ④에서 정확한 위치를 받은 뒤 ⑤ '항상 허용'을 보여 줄지. 항상 허용을 이미 받아 둔 경우에만 ⑤를 건너뛰고 ⑥으로 간다.
 * 9 이하는 앱 사용 중 허용이 곧 항상 허용이라 필요 없다.
 */
internal fun needsAlwaysStep(sdkInt: Int, foregroundGranted: Boolean, backgroundGranted: Boolean): Boolean =
    foregroundGranted && sdkInt >= Build.VERSION_CODES.Q && !backgroundGranted

/**
 * ⑤에서 항상 허용을 물은 결과로 앱 정보 설정 화면을 따로 열지.
 * 안드로이드는 항상 허용 요청을 여러 번 거부하면 더 띄우지 않고 바로 거부로 돌려준다. 그때만 앱 정보 설정을 직접 연다.
 * 무엇이 떴는지는 결과만으로 알 수 없어서 묻는 사이 앱이 가려졌는지로 본다.
 * 11부터는 시스템이 위치 권한 설정 화면을 열어 앱이 멈추고([leftApp]), 10은 앱 위에 권한 창이 떠서 일시정지만 된다([paused]).
 */
internal fun shouldOpenAppSettings(sdkInt: Int, granted: Boolean, leftApp: Boolean, paused: Boolean): Boolean = when {
    granted -> false
    sdkInt >= Build.VERSION_CODES.R -> !leftApp
    sdkInt == Build.VERSION_CODES.Q -> !paused
    else -> false
}

/** ⑤에서 할 일. 정확한 위치와 항상 허용을 다 받고 '완료'를 누르기 전에는 ⑥으로 갈 수 없다. 위치 권한이 아예 없어도 ④로 돌려보내지 않는다. */
enum class AlwaysAllowAction {
    // '완료'를 누름(정확한 위치와 항상 허용을 다 받음): ⑥으로
    NEXT,

    // 위치 권한이 없거나 대략적인 위치만 있다: 정확한 위치를 묻는다(12부터 대략적이면 정확한 위치로 바꾸는 창이 뜬다)
    ASK_LOCATION,

    // 항상 허용을 묻는다(10은 앱 안 권한 창, 11부터는 시스템이 위치 권한 설정 화면을 대신 연다)
    ASK_ALWAYS,

    // 앱 정보 설정을 연다(시스템이 요청을 막아 아무것도 띄우지 않았을 때)
    OPEN_APP_SETTINGS,

    // ⑤에 머문다. 다 받았으면 아래 버튼이 '완료'가 된다
    STAY,
}

/** ⑤ 아래 버튼. */
enum class AlwaysAllowButton { OPEN_SETTINGS, DONE }

/** ⑤ 아래 버튼. 정확한 위치와 항상 허용을 다 받았으면 '완료', 아니면 '설정 열기'. */
internal fun alwaysAllowButton(access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowButton =
    if (access == LocationAccess.PRECISE && backgroundGranted) AlwaysAllowButton.DONE else AlwaysAllowButton.OPEN_SETTINGS

/** ⑤ 제목 아래 '정확한 위치' · '항상 허용' 알약이 켜졌는지. */
data class AlwaysAllowPills(val precise: Boolean, val always: Boolean)

internal fun alwaysAllowPills(access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowPills =
    AlwaysAllowPills(precise = access == LocationAccess.PRECISE, always = backgroundGranted)

/**
 * ⑤ 아래 버튼을 눌렀을 때 [AlwaysAllowAction]. 정확한 위치부터 묻고, 그게 있으면 항상 허용을 묻는다.
 * 다 받기 전에는 거부한 적이 있어도 매번 먼저 묻는다(앱 정보 설정은 시스템이 막았을 때만).
 */
internal fun alwaysAllowAction(access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowAction = when {
    access != LocationAccess.PRECISE -> AlwaysAllowAction.ASK_LOCATION
    backgroundGranted -> AlwaysAllowAction.NEXT
    else -> AlwaysAllowAction.ASK_ALWAYS
}

/** ⑤에서 항상 허용을 물은 결과로 할 일. 시스템이 아무것도 안 띄웠으면 앱 정보 설정을 열고, 아니면 받았어도 ⑤에 머문다('완료'를 눌러야 간다). */
internal fun alwaysAllowAfterAsk(sdkInt: Int, granted: Boolean, leftApp: Boolean, paused: Boolean): AlwaysAllowAction =
    if (shouldOpenAppSettings(sdkInt, granted, leftApp, paused)) AlwaysAllowAction.OPEN_APP_SETTINGS else AlwaysAllowAction.STAY

/**
 * ⑤에서 정확한 위치를 물은 결과로 할 일. 위치 권한 창과 정확한 위치로 바꾸는 창은 앱 위에 떠서 일시정지만 시킨다.
 * 여러 번 거절하면 창 없이 바로 거부가 와서([paused]가 false), 그때만 앱 정보 설정을 연다.
 */
internal fun alwaysAllowAfterLocationAsk(access: LocationAccess, paused: Boolean): AlwaysAllowAction =
    if (access != LocationAccess.PRECISE && !paused) AlwaysAllowAction.OPEN_APP_SETTINGS else AlwaysAllowAction.STAY

/**
 * ⑤가 기억해 두는 상태.
 * [leftApp]: 권한을 묻는 사이 앱이 가려졌는지(ON_STOP). 11부터 시스템이 설정 화면을 실제로 띄웠는지 이것으로 본다.
 * [paused]: 권한을 묻는 사이 앱이 일시정지됐는지(ON_PAUSE). 앱 위에 뜨는 권한 창(10의 항상 허용, 위치 권한 창)이 실제로 떴는지 이것으로 본다.
 */
internal data class AlwaysAllowVisit(
    val leftApp: Boolean = false,
    val paused: Boolean = false,
) {
    fun asking() = copy(leftApp = false, paused = false)

    fun appPaused() = copy(paused = true)

    fun appStopped() = copy(leftApp = true, paused = true)
}

/** ④에서 위치 권한을 물은 뒤 할 일. */
enum class LocationStepAction {
    // ⑤ 항상 허용으로
    ALWAYS_STEP,

    // 항상 허용을 이미 받아 둔 경우에만: ⑤를 건너뛰고 ⑥으로
    OTHER_PERMISSIONS,
}

/**
 * ④에서 위치 권한을 물은 결과로 할 일. 정확한 위치를 받지 못했으면(거절, 대략적인 위치만, 시스템이 막음) 모두 ⑤로 넘긴다.
 * 빠진 권한은 ⑤에서 다시 묻는다.
 */
internal fun locationStepAfterAsk(sdkInt: Int, access: LocationAccess, backgroundGranted: Boolean): LocationStepAction =
    if (access != LocationAccess.PRECISE ||
        needsAlwaysStep(sdkInt, foregroundGranted = true, backgroundGranted = backgroundGranted)
    ) {
        LocationStepAction.ALWAYS_STEP
    } else {
        LocationStepAction.OTHER_PERMISSIONS
    }
