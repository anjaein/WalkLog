package com.example.walklog.feature.auth.permission

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.walklog.R
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ⑤ 항상 허용. 앱 안 권한 창으로는 '항상 허용'을 줄 수 없어서(11+) 시스템 위치 권한 설정 화면으로 보낸다.
 * 돌아오면 ⑤에 머문다. 정확한 위치와 항상 허용을 다 받았으면 아래 버튼이 '완료'가 되고, 그걸 눌러야 onNext(⑥)로 간다.
 * 하나라도 없으면 '설정 열기'를 다시 누를 수 있다. 정확한 위치가 없으면(위치 권한이 아예 없어도) 그것부터 다시 묻고, 그다음 항상 허용을 묻는다.
 * 시스템이 요청을 막아 아무것도 띄우지 않으면 앱 정보 설정을 연다.
 * ④에서 시스템이 위치 권한 창을 막았으면 위치 권한 없이도 여기로 온다. 그래서 위치 권한이 없어도 ④로 돌려보내지 않는다.
 * 제목 아래 알약 두 개와 버튼은 화면이 다시 보일 때와 권한 결과가 올 때마다 다시 정한다.
 * 배터리 최적화 예외는 묻지 않는다(개발 메모 795:5493).
 * 뒤로 가기 버튼과 시스템 뒤로 가기는 [onBack](④ 위치 권한)으로 간다.
 */
@Composable
fun AlwaysAllowRoute(
    permissions: PermissionRepository,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var visit by rememberSaveable(stateSaver = AlwaysAllowVisitSaver) { mutableStateOf(AlwaysAllowVisit()) }
    val currentButton = { alwaysAllowButton(permissions.locationAccess(), permissions.hasBackgroundLocation()) }
    val currentPills = { alwaysAllowPills(permissions.locationAccess(), permissions.hasBackgroundLocation()) }
    var button by remember { mutableStateOf(currentButton()) }
    var pills by remember { mutableStateOf(currentPills()) }

    // 다시 보이거나 앱 밖에서 돌아온 길은 모두 여기서 지금 권한을 다시 본다
    val refresh = {
        button = currentButton()
        pills = currentPills()
    }

    // ⑥으로 넘어갈 때도 이 화면은 ON_STOP 을 받는다. 그건 앱 밖에 나간 게 아니라서 이 화면 대신 Activity 가 멈췄는지 본다
    val activityLifecycle = (activity as? LifecycleOwner)?.lifecycle
    DisposableEffect(activityLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (activity?.isChangingConfigurations == true) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> visit = visit.appPaused()
                Lifecycle.Event.ON_STOP -> visit = visit.appStopped()
                else -> Unit
            }
        }
        activityLifecycle?.addObserver(observer)
        onDispose { activityLifecycle?.removeObserver(observer) }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val appSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    val settle = { action: AlwaysAllowAction ->
        if (action == AlwaysAllowAction.OPEN_APP_SETTINGS) {
            try {
                appSettings.launch(context.appDetailsSettingsIntent())
            } catch (_: ActivityNotFoundException) {
                // 설정 화면이 없는 기기면 ⑤에 머물고, '설정 열기'를 다시 누르면 처음부터 다시 묻는다
                refresh()
            }
        } else {
            refresh()
        }
    }
    val askAlways = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        settle(alwaysAllowAfterAsk(Build.VERSION.SDK_INT, granted, visit.leftApp, visit.paused))
    }
    // 정확한 위치와 대략적인 위치를 같이 물어야 12부터 대략적 → 정확으로 바꾸는 창이 뜬다
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        settle(alwaysAllowAfterLocationAsk(permissions.locationAccess(), visit.paused))
    }

    AlwaysAllowScreen(
        button = button,
        pills = pills,
        onBack = onBack,
        onButtonClick = {
            when (alwaysAllowAction(permissions.locationAccess(), permissions.hasBackgroundLocation())) {
                AlwaysAllowAction.ASK_LOCATION -> {
                    visit = visit.asking()
                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                AlwaysAllowAction.ASK_ALWAYS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    visit = visit.asking()
                    askAlways.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                AlwaysAllowAction.NEXT -> onNext()
                else -> Unit
            }
        },
    )
}

private val AlwaysAllowVisitSaver = listSaver<AlwaysAllowVisit, Boolean>(
    save = { listOf(it.leftApp, it.paused) },
    restore = { AlwaysAllowVisit(leftApp = it[0], paused = it[1]) },
)

@Composable
fun AlwaysAllowScreen(
    button: AlwaysAllowButton,
    pills: AlwaysAllowPills,
    onBack: () -> Unit,
    onButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScaffold(
        section = OnboardingSection.LOCATION,
        onBack = onBack,
        modifier = modifier,
        actions = {
            val label = when (button) {
                AlwaysAllowButton.OPEN_SETTINGS -> R.string.onboarding_perm_open_settings
                AlwaysAllowButton.DONE -> R.string.onboarding_perm_always_done
            }
            OnboardingActions(stringResource(label), onButtonClick)
        },
    ) {
        OnboardingPanel {
            Stamps(ALWAYS_STAMPS, startDelayMs = STAMPS_DELAY_MS)
            SettingExample(Modifier.at(SETTING_X, SETTING_Y).rotate(SETTING_TILT))
        }
        Spacer(Modifier.height(WalkLogTheme.spacing.s32))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_always_eyebrow),
            title = stringResource(R.string.onboarding_perm_always_title),
        )
        Spacer(Modifier.height(WalkLogTheme.spacing.s20))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WalkLogTheme.spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8, Alignment.CenterHorizontally),
        ) {
            CheckChip(stringResource(R.string.onboarding_perm_always_pill_precise), on = pills.precise)
            CheckChip(stringResource(R.string.onboarding_perm_setting_always), on = pills.always)
        }
    }
}

/** 켜졌는지에 따라 진하거나 흐린 체크 알약. 체크는 늘 보이고 색으로만 구분한다. */
@Composable
private fun CheckChip(text: String, on: Boolean) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val checkTint = if (on) colors.tomato else colors.routeDay
    val textColor = if (on) colors.ink else colors.routeDay
    val state = stringResource(if (on) R.string.onboarding_perm_done else R.string.onboarding_perm_setting_deny)
    Row(
        modifier = Modifier
            .semantics(mergeDescendants = true) { stateDescription = state }
            .background(colors.surface, WalkLogTheme.shapes.pill)
            .border(WalkLogTheme.sizes.hairline, colors.hairline, WalkLogTheme.shapes.pill)
            .padding(start = spacing.s12, end = spacing.s12 + spacing.s2, top = spacing.s8, bottom = spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s6),
    ) {
        Icon(WalkLogIcons.Check, contentDescription = null, tint = checkTint, modifier = Modifier.size(OnboardingDimensions.checkIcon))
        Text(text, style = WalkLogTheme.typography.labelBold, color = textColor)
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
    WalkLogTheme {
        AlwaysAllowScreen(
            button = AlwaysAllowButton.OPEN_SETTINGS,
            pills = AlwaysAllowPills(precise = true, always = false),
            onBack = {},
            onButtonClick = {},
        )
    }
}
