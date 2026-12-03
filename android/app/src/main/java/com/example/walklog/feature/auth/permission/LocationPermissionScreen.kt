package com.example.walklog.feature.auth.permission

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.walklog.R
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ④ 위치 권한. '앱 사용 중 위치'와 '정확한 위치'를 둘 다 받아야 다음으로 간다. 받으면 '항상 허용'이 아직일 때 onNext(true)로 ⑤를,
 * 아니면 onNext(false)로 ⑥을 연다. 거부했거나 대략적인 위치만 줬으면 ④에 머물며 이유를 보여 주고 다시 묻는다.
 * 권한 창이 더 뜨지 않으면 앱 설정을 열고, 돌아왔을 때 정확한 위치가 있으면 바로 다음으로 간다.
 */
@Composable
fun LocationPermissionRoute(permissions: PermissionRepository, onNext: (askAlways: Boolean) -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latestNext by rememberUpdatedState(onNext)
    var ask by rememberSaveable { mutableStateOf(LocationAsk.FIRST) }
    // 권한 창이나 앱 설정에 다녀오는 중. 그동안 버튼을 막고, 돌아온 ON_RESUME 에서 한 번만 확인한다
    var away by rememberSaveable { mutableStateOf(false) }
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    var dialogShown by rememberSaveable { mutableStateOf(false) }

    // 정확한 위치 없이 빠져나갈 길을 막는다. 뒤로 가기는 홈 버튼처럼 앱만 뒤로 보내고, 다시 열면 ④ 그대로다
    BackHandler { activity?.moveTaskToBack(true) }

    // ⑤ · ⑥에서 뒤로 돌아오면 처음 상태로 보여 준다
    val finish = {
        ask = LocationAsk.FIRST
        away = false
        latestNext(
            needsAlwaysStep(
                sdkInt = Build.VERSION.SDK_INT,
                foregroundGranted = true,
                backgroundGranted = permissions.hasBackgroundLocation(),
            ),
        )
    }
    val canAskAgain = {
        activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
    }
    // 정확한 위치와 대략적인 위치를 같이 물어야 12부터 시스템 창에서 둘 중 하나를 고를 수 있다(대략적만 받았으면 정확으로 바꾸는 창이 뜬다)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // 창이 안 뜨면 ON_RESUME 없이 결과만 오므로 여기서도 끈다
        away = false
        if (permissions.locationAccess() == LocationAccess.PRECISE) {
            finish()
        } else {
            ask = locationAskAfterDenied(ask, dialogShown, rationaleBefore, canAskAgain())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // 권한 창이 실제로 뜨면 이 화면이 일시정지된다. 창이 더 뜨지 않는 상태면 일시정지 없이 바로 결과가 온다
                Lifecycle.Event.ON_PAUSE -> dialogShown = true
                Lifecycle.Event.ON_RESUME -> {
                    val leave = shouldLeaveLocationStepOnResume(away, permissions.locationAccess())
                    away = false
                    if (leave) finish()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LocationPermissionScreen(
        ask = ask,
        hasAccuracyChoice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        onAllow = onAllow@{
            if (away) return@onAllow
            when {
                permissions.locationAccess() == LocationAccess.PRECISE -> finish()
                ask == LocationAsk.SETTINGS -> try {
                    away = true
                    context.startActivity(context.appDetailsSettingsIntent())
                } catch (_: ActivityNotFoundException) {
                    away = false
                    // 설정 화면이 없는 기기면 권한 창이라도 다시 띄워 본다
                    ask = LocationAsk.RETRY
                }
                else -> {
                    away = true
                    rationaleBefore = canAskAgain()
                    dialogShown = false
                    request.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            }
        },
    )
}

@Composable
fun LocationPermissionScreen(
    ask: LocationAsk,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
    hasAccuracyChoice: Boolean = true,
) {
    val action = when (ask) {
        LocationAsk.FIRST -> R.string.onboarding_perm_location_allow
        LocationAsk.RETRY -> R.string.onboarding_perm_location_retry
        LocationAsk.SETTINGS -> R.string.onboarding_perm_open_settings
    }
    OnboardingScaffold(
        step = 2,
        onBack = null,
        modifier = modifier,
        actions = { OnboardingActions(stringResource(action), onAllow) },
    ) {
        OnboardingPanel { RoutePanel() }
        Spacer(Modifier.height(WalkLogTheme.spacing.s32))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_location_eyebrow),
            title = stringResource(R.string.onboarding_perm_location_title),
        )
        Spacer(Modifier.height(WalkLogTheme.spacing.s20))
        Row(horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8)) {
            CheckChip(stringResource(R.string.onboarding_perm_location_check_start))
            CheckChip(stringResource(R.string.onboarding_perm_location_check_walking))
        }
        if (ask != LocationAsk.FIRST) {
            Spacer(Modifier.height(WalkLogTheme.spacing.s20))
            PreciseNeeded(howTo = stringResource(locationHowToRes(ask, hasAccuracyChoice)))
        }
    }
}

// 11 이하는 권한 창 · 설정에 정확/대략적 선택이 없어서 위치 허용만 안내한다
private fun locationHowToRes(ask: LocationAsk, hasAccuracyChoice: Boolean): Int = when {
    ask == LocationAsk.SETTINGS && hasAccuracyChoice -> R.string.onboarding_perm_location_how_settings
    ask == LocationAsk.SETTINGS -> R.string.onboarding_perm_location_how_settings_legacy
    hasAccuracyChoice -> R.string.onboarding_perm_location_how_retry
    else -> R.string.onboarding_perm_location_how_retry_legacy
}

/** 정확한 위치가 왜 필요한지와 켜는 방법. 버튼이 바뀐 까닭을 바로 위에서 알려 준다. */
@Composable
private fun PreciseNeeded(howTo: String) {
    val colors = WalkLogTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WalkLogTheme.spacing.gutter)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4),
    ) {
        Text(
            stringResource(R.string.onboarding_perm_location_precise_needed),
            style = WalkLogTheme.typography.labelBold,
            color = colors.danger,
            textAlign = TextAlign.Center,
        )
        Text(howTo, style = WalkLogTheme.typography.label, color = colors.inkTertiary, textAlign = TextAlign.Center)
    }
}

/** 출발에서 도착까지 이어진 코스 위에 인화 사진 두 장. */
@Composable
private fun PanelScope.RoutePanel() {
    val colors = WalkLogTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        val scale = size.width / PANEL_WIDTH
        val route = Path().apply {
            moveTo(ROUTE[0] * scale, ROUTE[1] * scale)
            for (i in 2 until ROUTE.size step 6) {
                cubicTo(
                    ROUTE[i] * scale, ROUTE[i + 1] * scale,
                    ROUTE[i + 2] * scale, ROUTE[i + 3] * scale,
                    ROUTE[i + 4] * scale, ROUTE[i + 5] * scale,
                )
            }
        }
        drawPath(route, colors.tomato, style = Stroke(ROUTE_WIDTH * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val start = Offset(ROUTE[0] * scale, ROUTE[1] * scale)
        drawCircle(colors.surface, START_RADIUS * scale, start)
        drawCircle(colors.tomato, START_RADIUS * scale, start, style = Stroke(START_STROKE * scale))
        val end = Offset(ROUTE[ROUTE.size - 2] * scale, ROUTE[ROUTE.size - 1] * scale)
        drawCircle(colors.surface, (END_RADIUS + END_STROKE / 2) * scale, end)
        drawCircle(colors.tomato, (END_RADIUS - END_STROKE / 2) * scale, end)
    }
    PrintPhoto(R.drawable.onboarding_print_river, large = true, modifier = Modifier.at(PRINT_LEFT_X, PRINT_LEFT_Y).rotate(PRINT_LEFT_TILT))
    PrintPhoto(R.drawable.onboarding_print_ginkgo, large = true, modifier = Modifier.at(PRINT_RIGHT_X, PRINT_RIGHT_Y).rotate(PRINT_RIGHT_TILT))
    Text(
        stringResource(R.string.onboarding_perm_time, START_HOUR, START_MINUTE),
        style = WalkLogTheme.typography.dotStamp,
        color = colors.inkTertiary,
        modifier = Modifier.at(START_TIME_X, START_TIME_Y),
    )
    Text(
        stringResource(R.string.onboarding_perm_time, END_HOUR, END_MINUTE),
        style = WalkLogTheme.typography.dotStamp,
        color = colors.inkTertiary,
        modifier = Modifier.at(END_TIME_X, END_TIME_Y),
    )
}

@Composable
private fun CheckChip(text: String) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Row(
        modifier = Modifier
            .background(colors.surface, WalkLogTheme.shapes.pill)
            .border(WalkLogTheme.sizes.hairline, colors.hairline, WalkLogTheme.shapes.pill)
            .padding(start = spacing.s12, end = spacing.s12 + spacing.s2, top = spacing.s8, bottom = spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s6),
    ) {
        Icon(WalkLogIcons.Check, contentDescription = null, tint = colors.ink, modifier = Modifier.size(OnboardingDimensions.checkIcon))
        Text(text, style = WalkLogTheme.typography.labelBold, color = colors.ink)
    }
}

// 피그마 792:5137 판 좌표 (370 × 360)
private val ROUTE = floatArrayOf(
    36f, 318f,
    60f, 296f, 96f, 300f, 120f, 276f,
    144f, 252f, 170f, 250f, 196f, 264f,
    222f, 278f, 240f, 296f, 266f, 276f,
    292f, 256f, 322f, 150f, 342f, 84f,
)
private const val ROUTE_WIDTH = 6f
private const val START_RADIUS = 6f
private const val START_STROKE = 4f
private const val END_RADIUS = 7.5f
private const val END_STROKE = 3f
private const val PRINT_LEFT_X = 52f
private const val PRINT_LEFT_Y = 86f
private const val PRINT_LEFT_TILT = 8f
private const val PRINT_RIGHT_X = 196f
private const val PRINT_RIGHT_Y = 114f
private const val PRINT_RIGHT_TILT = -7f
private const val START_TIME_X = 50f
private const val START_TIME_Y = 320f
private const val END_TIME_X = 296f
private const val END_TIME_Y = 62f
private const val START_HOUR = 17
private const val START_MINUTE = 25
private const val END_HOUR = 18
private const val END_MINUTE = 12

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun LocationPermissionScreenPreview() {
    WalkLogTheme { LocationPermissionScreen(ask = LocationAsk.FIRST, onAllow = {}) }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun LocationPermissionSettingsPreview() {
    WalkLogTheme { LocationPermissionScreen(ask = LocationAsk.SETTINGS, onAllow = {}) }
}
