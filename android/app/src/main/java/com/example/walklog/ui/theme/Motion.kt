package com.example.walklog.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

@Immutable
data class WalkLogMotion(
    val easeOut: Easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f),
    val easeInOut: Easing = CubicBezierEasing(0.77f, 0f, 0.175f, 1f),
    val durationFast: Int = 160,
    val duration: Int = 240,
    val durationSlow: Int = 420,
    // 시트가 dock · peek 으로 붙는 긴 이동. easeOut 이면 처음에 확 튀어 보여서 따로 둔다
    val sheetSettle: Int = 360,
    val sheetSettleEasing: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f),
    // 전체 화면 위에 덮는 판(사진 보기)이 열리고 닫히는 시간
    val overlayEnter: Int = 220,
    val overlayExit: Int = 200,
    // 로그 남기기 ② → ③ 에서 지도 칸이 작은 미리보기로 접히고 다시 펴지는 시간 (.rc-mapwrap transition 520ms)
    val recordMapCollapse: Int = 520,
    // 둘 중 하나를 고르는 칸에서 먹색 판이 옆으로 미끄러지는 시간 (.rc-seg::before transition 280ms)
    val segmentSlide: Int = 280,
    // 사진 보기(스토리)에서 사진 한 장을 보여 주는 시간. 위 막대가 이 시간 동안 차고 다음 사진으로 넘어간다
    val storyPhotoMillis: Int = 5_000,
    // 이만큼 누르고 있으면 넘기기가 아니라 멈춤으로 본다
    val storyHoldMillis: Long = 200L,
    // 누를 때 살짝 줄어드는 비율 (버튼 0.97, 작은 아이콘 버튼 0.94)
    val pressScale: Float = 0.97f,
    val pressScaleSmall: Float = 0.94f,
    val disabledAlpha: Float = 0.35f,
    // 좋아요 · 저장처럼 아이콘만 있는 버튼은 더 또렷하게 줄인다
    val pressScaleIcon: Float = 0.9f,
    val toastVisibleMillis: Long = 2_000L,
    // 따라 걷기 도착: 끝점이 커졌다 돌아오는 시간, 그 뒤 지도로 돌아가기까지
    val arrivePulse: Int = 600,
    val arrivePulsePeak: Int = 240,
    val arriveLeaveMillis: Long = 700L,
    // 따라 걷기 사진 카드를 막 만졌으면 이 시간 동안 다음 사진으로 저절로 넘기지 않는다
    val followSliderHoldMillis: Long = 2_500L,
)

/** 기기 설정의 '애니메이션 삭제(움직임 줄이기)'가 켜져 있으면 true. 미리보기에서도 멈춘 그림을 보여 주려고 true. */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    return remember(context, inspection) {
        inspection || runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}
