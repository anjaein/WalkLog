package com.example.walklog.feature.auth.permission

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.walklog.R
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ⑤ 항상 허용. 앱 안 권한 창으로는 '항상 허용'을 줄 수 없어서(11+) 시스템 위치 권한 설정 화면으로 보낸다.
 * 설정에서 돌아오면 결과와 상관없이 onNext(⑥). 배터리 최적화 예외는 묻지 않는다(개발 메모 795:5493).
 * ④에서 정확한 위치까지 받아야 오는 단계라, 여기서는 정확한 위치를 따로 챙기지 않는다.
 */
@Composable
fun AlwaysAllowRoute(permissions: PermissionRepository, onBack: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val latestNext by rememberUpdatedState(onNext)

    // 시스템이 설정 화면을 실제로 띄웠는지는 결과만으로 알 수 없어서, 그사이 앱 화면이 가려졌는지(ON_STOP)로 본다
    var leftApp by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) leftApp = true }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val appSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { latestNext() }
    val openAppSettings = {
        try {
            appSettings.launch(context.appDetailsSettingsIntent())
        } catch (_: ActivityNotFoundException) {
            latestNext()
        }
    }
    val askAlways = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (shouldOpenAppSettings(Build.VERSION.SDK_INT, granted, leftApp)) openAppSettings() else latestNext()
    }

    AlwaysAllowScreen(
        onBack = onBack,
        onOpenSettings = {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || permissions.hasBackgroundLocation()) {
                latestNext()
            } else {
                leftApp = false
                askAlways.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        },
        onLater = { latestNext() },
    )
}

@Composable
fun AlwaysAllowScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScaffold(
        step = 3,
        onBack = onBack,
        modifier = modifier,
        actions = { OnboardingActions(stringResource(R.string.onboarding_perm_open_settings), onOpenSettings, onLater = onLater) },
    ) {
        OnboardingPanel {
            Stamps(ALWAYS_STAMPS, startDelayMs = STAMPS_DELAY_MS)
            SettingExample(Modifier.at(SETTING_X, SETTING_Y).rotate(SETTING_TILT))
        }
        Spacer(Modifier.height(WalkLogTheme.spacing.s32))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_always_eyebrow),
            title = stringResource(R.string.onboarding_perm_always_title),
            body = stringResource(R.string.onboarding_perm_always_body),
        )
    }
}

/** 시스템 위치 권한 설정 화면을 흉내 낸 카드. '항상 허용'이 골라져 있다. */
@Composable
private fun SettingExample(modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Column(
        modifier = modifier
            .width(OnboardingDimensions.settingCardWidth)
            .background(colors.surface, WalkLogTheme.shapes.modal)
            .border(OnboardingDimensions.settingCardStroke, colors.ink, WalkLogTheme.shapes.modal)
            .padding(start = spacing.s16, end = spacing.s16, top = spacing.s12 + spacing.s2, bottom = spacing.s16),
    ) {
        Text(stringResource(R.string.onboarding_perm_setting_title), style = WalkLogTheme.typography.subhead, color = colors.ink)
        Text(stringResource(R.string.app_name), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
        Spacer(Modifier.height(spacing.s12))
        Column(verticalArrangement = Arrangement.spacedBy(spacing.s12)) {
            RadioRow(stringResource(R.string.onboarding_perm_setting_always), selected = true)
            RadioRow(stringResource(R.string.onboarding_perm_setting_while_using), selected = false)
            RadioRow(stringResource(R.string.onboarding_perm_setting_ask), selected = false)
            RadioRow(stringResource(R.string.onboarding_perm_setting_deny), selected = false)
        }
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean) {
    val colors = WalkLogTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8 + WalkLogTheme.spacing.s2)) {
        Box(
            Modifier
                .size(OnboardingDimensions.radio)
                .border(WalkLogTheme.sizes.hairline * 2, if (selected) colors.ink else colors.inkTertiary, WalkLogTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(OnboardingDimensions.radioDot).background(colors.ink, WalkLogTheme.shapes.pill))
        }
        Text(
            text,
            style = if (selected) WalkLogTheme.typography.bodyBold else WalkLogTheme.typography.label,
            color = if (selected) colors.ink else colors.inkTertiary,
        )
    }
}

internal fun Context.appDetailsSettingsIntent(): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

// 피그마 792:5191 판 좌표 (370 × 360)
private val ALWAYS_STAMPS = listOf(
    StampSpec(StampShape.CIRCLE, StampTone.TOMATO, R.string.onboarding_perm_area_mangwon, 11, 18, x = 0f, y = 0f, rotation = 14f),
    StampSpec(StampShape.RECT, StampTone.COBALT, R.string.onboarding_perm_area_yeonnam, 11, 12, x = 276f, y = 10f, rotation = -10f),
    StampSpec(StampShape.RECT, StampTone.INK, R.string.onboarding_perm_area_sangsu, 10, 21, x = -34f, y = 200f, rotation = -16f),
    StampSpec(StampShape.CIRCLE, StampTone.TOMATO, R.string.onboarding_perm_area_seongsan, 11, 2, x = 302f, y = 246f, rotation = 8f),
    StampSpec(StampShape.CIRCLE, StampTone.COBALT, R.string.onboarding_perm_area_hapjeong, 10, 30, x = 74f, y = 292f, rotation = -8f),
    StampSpec(StampShape.RECT, StampTone.INK, R.string.onboarding_perm_area_mangwon, 11, 5, x = 196f, y = 314f, rotation = 12f),
)
private const val SETTING_X = 57f
private const val SETTING_Y = 75f
private const val SETTING_TILT = 3f
private const val STAMPS_DELAY_MS = 100L

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun AlwaysAllowScreenPreview() {
    WalkLogTheme { AlwaysAllowScreen(onBack = {}, onOpenSettings = {}, onLater = {}) }
}
