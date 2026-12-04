package com.example.walklog.feature.auth.permission

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.walklog.R
import com.example.walklog.data.permission.LocationAccess
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ④ 위치 권한. 받으면 '항상 허용'이 아직일 때 onNext(true)로 ⑤를,
 * 아니면 onNext(false)로 ⑥을 연다. 정확한 위치를 받지 못했으면(거절, 대략적인 위치만, 시스템이 막음) 모두 onNext(true)로 ⑤에 넘긴다.
 * 빠진 권한은 ⑤에서 다시 묻는다.
 * 다음 단계로는 '위치 허용하기'를 눌렀을 때만 간다(⑤ · ⑥에서 뒤로 돌아와도 저절로 넘기지 않는다).
 * 뒤로 가기 버튼과 시스템 뒤로 가기는 [onBack](③ 프로필)으로 간다.
 */
@Composable
fun LocationPermissionRoute(
    permissions: PermissionRepository,
    onBack: () -> Unit,
    onNext: (askAlways: Boolean) -> Unit,
) {
    val latestNext by rememberUpdatedState(onNext)
    // 권한 창이 떠 있는 중. 그동안 버튼을 막는다
    var asking by rememberSaveable { mutableStateOf(false) }

    val settle = { action: LocationStepAction ->
        when (action) {
            LocationStepAction.ALWAYS_STEP -> latestNext(true)
            LocationStepAction.OTHER_PERMISSIONS -> latestNext(false)
        }
    }
    val current = {
        locationStepAfterAsk(Build.VERSION.SDK_INT, permissions.locationAccess(), permissions.hasBackgroundLocation())
    }
    // 정확한 위치와 대략적인 위치를 같이 물어야 12부터 시스템 창에서 둘 중 하나를 고를 수 있다(대략적만 받았으면 정확으로 바꾸는 창이 뜬다)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asking = false
        settle(current())
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // 권한 결과는 ON_RESUME 보다 먼저 온다. 결과가 오지 않은 채 돌아왔어도 버튼이 막혀 있지 않게 푼다
            if (event == Lifecycle.Event.ON_RESUME) asking = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LocationPermissionScreen(
        onBack = onBack,
        onAllow = onAllow@{
            if (asking) return@onAllow
            if (permissions.locationAccess() == LocationAccess.PRECISE) {
                settle(current())
                return@onAllow
            }
            asking = true
            request.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        },
    )
}

@Composable
fun LocationPermissionScreen(
    onBack: () -> Unit,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScaffold(
        section = OnboardingSection.LOCATION,
        onBack = onBack,
        modifier = modifier,
        actions = { OnboardingActions(stringResource(R.string.onboarding_perm_location_allow), onAllow) },
    ) {
        OnboardingPanel { RoutePanel() }
        Spacer(Modifier.height(WalkLogTheme.spacing.s32))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_location_eyebrow),
            title = stringResource(R.string.onboarding_perm_location_title),
        )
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
    WalkLogTheme { LocationPermissionScreen(onBack = {}, onAllow = {}) }
}
