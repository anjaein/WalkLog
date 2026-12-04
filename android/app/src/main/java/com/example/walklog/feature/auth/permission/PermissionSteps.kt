package com.example.walklog.feature.auth.permission

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import com.example.walklog.data.permission.LocationAccess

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

/**
 * ⑥ '허용하기'를 누르면 차례로 띄울 권한 묻기. 이 버전에 없는 권한과 이미 받은 권한은 뺀다.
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

/** ④에서 정확한 위치를 받은 뒤 ⑤ '항상 허용'을 보여 줄지. 9 이하는 앱 사용 중 허용이 곧 항상 허용이라 필요 없다. */
internal fun needsAlwaysStep(sdkInt: Int, foregroundGranted: Boolean, backgroundGranted: Boolean): Boolean =
    foregroundGranted && sdkInt >= Build.VERSION_CODES.Q && !backgroundGranted

/**
 * ⑤에서 항상 허용을 물은 결과로 앱 정보 설정 화면을 따로 열지.
 * 11부터는 항상 허용을 물으면 시스템이 위치 권한 설정 화면을 대신 여는데, 이미 여러 번 거부했으면 아무것도 안 띄우고 바로 거부로 돌아온다.
 * 그때(앱 화면을 벗어난 적이 없을 때)만 앱 정보 설정을 직접 연다.
 */
internal fun shouldOpenAppSettings(sdkInt: Int, granted: Boolean, leftApp: Boolean): Boolean =
    sdkInt >= Build.VERSION_CODES.R && !granted && !leftApp

/** ⑤에서 할 일. 정확한 위치와 항상 허용을 다 받기 전에는 ⑥으로 갈 수 없다. */
enum class AlwaysAllowAction {
    // 정확한 위치와 항상 허용을 다 받음: ⑥으로
    NEXT,

    // 정확한 위치가 없어짐(12부터 설정에서 '항상 허용'과 함께 '정확한 위치 사용'을 끌 수 있다): ④로 돌아간다
    BACK_TO_LOCATION,

    // 항상 허용을 묻는다(10은 앱 안 권한 창, 11부터는 시스템이 위치 권한 설정 화면을 대신 연다)
    ASK,

    // 앱 정보 설정을 바로 연다
    OPEN_APP_SETTINGS,

    // 받지 못함: ⑤에 머물고 '설정 열기'를 다시 누를 수 있다
    STAY,
}

/** ⑤를 떠날 수 있으면 어디로 갈지([AlwaysAllowAction.NEXT] · [AlwaysAllowAction.BACK_TO_LOCATION]), 아직 못 떠나면 null. */
private fun alwaysAllowExit(access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowAction? = when {
    access != LocationAccess.PRECISE -> AlwaysAllowAction.BACK_TO_LOCATION
    backgroundGranted -> AlwaysAllowAction.NEXT
    else -> null
}

/**
 * ⑤ '설정 열기'를 눌렀을 때 [AlwaysAllowAction]. [deniedBefore]는 이 화면에서 항상 허용을 물어 거부된 적이 있는지다.
 * 10은 앱 안 권한 창에서 거부하면 shouldOpenAppSettings 가 설정을 열지 않는데, 두 번 거부하면 창이 더 뜨지 않아 버튼이 아무 일도 안 하게 된다.
 * 그래서 10은 한 번 거부된 뒤부터 앱 정보 설정을 바로 연다.
 */
internal fun alwaysAllowAction(
    sdkInt: Int,
    access: LocationAccess,
    backgroundGranted: Boolean,
    deniedBefore: Boolean,
): AlwaysAllowAction = alwaysAllowExit(access, backgroundGranted) ?: when {
    sdkInt == Build.VERSION_CODES.Q && deniedBefore -> AlwaysAllowAction.OPEN_APP_SETTINGS
    else -> AlwaysAllowAction.ASK
}

/** ⑤에서 항상 허용을 물은 결과로 할 일. 떠날 수 없는데 시스템이 아무것도 안 띄웠으면 앱 정보 설정을 열고, 아니면 ⑤에 머문다. */
internal fun alwaysAllowAfterAsk(sdkInt: Int, access: LocationAccess, granted: Boolean, leftApp: Boolean): AlwaysAllowAction =
    alwaysAllowExit(access, granted)
        ?: if (shouldOpenAppSettings(sdkInt, granted, leftApp)) AlwaysAllowAction.OPEN_APP_SETTINGS else AlwaysAllowAction.STAY

/** ⑤에서 앱 정보 설정에 다녀온 결과로 할 일. 떠날 수 없으면 ⑤에 머문다. */
internal fun alwaysAllowAfterAppSettings(access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowAction =
    alwaysAllowExit(access, backgroundGranted) ?: AlwaysAllowAction.STAY

/**
 * ⑤가 다시 보일 때(ON_RESUME) 할 일. 앱 밖(권한 창 · 설정 화면, 사용자가 직접 연 설정 포함)에 다녀왔을 때([returningFromOutside])만 떠날지 본다.
 * ⑥ · ④에서 뒤로 돌아왔을 때는 넘기지 않는다(그때 다시 넘기면 뒤로 가기가 막힌다).
 */
internal fun alwaysAllowOnResume(returningFromOutside: Boolean, access: LocationAccess, backgroundGranted: Boolean): AlwaysAllowAction =
    if (returningFromOutside) alwaysAllowAfterAppSettings(access, backgroundGranted) else AlwaysAllowAction.STAY

/**
 * ⑤가 기억해 두는 상태.
 * [leftApp]: 항상 허용을 묻는 사이 앱이 가려졌는지. 시스템이 설정 화면을 실제로 띄웠는지는 결과만으로 알 수 없어서 이것으로 본다.
 * [returning]: 앱 밖에 다녀와서, 다음 ON_RESUME 에서 한 번 확인할 차례인지.
 * [deniedBefore]: 이 화면에서 항상 허용을 물어 거부된 적이 있는지.
 */
internal data class AlwaysAllowVisit(
    val leftApp: Boolean = false,
    val returning: Boolean = false,
    val deniedBefore: Boolean = false,
) {
    fun asking() = copy(leftApp = false)

    fun appStopped() = copy(leftApp = true, returning = true)

    fun resumed() = copy(returning = false)

    fun asked(granted: Boolean) = if (granted) this else copy(deniedBefore = true)

    // 설정 화면이 없는 기기면 '설정 열기'를 다시 눌렀을 때 권한 창부터 다시 띄워 본다
    fun appSettingsMissing() = copy(deniedBefore = false)

    // 권한 결과는 ON_RESUME 보다 먼저 와서, 그걸로 ⑤를 떠나면 ⑤는 ON_RESUME 을 받지 못한다.
    // 다녀오던 표시를 여기서 지워야 ⑥ · ④에서 뒤로 돌아왔을 때 ON_RESUME 이 다시 넘기지 않는다
    fun leaving() = copy(returning = false)
}

/** ④ 아래 버튼이 할 일. 정확한 위치를 받기 전에는 ④를 떠날 수 없다. */
enum class LocationAsk {
    // 처음 들어옴: '위치 허용하기'
    FIRST,

    // 거부했거나 대략적인 위치만 줬고 권한 창을 다시 띄울 수 있음: 이유와 '다시 허용하기'
    RETRY,

    // 권한 창이 더 뜨지 않음(다시 묻지 않음, 대략적 → 정확 전환을 거절함 등): 이유와 '설정 열기'
    SETTINGS,
}

/**
 * ④에서 권한 창을 닫고 돌아왔는데 정확한 위치가 아직 없을 때 다음 [LocationAsk].
 * [dialogShown]은 묻는 사이 화면이 일시정지(ON_PAUSE)됐는지다. 창이 더 뜨지 않는 상태면 시스템이 창 없이 바로 거부로 돌려준다.
 * [rationaleBefore] · [rationaleAfter]는 묻기 전후의 shouldShowRequestPermissionRationale(정확한 위치).
 * 11부터 한 번 거부하면 true 가 되고, 두 번 거부하면(대략적 → 정확 전환을 거절해도) 창이 더 뜨지 않으면서 false 로 돌아간다.
 * 창이 떴는데 전후 모두 false 면 처음 뜬 창을 바깥을 눌러 닫은 것이라 한 번 더 묻게 둔다.
 */
internal fun locationAskAfterDenied(
    current: LocationAsk,
    dialogShown: Boolean,
    rationaleBefore: Boolean,
    rationaleAfter: Boolean,
): LocationAsk = when {
    !dialogShown -> LocationAsk.SETTINGS
    rationaleAfter -> LocationAsk.RETRY
    rationaleBefore -> LocationAsk.SETTINGS
    current == LocationAsk.FIRST -> LocationAsk.RETRY
    else -> LocationAsk.SETTINGS
}

/**
 * ④가 다시 보일 때(ON_RESUME) 바로 다음 단계로 갈지. 권한 창이나 앱 설정에 다녀온 길([returningFromAsk])이고 정확한 위치가 있을 때만 간다.
 * ⑤ · ⑥에서 뒤로 돌아왔거나 앱을 다시 열었을 때는 넘기지 않는다(그때 다시 넘기면 뒤로 가기가 막힌다).
 */
internal fun shouldLeaveLocationStepOnResume(returningFromAsk: Boolean, access: LocationAccess): Boolean =
    returningFromAsk && access == LocationAccess.PRECISE
