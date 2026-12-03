package com.example.walklog.feature.auth.permission

import android.os.Build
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ⑥ 나머지 권한. '허용하기' 한 번에 신체 활동 → 사진 → 카메라 → 알림을 하나씩 묻고, 거부해도 다음 권한으로 넘어간다.
 * 다 물으면 onNext(⑦). '나중에 할게요'도 onNext.
 * 묻는 차례만 기억하면 되고 받았는지 확인은 PermissionRepository 가 해서 ViewModel 없이 화면 상태(rememberSaveable)로 둔다.
 */
@Composable
fun OtherPermissionsRoute(permissions: PermissionRepository, onBack: () -> Unit, onNext: () -> Unit) {
    val latestNext by rememberUpdatedState(onNext)
    // 화면이 다시 만들어져도(회전 등) 이어서 묻도록 차례와 끝난 것을 저장해 둔다
    var asking by rememberSaveable { mutableStateOf<OtherPermission?>(null) }
    var granted by rememberSaveable { mutableStateOf(emptyList<OtherPermission>()) }
    var queueIndex by rememberSaveable { mutableIntStateOf(0) }
    var queue by rememberSaveable { mutableStateOf(emptyList<OtherPermission>()) }

    lateinit var askNext: () -> Unit
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // 물은 결과 그대로가 아니라 지금 실제로 받았는지로 표시한다(거부한 권한에 체크가 붙지 않게)
        asking?.let { kind -> if (kind.isGranted(Build.VERSION.SDK_INT, permissions::isGranted)) granted = granted + kind }
        askNext()
    }
    askNext = {
        val kind = queue.getOrNull(queueIndex)
        if (kind == null) {
            asking = null
            latestNext()
        } else {
            queueIndex += 1
            asking = kind
            request.launch(kind.runtimePermissions(Build.VERSION.SDK_INT).toTypedArray())
        }
    }

    OtherPermissionsScreen(
        asking = asking,
        granted = granted.toSet(),
        busy = asking != null,
        onBack = onBack,
        onAllow = {
            val requests = otherPermissionRequests(Build.VERSION.SDK_INT, permissions::isGranted)
            granted = OtherPermission.entries - requests.map { it.first }.toSet()
            queue = requests.map { it.first }
            queueIndex = 0
            askNext()
        },
        onLater = { latestNext() },
    )
}

@Composable
fun OtherPermissionsScreen(
    asking: OtherPermission?,
    granted: Set<OtherPermission>,
    busy: Boolean,
    onBack: () -> Unit,
    onAllow: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    OnboardingScaffold(
        step = 4,
        onBack = onBack,
        modifier = modifier,
        actions = {
            val label = asking?.let { stringResource(R.string.onboarding_perm_asking, stringResource(it.titleRes())) }
            OnboardingActions(label ?: stringResource(R.string.onboarding_perm_allow), onAllow, enabled = !busy, onLater = onLater)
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
                        PermissionCard(kind, asking = kind == asking, done = kind in granted, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(kind: OtherPermission, asking: Boolean, done: Boolean, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val shape = WalkLogTheme.shapes.widget
    val doneLabel = stringResource(R.string.onboarding_perm_done)
    Box(
        modifier = modifier
            .height(OnboardingDimensions.permissionCardHeight)
            .background(colors.surface, shape)
            .border(if (asking) WalkLogTheme.sizes.hairline * 2 else WalkLogTheme.sizes.hairline, if (asking) colors.ink else colors.hairline, shape)
            .semantics(mergeDescendants = true) { if (done) stateDescription = doneLabel },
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
                .padding(start = spacing.s20 - WalkLogTheme.sizes.hairline, bottom = spacing.s32),
        ) {
            Text(stringResource(kind.titleRes()), style = WalkLogTheme.typography.bodyBold, color = colors.ink)
            Spacer(Modifier.height(spacing.s4))
            Text(stringResource(kind.descriptionRes()), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
        }
        if (done) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.s16)
                    .size(WalkLogTheme.sizes.icon)
                    .background(colors.ink, WalkLogTheme.shapes.pill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(WalkLogIcons.Check, contentDescription = null, tint = colors.background, modifier = Modifier.size(OnboardingDimensions.checkIcon))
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
            asking = OtherPermission.CAMERA,
            granted = setOf(OtherPermission.ACTIVITY, OtherPermission.PHOTOS),
            busy = true,
            onBack = {},
            onAllow = {},
            onLater = {},
        )
    }
}
