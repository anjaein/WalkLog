package com.example.walklog.feature.auth.permission

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.feature.mypage.BackButton
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.delay

/** 온보딩 ③~⑦ 위쪽 단계 막대의 칸. ④ 위치 권한과 ⑤ 항상 허용은 같은 칸이다. 칸 수는 이 목록의 길이다. */
internal enum class OnboardingSection { PROFILE, LOCATION, OTHER_PERMISSIONS, READY }

/** 위쪽 단계 막대. [section] 칸까지 [activeColor], 나머지는 [inactiveColor]. */
@Composable
internal fun OnboardingStepBar(
    section: OnboardingSection,
    modifier: Modifier = Modifier,
    activeColor: Color = WalkLogTheme.colors.ink,
    inactiveColor: Color = WalkLogTheme.colors.hairline,
) {
    val step = section.ordinal + 1
    val count = OnboardingSection.entries.size
    val label = stringResource(R.string.onboarding_perm_steps, step, count)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(step.toFloat(), 0f..count.toFloat())
            },
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4),
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(OnboardingDimensions.stepBarHeight)
                    .background(if (i < step) activeColor else inactiveColor, WalkLogTheme.shapes.print),
            )
        }
    }
}

/**
 * ④~⑦ 화면 뼈대: 단계 막대 · 뒤로, 그림 판, 제목, 아래 버튼.
 * 가운데는 작은 화면에서 넘치면 스크롤되고, 버튼은 늘 아래에 붙어 있다. 시스템 뒤로 가기도 [onBack]으로 간다.
 */
@Composable
internal fun OnboardingScaffold(
    section: OnboardingSection,
    onBack: () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    // 이 단계부터 앱을 열었으면 백스택 아래가 비어 있어서, 시스템 뒤로 가기가 앱을 닫지 않고 이전 단계로 가게 한다
    BackHandler(onBack = onBack)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OnboardingStepBar(section, Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s8))
        Box(
            Modifier
                .padding(start = spacing.s8, top = spacing.s6)
                .height(WalkLogTheme.sizes.iconButton),
        ) {
            BackButton(onBack)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = spacing.s8, bottom = spacing.s24),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = actions,
        )
    }
}

/**
 * 키보드를 쓰는 온보딩 화면(② 이메일 로그인 · 가입 · ③ 프로필) 뼈대.
 * 아래 버튼은 키보드를 따라 오르지 않고 화면 아래에 고정되며, 키보드가 오르면 그 뒤에 가려진다.
 * [content]는 버튼 위와 키보드 위 중 더 높은 곳까지만 차지해서, 입력 중인 칸은 스크롤로 키보드 위에 남는다.
 * 칸 · 버튼이 아닌 빈 곳을 누르면 입력을 끝내 키보드를 닫는다.
 */
@Composable
internal fun FixedActionsLayout(
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var actionsHeight by remember { mutableIntStateOf(0) }
    val contentInsets = WindowInsets.ime.union(WindowInsets.navigationBars.add(WindowInsets(bottom = actionsHeight)))
    val focus = LocalFocusManager.current
    // 부모의 Main 단계는 자식보다 늦게 돈다. 버튼 · 칸 · 눈 아이콘이 누름을, 스크롤이 끌기를 먼저 소비하면
    // detectTapGestures 는 탭으로 치지 않아서, 아무도 안 받은 빈 곳 탭에만 포커스를 푼다.
    Box(modifier.pointerInput(focus) { detectTapGestures(onTap = { focus.clearFocus() }) }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(contentInsets),
            content = content,
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .onSizeChanged { actionsHeight = it.height },
            horizontalAlignment = Alignment.CenterHorizontally,
            content = actions,
        )
    }
}

/** 영문 머리말 · 큰 제목 · 설명. 제목 · 설명의 줄바꿈은 문구(strings.xml)에 넣는다. */
@Composable
internal fun OnboardingHeadline(eyebrow: String, title: String, modifier: Modifier = Modifier, body: String? = null) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(eyebrow.uppercase(), style = WalkLogTheme.typography.eyebrow, color = colors.inkSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(spacing.s12))
        Text(title, style = WalkLogTheme.typography.display, color = colors.ink, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(spacing.s12))
            Text(body, style = WalkLogTheme.typography.body, color = colors.inkTertiary, textAlign = TextAlign.Center)
        }
    }
}

/** 아래 검은 알약 버튼과, 있으면 그 밑의 '나중에 할게요'. */
@Composable
internal fun ColumnScope.OnboardingActions(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    laterEnabled: Boolean = enabled,
    onLater: (() -> Unit)? = null,
) {
    val spacing = WalkLogTheme.spacing
    PillButton(text = text, onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth())
    if (onLater != null) {
        Box(
            modifier = Modifier
                .padding(bottom = spacing.s20)
                .height(WalkLogTheme.sizes.iconButton)
                .clip(WalkLogTheme.shapes.pill)
                .clickable(enabled = laterEnabled, role = Role.Button, onClick = onLater)
                .padding(horizontal = spacing.s16),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.onboarding_perm_later), style = WalkLogTheme.typography.labelBold, color = WalkLogTheme.colors.inkSecondary)
        }
    } else {
        Spacer(Modifier.height(spacing.s24))
    }
}

/** 그림 판 안에서 피그마 좌표(판 370 × 360 기준)로 자리를 잡는다. 판이 좁아지면 자리만 같은 비율로 줄인다. */
internal class PanelScope(private val unit: Dp) {
    fun Modifier.at(x: Float, y: Float): Modifier = offset(unit * x, unit * y)
}

/** 위쪽 흰 그림 판. 장식이라 읽어 주지 않는다. */
@Composable
internal fun OnboardingPanel(modifier: Modifier = Modifier, content: @Composable PanelScope.() -> Unit) {
    BoxWithConstraints(
        modifier = modifier
            .padding(horizontal = WalkLogTheme.spacing.s16)
            .fillMaxWidth()
            .aspectRatio(PANEL_WIDTH / PANEL_HEIGHT)
            .clip(OnboardingDimensions.panelShape)
            .background(WalkLogTheme.colors.surface),
    ) {
        PanelScope(maxWidth / PANEL_WIDTH).content()
    }
}

/** 흰 테두리 안에 사진을 넣은 인화 사진. */
@Composable
internal fun PrintPhoto(@DrawableRes photo: Int, large: Boolean, modifier: Modifier = Modifier) {
    val width = if (large) OnboardingDimensions.printLargeWidth else OnboardingDimensions.printSmallWidth
    val height = if (large) OnboardingDimensions.printLargeHeight else OnboardingDimensions.printSmallHeight
    val photoHeight = if (large) OnboardingDimensions.printLargePhotoHeight else OnboardingDimensions.printSmallPhotoHeight
    val inset = if (large) WalkLogTheme.spacing.s8 else OnboardingDimensions.printSmallPadding
    Box(
        modifier = modifier
            .size(width, height)
            .background(WalkLogTheme.colors.surface, WalkLogTheme.shapes.print)
            .border(WalkLogTheme.sizes.hairline, WalkLogTheme.colors.hairline, WalkLogTheme.shapes.print)
            .padding(start = inset, end = inset, top = inset),
    ) {
        Image(
            painter = painterResource(photo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(photoHeight),
        )
    }
}

enum class StampShape { CIRCLE, RECT }

/** 산책 도장 한 개. [color]는 테마 색(토마토 · 코발트 · 먹색) 중 하나. */
@Composable
internal fun WalkStamp(
    shape: StampShape,
    color: Color,
    area: String,
    date: String,
    rotation: Float,
    appear: Float,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val outer = if (shape == StampShape.CIRCLE) WalkLogTheme.shapes.pill else OnboardingDimensions.stampRectShape
    val inner = if (shape == StampShape.CIRCLE) WalkLogTheme.shapes.pill else OnboardingDimensions.stampRectInnerShape
    val size = if (shape == StampShape.CIRCLE) {
        Modifier.size(OnboardingDimensions.stampCircle)
    } else {
        Modifier.size(OnboardingDimensions.stampRectWidth, OnboardingDimensions.stampRectHeight)
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotation
                alpha = STAMP_ALPHA * appear
                // 찍히듯 살짝 크게 시작해서 제자리로 내려앉는다
                val scale = STAMP_POP_SCALE - (STAMP_POP_SCALE - 1f) * appear
                scaleX = scale
                scaleY = scale
            }
            .then(size)
            .border(OnboardingDimensions.stampBorder, color, outer)
            .padding(spacing.s6)
            .border(WalkLogTheme.sizes.hairline, color, inner),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.onboarding_perm_stamp_walked), style = WalkLogTheme.typography.eyebrow, color = color, maxLines = 1)
            Text(area, style = WalkLogTheme.typography.labelBold, color = color, maxLines = 1)
            Text(date, style = WalkLogTheme.typography.dotStamp, color = color, maxLines = 1)
        }
    }
}

/** 도장 자리 · 모양 · 색. x · y 는 판 좌표, 날짜는 월 · 일. */
internal data class StampSpec(
    val shape: StampShape,
    val tone: StampTone,
    val areaRes: Int,
    val month: Int,
    val day: Int,
    val x: Float,
    val y: Float,
    val rotation: Float,
)

enum class StampTone { TOMATO, COBALT, INK }

@Composable
internal fun StampTone.color(): Color = when (this) {
    StampTone.TOMATO -> WalkLogTheme.colors.tomato
    StampTone.COBALT -> WalkLogTheme.colors.cobalt
    StampTone.INK -> WalkLogTheme.colors.ink
}

/** 판 위에 도장들을 차례로 찍는다. 움직임 줄이기 설정이면 처음부터 찍힌 채로 보인다. */
@Composable
internal fun PanelScope.Stamps(stamps: List<StampSpec>, startDelayMs: Long) {
    val reduceMotion = rememberReduceMotion()
    stamps.forEachIndexed { i, stamp ->
        val appear = rememberAppear(reduceMotion, startDelayMs + i * STAMP_STAGGER_MS)
        WalkStamp(
            shape = stamp.shape,
            color = stamp.tone.color(),
            area = stringResource(stamp.areaRes),
            date = stringResource(R.string.onboarding_perm_stamp_date, stamp.month, stamp.day),
            rotation = stamp.rotation,
            appear = appear.value,
            modifier = Modifier.at(stamp.x, stamp.y),
        )
    }
}

@Composable
private fun rememberAppear(reduceMotion: Boolean, delayMs: Long): State<Float> {
    val motion = WalkLogTheme.motion
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            delay(delayMs)
            progress.animateTo(1f, tween(motion.duration, easing = motion.easeOut))
        }
    }
    return progress.asState()
}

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

internal const val PANEL_WIDTH = 370f
internal const val PANEL_HEIGHT = 360f
private const val STAMP_ALPHA = 0.88f
private const val STAMP_POP_SCALE = 1.3f
private const val STAMP_STAGGER_MS = 120L

@Preview
@Composable
private fun WalkStampPreview() {
    WalkLogTheme {
        Row(
            Modifier
                .background(WalkLogTheme.colors.background)
                .padding(WalkLogTheme.spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s16),
        ) {
            WalkStamp(StampShape.CIRCLE, WalkLogTheme.colors.tomato, "망원동", "11.18", rotation = -12f, appear = 1f)
            WalkStamp(StampShape.RECT, WalkLogTheme.colors.cobalt, "연남동", "11.12", rotation = 8f, appear = 1f)
        }
    }
}
