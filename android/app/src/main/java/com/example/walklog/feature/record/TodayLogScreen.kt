package com.example.walklog.feature.record

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.data.recording.walkedHoursAndMinutes
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.cleanRecordedSegments
import com.example.walklog.feature.auth.permission.appDetailsSettingsIntent
import com.example.walklog.ui.components.InkChip
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.RecordingGlyphLine
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.rememberLocationPermissionRequest
import com.example.walklog.ui.theme.RecordingDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.rememberReduceMotion
import kotlin.math.hypot

/**
 * 오늘의 로그(토마토). 위에 어제 기록(작게), 아래에 오늘 기록(크게). 시간대는 보여 주지 않고 합친 거리 · 걸은 시간만 쓴다.
 * 짜임 · 크기는 프로토타입 js/screens/today.js · css/screens-map.css .tl- 를 따른다.
 * 앱 안에서 기록을 시작하는 곳은 여기뿐이다. 정확한 위치 권한 → (13부터) 알림 권한을 물은 뒤 기록을 시작하고 [onStarted]로 지도 탭에 넘긴다.
 * 기록 중에는 등록 버튼을 숨기고 아래 버튼이 '기록 멈추기'(확인창)가 된다.
 */
@Composable
internal fun TodayLogScreen(
    viewModel: TodayLogViewModel,
    onClose: () -> Unit,
    onRegister: (yesterday: Boolean) -> Unit,
    onStarted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val record = rememberRecordingStart(
        askedBefore = viewModel::locationAskedBefore,
        onAsked = viewModel::locationAsked,
        onStart = { if (viewModel.startRecording()) onStarted() },
        onDenied = viewModel::locationDenied,
    )
    val confirmStop = rememberStopRecordingConfirm(state.stopOutcome, viewModel::stopRecording)
    val origin = LocalTodayLogRevealOrigin.current
    val revealFrom = remember(origin) { origin.bounds }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) viewModel.locationGranted()
    }
    TodayLogContent(
        state = state,
        onClose = onClose,
        onRegister = onRegister,
        onRecord = record,
        onStop = confirmStop,
        revealFrom = revealFrom,
        onOpenSettings = {
            try {
                context.startActivity(context.appDetailsSettingsIntent())
            } catch (_: ActivityNotFoundException) {
                // 앱 정보 설정 화면이 없는 기기면 안내만 남긴다
            }
        },
    )
}

/**
 * 기록 시작 전 권한 묻기. 정확한 위치를 못 받으면 [onDenied](시스템이 더 묻지 않으면 true)로 끝난다.
 * 받으면 13부터 알림 권한을 한 번 묻고(없을 때만), 허용 여부와 상관없이 [onStart]를 부른다. 백그라운드 위치는 묻지 않는다.
 */
@Composable
private fun rememberRecordingStart(
    askedBefore: () -> Boolean,
    onAsked: () -> Unit,
    onStart: () -> Unit,
    onDenied: (blocked: Boolean) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestStart by rememberUpdatedState(onStart)
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { latestStart() }
    return rememberLocationPermissionRequest(
        precise = true,
        askedBefore = askedBefore,
        onAsked = onAsked,
        onGranted = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !context.hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                latestStart()
            }
        },
        onDenied = onDenied,
    )
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
private fun TodayLogContent(
    state: TodayLogUiState,
    onClose: () -> Unit,
    onRegister: (yesterday: Boolean) -> Unit,
    onRecord: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    revealFrom: Rect? = null,
    animateIn: Boolean = true,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    val reduceMotion = rememberReduceMotion()

    // 누른 토마토 버튼에서 원이 퍼지며 열리고(같은 색이라 이어져 보인다), 다 열리면 어제 → 오늘 길 → 숫자 → 버튼 차례로 올라온다.
    // 화면을 돌려도 다시 하지 않는다
    var shown by rememberSaveable { mutableStateOf(!animateIn || reduceMotion) }
    val enterMillis = RecordingDimensions.enterDelayButtonsMillis + motion.durationSlow
    val reveal = remember { Animatable(if (shown) 1f else 0f) }
    val clock = remember { Animatable(if (shown) enterMillis.toFloat() else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        reveal.animateTo(1f, tween(motion.durationSlow, easing = motion.easeInOut))
        clock.animateTo(enterMillis.toFloat(), tween(enterMillis, easing = LinearEasing))
        shown = true
    }
    val enter: Modifier.(Int) -> Modifier = { delay ->
        graphicsLayer {
            val progress = motion.easeOut.transform(((clock.value - delay) / motion.durationSlow).coerceIn(0f, 1f))
            alpha = progress
            translationY = (1f - progress) * RecordingDimensions.enterOffset.toPx()
        }
    }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val yesterdayTop = minOf(windowHeight * RecordingDimensions.yesterdayTopFraction, RecordingDimensions.yesterdayTopMax)

    var windowOffset by remember { mutableStateOf(Offset.Zero) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { windowOffset = it.positionInWindow() }
            .graphicsLayer {
                clip = reveal.value < 1f
                shape = RevealShape(reveal.value, revealFrom?.translate(-windowOffset))
            }
            .background(colors.tomato)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s24),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.s8),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = spacing.s12)
                    .size(WalkLogTheme.sizes.iconButton)
                    .clip(WalkLogTheme.shapes.pill)
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(WalkLogIcons.Close, stringResource(R.string.action_close), tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.icon))
            }
        }
        // 어제는 기록이 없어도 자리를 지킨다(흐린 점선 길 + 한 줄)
        Column(
            Modifier
                .padding(top = yesterdayTop)
                .enter(RecordingDimensions.enterDelayYesterdayMillis),
        ) {
            YesterdaySection(state.yesterday, canRegister = !state.recording, onRegister = { onRegister(true) })
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(WalkLogTheme.sizes.hairline)
                    .background(colors.ink.copy(alpha = RecordingDimensions.dividerAlpha)),
            )
        }
        TodaySection(
            today = state.today,
            recording = state.recording,
            locationDenial = state.locationDenial,
            onRegister = { onRegister(false) },
            onRecord = onRecord,
            onStop = onStop,
            onOpenSettings = onOpenSettings,
            enter = enter,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun YesterdaySection(day: WalkedDay?, canRegister: Boolean, onRegister: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Column(Modifier.padding(top = spacing.s4, bottom = spacing.s20)) {
        InkChip(stringResource(R.string.today_log_yesterday))
        Row(
            modifier = Modifier.padding(top = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s16),
        ) {
            RecordingGlyphLine(
                route = day?.route,
                color = colors.ink,
                strokeWidth = RecordingDimensions.yesterdayGlyphStroke,
                startFill = colors.tomato,
                placeholder = true,
                modifier = Modifier.size(RecordingDimensions.yesterdayGlyphSize),
            )
            if (day == null) {
                Text(stringResource(R.string.today_log_yesterday_empty), style = WalkLogTheme.typography.bodyBold, color = colors.ink)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(RecordingDimensions.yesterdaySideGap)) {
                    WalkedStat(day, large = false)
                    if (canRegister) {
                        PillButton(
                            text = stringResource(R.string.today_log_register_yesterday),
                            onClick = onRegister,
                            size = PillSize.SMALL,
                            style = PillStyle.CLEAR_OUTLINE,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaySection(
    today: WalkedDay?,
    recording: Boolean,
    locationDenial: LocationDenial?,
    onRegister: () -> Unit,
    onRecord: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    enter: Modifier.(Int) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val type = WalkLogTheme.typography
    Column(modifier.padding(top = spacing.s20, bottom = spacing.s8)) {
        // 길 칸은 남는 높이만큼(150~300) 커지고, 그래도 남는 자리는 버튼 아래로 간다
        RecordingGlyphLine(
            route = today?.route,
            color = colors.ink,
            strokeWidth = WalkLogTheme.sizes.courseLine,
            startFill = colors.tomato,
            placeholder = true,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .weight(1f, fill = false)
                .widthIn(max = RecordingDimensions.todayGlyphMaxWidth)
                .heightIn(min = RecordingDimensions.todayGlyphMinHeight, max = RecordingDimensions.todayGlyphMaxHeight)
                .fillMaxWidth()
                .fillMaxHeight()
                .enter(RecordingDimensions.enterDelayTrackMillis)
                .padding(spacing.s8),
        )
        Text(
            stringResource(R.string.walk_map_today_log),
            style = type.display,
            color = colors.ink,
            modifier = Modifier
                .padding(top = spacing.s20)
                .enter(RecordingDimensions.enterDelayTrackMillis),
        )
        if (today != null) {
            FlowRow(
                modifier = Modifier
                    .padding(top = RecordingDimensions.todayStatTop)
                    .enter(RecordingDimensions.enterDelayStatMillis),
                horizontalArrangement = Arrangement.spacedBy(spacing.s24),
                verticalArrangement = Arrangement.spacedBy(spacing.s8),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                WalkedStat(today, large = true)
                if (!recording) {
                    PillButton(
                        text = stringResource(R.string.today_log_register),
                        onClick = onRegister,
                        size = PillSize.SMALL,
                        style = PillStyle.CREAM,
                    )
                }
            }
        } else {
            Text(
                stringResource(R.string.today_log_empty),
                style = type.subhead,
                color = colors.ink,
                modifier = Modifier
                    .padding(top = spacing.s8)
                    .enter(RecordingDimensions.enterDelayStatMillis),
            )
        }
        Column(
            modifier = Modifier
                .padding(top = spacing.s24)
                .enter(RecordingDimensions.enterDelayButtonsMillis),
            verticalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            if (!recording && locationDenial != null) {
                LocationDeniedNotice(blocked = locationDenial == LocationDenial.BLOCKED, onOpenSettings = onOpenSettings)
            }
            if (recording) {
                PillButton(
                    text = stringResource(R.string.walk_record_stop),
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PillButton(
                    text = stringResource(R.string.today_log_record),
                    onClick = onRecord,
                    iconGap = RecordingDimensions.recordDotGap,
                    leadingContent = { RecordDot() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 정확한 위치 권한을 못 받았을 때 시작 버튼 위 안내. 시스템이 더 묻지 않으면 앱 정보 설정으로 가는 버튼을 붙인다. */
@Composable
private fun LocationDeniedNotice(blocked: Boolean, onOpenSettings: () -> Unit) {
    val colors = WalkLogTheme.colors
    FlowRow(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s12),
        verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.recording_location_denied), style = WalkLogTheme.typography.bodyBold, color = colors.ink)
        if (blocked) {
            PillButton(
                text = stringResource(R.string.recording_open_settings),
                onClick = onOpenSettings,
                size = PillSize.SMALL,
                style = PillStyle.CLEAR_OUTLINE,
            )
        }
    }
}

/** 기록 시작 버튼 앞 토마토 점: 녹화 표시처럼 천천히 깜빡인다 (프로토타입 .tl-rec-dot). */
@Composable
private fun RecordDot() {
    val alpha = rememberInfiniteTransition(label = "recordDot").animateFloat(
        initialValue = 1f,
        targetValue = RecordingDimensions.recordBlinkMinAlpha,
        animationSpec = infiniteRepeatable(tween(RecordingDimensions.recordBlinkMillis, easing = EaseInOut), RepeatMode.Reverse),
        label = "recordDotAlpha",
    )
    Box(
        Modifier
            .graphicsLayer { this.alpha = alpha.value }
            .size(RecordingDimensions.recordDot)
            .background(WalkLogTheme.colors.tomato, WalkLogTheme.shapes.pill),
    )
}

/**
 * '3.1 km  47분' · '1.2 km  1시간 12분'. 숫자만 Bricolage, 숫자와 단위는 바닥선을 맞춘다 (프로토타입 rec.js stat()).
 * [large] 는 오늘(크게), 아니면 어제(작게).
 */
@Composable
private fun WalkedStat(day: WalkedDay, large: Boolean) {
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val numberStyle = if (large) type.numberHero else type.numberMedium
    val unitStyle = if (large) type.unitLarge else type.labelBold
    val unitGap = if (large) spacing.s4 else spacing.s2
    val pairGap = if (large) RecordingDimensions.todayStatGap else spacing.s8
    val (hours, minutes) = walkedHoursAndMinutes(day.walkedMillis)
    val pairs = buildList {
        add(stringResource(R.string.today_log_km_value, day.distanceMeters / METERS_PER_KM) to stringResource(R.string.log_km_unit))
        if (hours > 0) add(hours.toString() to stringResource(R.string.walk_hours_unit))
        add(minutes.toString() to stringResource(R.string.log_minutes_unit))
    }
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        pairs.forEachIndexed { i, (number, unit) ->
            // 거리와 시간 사이는 넓게, 시간 안(시간 · 분) 사이는 6
            if (i > 0) Spacer(Modifier.width(if (i == 1) pairGap else spacing.s6))
            Text(number, Modifier.alignByBaseline(), style = numberStyle, color = WalkLogTheme.colors.ink, maxLines = 1)
            Spacer(Modifier.width(unitGap))
            Text(unit, Modifier.alignByBaseline(), style = unitStyle, color = WalkLogTheme.colors.ink, maxLines = 1)
        }
    }
}

/**
 * [from] 버튼 가운데에서 버튼 높이만 한 원으로 시작해 퍼지는 원(프로토타입 rec.js burst). 1이면 가장 먼 모서리까지 덮는다.
 * 버튼 자리를 모르면 아래 가운데 한 점에서 시작한다.
 */
private class RevealShape(private val fraction: Float, private val from: Rect?) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val center = from?.center ?: Offset(size.width / 2, size.height)
        val startRadius = from?.let { it.height / 2 } ?: 0f
        val endRadius = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
        val radius = startRadius + (endRadius - startRadius) * fraction
        return Outline.Generic(Path().apply { addOval(Rect(center, radius)) })
    }
}

private const val METERS_PER_KM = 1000.0

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun TodayLogPreview() {
    val walk = { startLat: Double, startMillis: Long ->
        List(40) { i -> RoutePoint(GeoPoint(startLat + i * 0.0001, 126.90 + (i % 7) * 0.0001), startMillis + i * 4_000L) }
    }
    WalkLogTheme {
        TodayLogContent(
            TodayLogUiState(
                today = WalkedDay(cleanRecordedSegments(listOf(walk(37.55, 0L), walk(37.556, 900_000L)))),
                yesterday = WalkedDay(cleanRecordedSegments(listOf(walk(37.54, 0L)))),
            ),
            onClose = {}, onRegister = {}, onRecord = {}, onStop = {}, onOpenSettings = {}, animateIn = false,
        )
    }
}

@Preview(showBackground = true, heightDp = 760)
@Composable
private fun TodayLogEmptyPreview() {
    WalkLogTheme {
        TodayLogContent(
            TodayLogUiState(locationDenial = LocationDenial.BLOCKED),
            onClose = {}, onRegister = {}, onRecord = {}, onStop = {}, onOpenSettings = {}, animateIn = false,
        )
    }
}
