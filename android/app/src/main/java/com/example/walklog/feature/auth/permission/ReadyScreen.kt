package com.example.walklog.feature.auth.permission

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ⑦ 준비 완료. '시작하기'를 누르면 onStart. 뒤로 가기 버튼과 시스템 뒤로 가기는 [onBack](⑥)으로 간다.
 */
@Composable
fun ReadyRoute(onBack: () -> Unit, onStart: () -> Unit) {
    ReadyScreen(onBack = onBack, onStart = onStart)
}

@Composable
fun ReadyScreen(onBack: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    OnboardingScaffold(
        section = OnboardingSection.READY,
        onBack = onBack,
        modifier = modifier,
        actions = { OnboardingActions(stringResource(R.string.link_start), onStart) },
    ) {
        OnboardingPanel {
            Stamps(READY_STAMPS, startDelayMs = STAMPS_DELAY_MS)
            FirstCourseCard(Modifier.at(CARD_X, CARD_Y).rotate(CARD_TILT))
        }
        Spacer(Modifier.height(WalkLogTheme.spacing.s32))
        OnboardingHeadline(
            eyebrow = stringResource(R.string.onboarding_perm_ready_eyebrow),
            title = stringResource(R.string.onboarding_perm_ready_title),
            body = stringResource(R.string.onboarding_perm_ready_body),
        )
    }
}

/** 점선 테두리 빈 카드에 아직 그려지지 않은 첫 코스. */
@Composable
private fun FirstCourseCard(modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val stroke = OnboardingDimensions.settingCardStroke
    val shape = WalkLogTheme.shapes.modal
    Column(
        modifier = modifier
            .size(OnboardingDimensions.firstCourseWidth, OnboardingDimensions.firstCourseHeight)
            .background(colors.surface, shape)
            .drawBehind {
                val width = stroke.toPx()
                drawOutline(
                    outline = shape.createOutline(size, layoutDirection, this),
                    color = colors.inkTertiary,
                    style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH * width, DASH * width))),
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CourseArt()
        Spacer(Modifier.height(WalkLogTheme.spacing.s16))
        Text(stringResource(R.string.onboarding_perm_ready_first_course), style = WalkLogTheme.typography.subhead, color = colors.ink)
        Spacer(Modifier.height(WalkLogTheme.spacing.s4))
        Text(stringResource(R.string.onboarding_perm_ready_first_course_en), style = WalkLogTheme.typography.caption, color = colors.inkTertiary)
    }
}

@Composable
private fun CourseArt() {
    val colors = WalkLogTheme.colors
    Canvas(Modifier.size(OnboardingDimensions.firstCourseArtWidth, OnboardingDimensions.firstCourseArtHeight)) {
        val scale = size.width / ART_WIDTH
        val path = Path().apply {
            moveTo(ART_COURSE[0] * scale, ART_COURSE[1] * scale)
            for (i in 2 until ART_COURSE.size step 2) lineTo(ART_COURSE[i] * scale, ART_COURSE[i + 1] * scale)
        }
        // 점 하나 길이를 거의 0으로 두고 끝을 둥글게 해서 동그란 점선으로 보이게 한다
        val dotted = Stroke(
            width = ART_LINE * scale,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(ART_DOT, ART_GAP * scale)),
        )
        drawPath(path, colors.inkTertiary, style = dotted)
        val start = Offset(ART_COURSE[0] * scale, ART_COURSE[1] * scale)
        drawCircle(colors.surface, ART_START_RADIUS * scale, start)
        drawCircle(colors.tomato, ART_START_RADIUS * scale, start, style = Stroke(ART_START_STROKE * scale))
    }
}

// 피그마 793:5238 판 좌표 (370 × 360)
private val READY_STAMPS = listOf(
    StampSpec(StampShape.RECT, StampTone.COBALT, R.string.onboarding_perm_area_yeonnam, 11, 12, x = 4f, y = 0f, rotation = 12f),
    StampSpec(StampShape.CIRCLE, StampTone.TOMATO, R.string.onboarding_perm_area_mangwon, 11, 18, x = 284f, y = -4f, rotation = -12f),
    StampSpec(StampShape.CIRCLE, StampTone.INK, R.string.onboarding_perm_area_sangsu, 10, 21, x = -18f, y = 254f, rotation = 18f),
    StampSpec(StampShape.RECT, StampTone.TOMATO, R.string.onboarding_perm_area_seongsan, 11, 2, x = 290f, y = 282f, rotation = -9f),
    StampSpec(StampShape.CIRCLE, StampTone.COBALT, R.string.onboarding_perm_area_hapjeong, 10, 30, x = 140f, y = 312f, rotation = 6f),
)
private const val CARD_X = 75f
private const val CARD_Y = 102f
private const val CARD_TILT = 3f
private const val DASH = 3f
private const val STAMPS_DELAY_MS = 300L

// 피그마 793:5270 빈 코스 (120 × 34)
private const val ART_WIDTH = 120f
private val ART_COURSE = floatArrayOf(
    8f, 26f, 16f, 26.2f, 24f, 24f, 32f, 20.4f, 40f, 16.5f, 48f, 14f, 56f, 13.8f,
    64f, 16f, 73f, 19.2f, 82f, 21.2f, 91f, 21f, 100f, 18f, 107f, 12.7f, 114f, 6f,
)
private const val ART_LINE = 3f
private const val ART_DOT = 0.01f
private const val ART_GAP = 8f
private const val ART_START_RADIUS = 4.5f
private const val ART_START_STROKE = 3f

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun ReadyScreenPreview() {
    WalkLogTheme { ReadyScreen(onBack = {}, onStart = {}) }
}
