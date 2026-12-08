package com.example.walklog.feature.auth.permission

import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.walklog.R
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ⑥ 나머지 권한. 카드를 눌러 고르고 '허용하기'를 누르면, 고른 것 중 아직 받지 않은 것만 신체 활동 → 사진 → 카메라 → 알림 순서로 하나씩 묻는다.
 * 하나라도 거부하면 다음 것은 묻지 않고 ⑥에 머문다. 거부한 카드는 고른 채로 남아서 '허용하기'를 다시 누르면 그것부터 묻고, 고른 것을 다 받으면 onNext(⑦).
 * 여러 번 거부해 시스템이 창을 띄우지 않으면 앱 정보 설정을 열고, 돌아오면 고른 것을 다 받았을 때만 onNext 로 간다.
 * '나중에 할게요'는 받지 않아도 onNext.
 * 받았는지 확인은 PermissionRepository 가 하고 고른 카드와 묻는 중인 권한만 기억하면 돼서 ViewModel 없이 화면 상태(rememberSaveable)로 둔다.
 */
@Composable
fun OtherPermissionsRoute(permissions: PermissionRepository, onBack: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latestNext by rememberUpdatedState(onNext)
    val sdkInt = Build.VERSION.SDK_INT
    // 화면이 다시 만들어져도(회전 등) 묻던 권한의 결과를 이어서 처리하도록 저장해 둔다
    var asking by rememberSaveable { mutableStateOf<OtherPermission?>(null) }
    var selected by rememberSaveable { mutableStateOf(emptyList<OtherPermission>()) }
    var granted by rememberSaveable {
        mutableStateOf(OtherPermission.entries.filter { it.isGranted(sdkInt, permissions::isGranted) })
    }
    // 묻는 사이 Activity 가 일시정지됐는지. 권한 창이 실제로 떴는지 이것으로 본다(⑤와 같은 방식)
    var paused by rememberSaveable { mutableStateOf(false) }

    // 물은 결과 그대로가 아니라 지금 실제로 받았는지로 표시한다(거부한 권한에 체크가 붙지 않게)
    val refresh = {
        granted = OtherPermission.entries.filter { it.isGranted(sdkInt, permissions::isGranted) }
        selected = otherPermissionsSelectionAfterCheck(selected, sdkInt, permissions::isGranted)
    }

    lateinit var settle: (OtherPermissionsAction) -> Unit
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        settle(asking?.let { otherPermissionsAfterAsk(it, selected, sdkInt, permissions::isGranted, paused) } ?: OtherPermissionsAction.Stay)
    }
    val appSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        settle(otherPermissionsAfterSettings(selected, sdkInt, permissions::isGranted))
    }
    settle = { action ->
        refresh()
        asking = null
        when (action) {
            is OtherPermissionsAction.Ask -> {
                asking = action.permission
                paused = false
                request.launch(action.permission.requestPermissions(sdkInt).toTypedArray())
            }
            OtherPermissionsAction.Next -> latestNext()
            OtherPermissionsAction.OpenAppSettings -> try {
                appSettings.launch(context.appDetailsSettingsIntent())
            } catch (_: ActivityNotFoundException) {
                // 설정 화면이 없는 기기면 ⑥에 머물고, '허용하기'를 다시 누르면 고른 것 중 받지 않은 것부터 다시 묻는다
            }
            OtherPermissionsAction.Stay -> Unit
        }
    }

    // 결과 처리기(위 launcher 등록)보다 뒤에 둔다. 다시 만들어진 화면에서는 관찰자를 붙이는 순간 ON_RESUME 이 바로 오는데,
    // 그 전에 등록에서 밀린 권한 결과를 먼저 받아 다음 권한 묻기를 이어 가야 한다
    val activityLifecycle = (activity as? LifecycleOwner)?.lifecycle
    DisposableEffect(activityLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && activity?.isChangingConfigurations != true) paused = true
            if (event == Lifecycle.Event.ON_RESUME) {
                // 권한 결과는 ON_RESUME 보다 먼저 와서 asking 을 비우거나 다음 권한으로 바꾸며 paused 도 내린다.
                // 창이 떴다가(paused) 결과 없이 돌아왔을 때만 풀어 버튼이 꺼진 채 남지 않게 한다
                if (asking != null && paused) asking = null
                // ⑥ 밖(시스템 설정 등)에서 권한을 바꾸고 돌아온 경우도 카드에 반영한다
                refresh()
            }
        }
        activityLifecycle?.addObserver(observer)
        onDispose { activityLifecycle?.removeObserver(observer) }
    }

    val busy = asking != null
    OtherPermissionsScreen(
        selected = selected.toSet(),
        granted = granted.toSet(),
        allowEnabled = !busy && otherPermissionsAllowEnabled(selected, sdkInt, permissions::isGranted),
        busy = busy,
        onToggle = { kind -> selected = toggleOtherPermission(selected, kind) },
        onBack = onBack,
        onAllow = { settle(otherPermissionsOnAllow(selected, sdkInt, permissions::isGranted)) },
        onLater = { latestNext() },
    )
}

@Composable
fun OtherPermissionsScreen(
    selected: Set<OtherPermission>,
    granted: Set<OtherPermission>,
    allowEnabled: Boolean,
    busy: Boolean,
    onToggle: (OtherPermission) -> Unit,
    onBack: () -> Unit,
    onAllow: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    OnboardingScaffold(
        section = OnboardingSection.OTHER_PERMISSIONS,
        onBack = onBack,
        modifier = modifier,
        actions = {
            OnboardingActions(
                text = stringResource(R.string.onboarding_perm_allow),
                onClick = onAllow,
                enabled = allowEnabled,
                laterEnabled = !busy,
                onLater = onLater,
            )
        },
    ) {
        Spacer(Modifier.height(spacing.s8))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_others_eyebrow),
            title = stringResource(R.string.onboarding_perm_others_title),
            body = stringResource(R.string.onboarding_perm_others_body),
        )
        Spacer(Modifier.height(spacing.s24 + spacing.s2))
        Column(
            modifier = Modifier.padding(horizontal = spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            OtherPermission.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                    row.forEach { kind ->
                        val state = when (kind) {
                            in granted -> PermissionCardState.GRANTED
                            in selected -> PermissionCardState.SELECTED
                            else -> PermissionCardState.UNSELECTED
                        }
                        PermissionCard(
                            kind = kind,
                            state = state,
                            enabled = !busy,
                            onToggle = { onToggle(kind) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private enum class PermissionCardState { UNSELECTED, SELECTED, GRANTED }

@Composable
private fun PermissionCard(
    kind: OtherPermission,
    state: PermissionCardState,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val shape = WalkLogTheme.shapes.widget
    val doneLabel = stringResource(R.string.onboarding_perm_done)
    val granted = state == PermissionCardState.GRANTED
    val selected = state == PermissionCardState.SELECTED
    Box(
        modifier = modifier
            .height(OnboardingDimensions.permissionCardHeight)
            .clip(shape)
            .background(colors.surface, shape)
            .border(if (selected) sizes.hairline * 2 else sizes.hairline, if (selected) colors.ink else colors.hairline, shape)
            // 받은 권한은 끌 수 없어서 켜진 채로 막아 둔다
            .toggleable(
                value = selected || granted,
                enabled = enabled && !granted,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .semantics(mergeDescendants = true) { if (granted) stateDescription = doneLabel },
    ) {
        Box(Modifier.padding(start = spacing.s20, top = spacing.s20)) {
            when (kind) {
                OtherPermission.PHOTOS -> {
                    PrintPhoto(R.drawable.onboarding_print_forest, large = false, modifier = Modifier.offset(x = spacing.s12 + spacing.s2, y = spacing.s2).rotate(PHOTO_BACK_TILT))
                    PrintPhoto(
                        R.drawable.onboarding_print_alley,
                        large = false,
                        modifier = Modifier.offset(x = spacing.s32 + spacing.s16, y = spacing.s6).rotate(PHOTO_FRONT_TILT),
                    )
                }
                else -> PermissionTile(kind.icon(), kind.tileColor(), kind.tileTilt())
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = spacing.s20 - sizes.hairline, bottom = spacing.s32),
        ) {
            Text(stringResource(kind.titleRes()), style = WalkLogTheme.typography.bodyBold, color = colors.ink)
            Spacer(Modifier.height(spacing.s4))
            Text(stringResource(kind.descriptionRes()), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(spacing.s16)
                .size(sizes.icon)
                .then(
                    when (state) {
                        PermissionCardState.UNSELECTED -> Modifier.border(sizes.hairline * 2, colors.routeDay, WalkLogTheme.shapes.pill)
                        PermissionCardState.SELECTED -> Modifier.background(colors.ink, WalkLogTheme.shapes.pill)
                        PermissionCardState.GRANTED -> Modifier.background(colors.routeDay, WalkLogTheme.shapes.pill)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (state != PermissionCardState.UNSELECTED) {
                Icon(
                    WalkLogIcons.Check,
                    contentDescription = null,
                    tint = colors.surface,
                    modifier = Modifier.size(OnboardingDimensions.checkIcon),
                )
            }
        }
    }
}

@Composable
private fun PermissionTile(icon: ImageVector, color: Color, tilt: Float) {
    Box(
        modifier = Modifier
            .padding(WalkLogTheme.spacing.s4)
            .size(OnboardingDimensions.permissionTile)
            .rotate(tilt)
            .background(color, WalkLogTheme.shapes.modal),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = WalkLogTheme.colors.ink, modifier = Modifier.size(OnboardingDimensions.permissionTileIcon))
    }
}

private fun OtherPermission.titleRes(): Int = when (this) {
    OtherPermission.ACTIVITY -> R.string.onboarding_perm_activity
    OtherPermission.PHOTOS -> R.string.onboarding_perm_photos
    OtherPermission.CAMERA -> R.string.onboarding_perm_camera
    OtherPermission.NOTIFICATIONS -> R.string.onboarding_perm_notifications
}

private fun OtherPermission.descriptionRes(): Int = when (this) {
    OtherPermission.ACTIVITY -> R.string.onboarding_perm_activity_desc
    OtherPermission.PHOTOS -> R.string.onboarding_perm_photos_desc
    OtherPermission.CAMERA -> R.string.onboarding_perm_camera_desc
    OtherPermission.NOTIFICATIONS -> R.string.onboarding_perm_notifications_desc
}

private fun OtherPermission.icon(): ImageVector = when (this) {
    OtherPermission.ACTIVITY -> WalkLogIcons.Footprints
    OtherPermission.CAMERA -> WalkLogIcons.Camera
    else -> WalkLogIcons.Bell
}

@Composable
private fun OtherPermission.tileColor(): Color = when (this) {
    OtherPermission.ACTIVITY -> WalkLogTheme.colors.tomato
    OtherPermission.CAMERA -> WalkLogTheme.colors.mint
    else -> WalkLogTheme.colors.lemon
}

private fun OtherPermission.tileTilt(): Float = when (this) {
    OtherPermission.ACTIVITY -> TILE_TILT_ACTIVITY
    OtherPermission.CAMERA -> TILE_TILT_CAMERA
    else -> TILE_TILT_NOTIFICATIONS
}

// 피그마 793:5145 기울기
private const val TILE_TILT_ACTIVITY = 7f
private const val TILE_TILT_CAMERA = -6f
private const val TILE_TILT_NOTIFICATIONS = 5f
private const val PHOTO_BACK_TILT = 9f
private const val PHOTO_FRONT_TILT = -7f

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun OtherPermissionsScreenPreview() {
    WalkLogTheme {
        OtherPermissionsScreen(
            selected = setOf(OtherPermission.CAMERA),
            granted = setOf(OtherPermission.ACTIVITY),
            allowEnabled = true,
            busy = false,
            onToggle = {},
            onBack = {},
            onAllow = {},
            onLater = {},
        )
    }
}
