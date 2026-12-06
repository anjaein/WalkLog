package com.example.walklog.feature.photomap

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import com.example.walklog.R
import com.example.walklog.domain.CourseShape
import com.example.walklog.domain.fitCourseToBox
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkMapDimensions
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun MapDialScreen(
    state: MapUiState,
    courses: List<Pair<MapCourseGroup, MapCourse>>,
    index: Int,
    error: Int?,
    onToggleMap: (Boolean) -> Unit,
    onSelect: (MapCourseGroup, String) -> Unit,
    onRetry: () -> Unit,
    onStartRecord: () -> Unit,
    onFollow: (String) -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val latestCourses by rememberUpdatedState(courses)
    val latestSelect by rememberUpdatedState(onSelect)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dial = remember { CourseDialState(index.coerceAtLeast(0), scope, haptic, density) }
    SideEffect {
        dial.count = courses.size
        dial.onCurrent = { i -> latestCourses.getOrNull(i)?.let { latestSelect(it.first, it.second.log.id) } }
    }
    val courseKeys = courses.map { "${it.first}:${it.second.log.id}" }
    LaunchedEffect(index, courseKeys) {
        if (index >= 0 && index != dial.current && !dial.busy) dial.jump(index)
    }
    val current = courses.getOrNull(dial.current)

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.mapBackground)) {
        // 화면이 낮으면 큰 코스 칸이 최소 높이 아래로 줄지 않고 전체가 세로로 스크롤된다 (프로토타입 .mp-card min-height)
        FlexColumn(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .statusBarsPadding().navigationBarsPadding().padding(bottom = mapNavClearance() + spacing.s24),
            flexMinHeight = WalkMapDimensions.dialCourseMinHeight + spacing.s24,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = WalkMapDimensions.dialHeaderTop),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.screen_map), style = type.display, color = colors.mapInk)
                MapViewToggle(false, onToggleMap)
            }
            Box(
                Modifier.fillMaxWidth().padding(top = spacing.s24).padding(horizontal = spacing.gutter)
                    .pointerInput(dial) {
                        detectDialDrag(dial, { size.width * WalkMapDimensions.dialCourseStepFraction }) { tap ->
                            dial.pick(dial.pos.roundToInt() + if (tap.x < size.width / 2f) -1 else 1)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val shown = courses.getOrNull(dial.shown)
                when {
                    shown != null -> DialCourse(shown.second, dial.drawToken, dial.animateDraw, Modifier.fillMaxSize())
                    state.loading -> CircularProgressIndicator(color = colors.mapInk)
                    error != null -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.s12),
                    ) {
                        Text(stringResource(error), style = type.label, color = colors.mapInkSecondary)
                        if (state.loadFailed) PillButton(stringResource(R.string.walk_retry), onRetry, size = PillSize.SMALL)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = spacing.s24),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                current?.let { (group, course) ->
                    val members = state.groups[group].orEmpty()
                    Text(groupLine(group, (members.indexOf(course) + 1).coerceAtLeast(1), members.size),
                        style = type.caption, color = colors.mapInkSecondary, textAlign = TextAlign.Center)
                    Text(course.log.title, Modifier.padding(top = spacing.s4), style = type.title, color = colors.mapInk,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(metaLine(course, state.handles[course.log.authorId]), Modifier.padding(top = spacing.s4),
                        style = type.caption, color = colors.mapInkSecondary, textAlign = TextAlign.Center)
                }
            }
            CourseDial(dial, courses, Modifier.padding(top = spacing.s16))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spacing.gutter).padding(top = spacing.s16),
                horizontalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                PillButton(
                    stringResource(R.string.walk_map_today_log), onStartRecord, style = PillStyle.TODAY_LOG,
                    trailingIcon = WalkLogIcons.ChevronRight, horizontalPadding = spacing.s20,
                    iconSize = WalkLogTheme.sizes.iconSmall, iconGap = spacing.s4,
                )
                PillButton(
                    stringResource(R.string.walk_map_follow_course), { current?.let { onFollow(it.second.log.id) } },
                    Modifier.weight(1f), style = PillStyle.COBALT, enabled = current != null,
                    leadingIcon = WalkLogIcons.Nav, horizontalPadding = spacing.s20,
                    iconSize = WalkLogTheme.sizes.iconSmall,
                )
            }
        }
    }
}

/** 아이들을 위에서부터 쌓고, [flexIndex] 칸이 남는 높이를 차지하되 [flexMinHeight] 아래로는 줄지 않는다. */
@Composable
private fun FlexColumn(
    modifier: Modifier,
    flexMinHeight: Dp,
    flexIndex: Int = 1,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val fixed = measurables.mapIndexed { i, m ->
            if (i == flexIndex) null else m.measure(Constraints(minWidth = width, maxWidth = width))
        }
        val rest = fixed.sumOf { it?.height ?: 0 }
        val flexHeight = max(flexMinHeight.roundToPx(), constraints.minHeight - rest)
        val flex = measurables[flexIndex].measure(Constraints.fixed(width, flexHeight))
        val placeables = fixed.toMutableList().also { it[flexIndex] = flex }.filterNotNull()
        layout(width, max(constraints.minHeight, rest + flexHeight)) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

@Composable
private fun groupLine(group: MapCourseGroup, nth: Int, count: Int): AnnotatedString {
    val total = stringResource(R.string.walk_map_group_count, nth, count)
    val line = stringResource(R.string.walk_map_group_position, stringResource(group.label), total)
    val start = line.lastIndexOf(total)
    val style = numberStyle().copy(fontWeight = FontWeight.ExtraBold)
    return buildAnnotatedString {
        append(line)
        if (start >= 0) addStyle(style, start, start + total.length)
    }
}

@Composable
private fun metaLine(course: MapCourse, handle: String?): AnnotatedString {
    val summary = stringResource(R.string.walk_map_course_meta, course.course.distanceMeters / 1000, course.log.minutes)
    val line = listOfNotNull(handle?.let { stringResource(R.string.handle_format, it) }, summary).joinToString(" · ")
    val style = numberStyle()
    return buildAnnotatedString {
        append(line)
        NUMBER.findAll(line, line.length - summary.length).forEach { addStyle(style, it.range.first, it.range.last + 1) }
    }
}

@Composable
private fun numberStyle(): SpanStyle =
    WalkLogTheme.typography.numberMeta.toSpanStyle().copy(color = WalkLogTheme.colors.mapInk, fontFeatureSettings = "tnum")

private val NUMBER = Regex("""\d+(?:\.\d+)?""")

private val MapCourseGroup.label: Int
    get() = when (this) {
        MapCourseGroup.PUBLIC -> R.string.walk_map_public
        MapCourseGroup.SAVED -> R.string.walk_map_saved
        MapCourseGroup.MINE -> R.string.walk_map_mine
    }

@Stable
private class CourseDialState(
    initial: Int,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    private val density: Density,
) {
    var count = 0
    var onCurrent: (Int) -> Unit = {}
    var pos by mutableFloatStateOf(initial.toFloat())
        private set
    var current by mutableIntStateOf(initial)
        private set
    var shown by mutableIntStateOf(initial)
        private set
    var drawToken by mutableIntStateOf(0)
        private set
    var animateDraw by mutableStateOf(true)
        private set
    // 끌기 · 쓸기로 넘길 땐 지나가는 칸마다 큰 코스를 바로 바꾸고, 눌러서 고를 땐 고른 코스를 그려 나간다
    var quick = true
    var dragging = false
    private var job: Job? = null
    private var lastTick = 0L

    val busy get() = dragging || job?.isActive == true
    val stepPx get() = with(density) { WalkMapDimensions.dialRadius.toPx() } * sin(STEP).toFloat()

    private fun indexOf(p: Float) = p.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))

    private fun moveTo(p: Float) {
        pos = p
        val i = indexOf(p)
        if (i == current) return
        current = i
        val now = SystemClock.uptimeMillis()
        if (now - lastTick >= TICK_GAP_MS) {
            lastTick = now
            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
        if (quick) show(i, false)
        onCurrent(i)
    }

    private fun show(i: Int, animate: Boolean) {
        if (i == shown) return
        shown = i
        animateDraw = animate
        drawToken++
    }

    fun jump(i: Int) {
        job?.cancel()
        pos = i.toFloat()
        current = i
        show(i, animateDraw && drawToken == 0)
    }

    fun stop() = job?.cancel()

    fun drag(p: Float) {
        val last = (count - 1).coerceAtLeast(0).toFloat()
        moveTo(
            when {
                p < 0f -> p * RUBBER_BAND
                p > last -> last + (p - last) * RUBBER_BAND
                else -> p
            },
        )
    }

    fun pick(i: Int) {
        quick = false
        show(i.coerceIn(0, (count - 1).coerceAtLeast(0)), true)
        animateTo(i)
    }

    fun release(velocityPxPerMs: Float, spacingPx: Float) {
        val last = (count - 1).coerceAtLeast(0)
        val v = -velocityPxPerMs / spacingPx
        val minSpeed = FLING_MIN_SPEED_DP_PER_MS * density.density
        if (pos < 0f || pos > last || abs(v) * spacingPx < minSpeed) animateTo(pos.roundToInt())
        else animateTo((pos + v * DECAY_TAU_MS).roundToInt(), v)
    }

    // velocity(칸/ms)를 주면 놓은 순간 속도를 이어받아 지수 감속으로 멈춘다. 눈금이 점점 느리게 지나간다
    fun animateTo(index: Int, velocity: Float = 0f) {
        val target = index.coerceIn(0, (count - 1).coerceAtLeast(0))
        job?.cancel()
        val from = pos
        val distance = target - from
        var duration = minOf(SETTLE_MAX_MS, SETTLE_BASE_MS + abs(distance) * SETTLE_PER_STEP_MS)
        var easing = Easing { 1f - (1f - it).pow(3) }
        if (velocity != 0f && distance * velocity > 0f) {
            val norm = 1f - exp(-DECAY)
            duration = (distance * DECAY / (norm * velocity)).coerceIn(FLING_MIN_MS, FLING_MAX_MS)
            easing = Easing { (1f - exp(-DECAY * it)) / norm }
        }
        job = scope.launch {
            animate(from, target.toFloat(), animationSpec = tween(duration.roundToInt(), easing = easing)) { value, _ -> moveTo(value) }
            moveTo(target.toFloat())
            show(target, !quick)
        }
    }

    fun slot(i: Int, width: Float): DialSlot = with(density) {
        val radius = WalkMapDimensions.dialRadius.toPx()
        val offset = i - pos
        val distance = abs(offset)
        val angle = offset * STEP
        val diameter = if (distance <= 1f) {
            WalkMapDimensions.dialItemSize.toPx() +
                (WalkMapDimensions.dialNeighborSize.toPx() - WalkMapDimensions.dialItemSize.toPx()) * distance
        } else {
            max(
                WalkMapDimensions.dialOuterSize.toPx(),
                WalkMapDimensions.dialNeighborSize.toPx() -
                    (WalkMapDimensions.dialNeighborSize.toPx() - WalkMapDimensions.dialOuterSize.toPx()) * (distance - 1f),
            )
        }
        val alpha = when {
            distance <= 1f -> 1f
            distance <= 2f -> 1f - .45f * (distance - 1f)
            else -> max(0f, .55f - (distance - 2f) * 1.2f)
        }
        DialSlot(
            x = width / 2 + radius * sin(angle).toFloat(),
            y = WalkMapDimensions.dialCenterTop.toPx() + radius - radius * cos(angle).toFloat(),
            diameter = diameter,
            alpha = alpha,
            on = distance < .5f,
        )
    }

    fun hit(point: Offset, width: Float): Int? = (0 until count)
        .map { it to slot(it, width) }
        .filter { (_, s) -> s.alpha > .01f && hypot(point.x - s.x, point.y - s.y) <= s.diameter / 2 }
        .minByOrNull { (_, s) -> hypot(point.x - s.x, point.y - s.y) }?.first
}

private class DialSlot(val x: Float, val y: Float, val diameter: Float, val alpha: Float, val on: Boolean)

private suspend fun PointerInputScope.detectDialDrag(
    dial: CourseDialState,
    stepPx: () -> Float,
    onTap: (Offset) -> Unit,
) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        dial.stop()
        dial.quick = true
        dial.dragging = true
        val start = down.position
        val from = dial.pos
        val step = stepPx()
        var horizontal = false
        var scrolled = false
        var velocity = 0f
        var originX = start.x
        var lastX = start.x
        var lastTime = down.uptimeMillis
        var upTime = lastTime
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                upTime = change.uptimeMillis
                break
            }
            val dx = change.position.x - start.x
            val dy = change.position.y - start.y
            // 세로로 먼저 움직이면 화면 스크롤에 넘긴다 (프로토타입 touch-action: pan-y)
            if (!horizontal) {
                if (change.isConsumed || (abs(dy) > slop && abs(dy) > abs(dx))) {
                    scrolled = true
                    break
                }
                if (abs(dx) <= slop) continue
                horizontal = true
                // 방향이 정해진 자리부터 재야 첫 프레임에 slop만큼 튀지 않는다
                originX = change.position.x
                lastX = originX
                lastTime = change.uptimeMillis
            }
            dial.drag(from - (change.position.x - originX) / step)
            val dt = max(1L, change.uptimeMillis - lastTime)
            velocity = .8f * ((change.position.x - lastX) / dt) + .2f * velocity
            lastX = change.position.x
            lastTime = change.uptimeMillis
            change.consume()
        }
        dial.dragging = false
        when {
            scrolled -> dial.animateTo(dial.pos.roundToInt())
            // 플링 중인 스크롤을 멈추려고 누른 손가락이나 길게 누른 손가락은 탭이 아니다
            !horizontal && (down.isConsumed || upTime - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis) ->
                dial.animateTo(dial.pos.roundToInt())
            !horizontal -> onTap(start)
            // 손을 멈췄다 떼면 마지막으로 움직일 때의 속도가 남아 있으므로 버린다
            upTime - lastTime > STALE_VELOCITY_MS -> dial.release(0f, step)
            else -> dial.release(velocity, step)
        }
    }
}

@Composable
private fun CourseDial(dial: CourseDialState, courses: List<Pair<MapCourseGroup, MapCourse>>, modifier: Modifier) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    val label = stringResource(R.string.walk_map_course_dial)
    val previousLabel = stringResource(R.string.walk_map_course_previous)
    val nextLabel = stringResource(R.string.walk_map_course_next)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(WalkMapDimensions.dialHeight).clipToBounds()
            .semantics {
                contentDescription = label
                customActions = listOfNotNull(
                    CustomAccessibilityAction(previousLabel) { dial.pick(dial.current - 1); true }
                        .takeIf { dial.current > 0 },
                    CustomAccessibilityAction(nextLabel) { dial.pick(dial.current + 1); true }
                        .takeIf { dial.current < courses.size - 1 },
                )
            }
            .selectableGroup()
            .pointerInput(dial) {
                detectDialDrag(dial, { dial.stepPx }) { start ->
                    val target = dial.hit(start, size.width.toFloat())
                    if (target != null) dial.pick(target) else dial.animateTo(dial.pos.roundToInt())
                }
            },
    ) {
        val width = constraints.maxWidth.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            val radius = WalkMapDimensions.dialRadius.toPx()
            val center = Offset(size.width / 2, WalkMapDimensions.dialCenterTop.toPx() + radius)
            val limit = Math.toRadians(WalkMapDimensions.dialArcLimitDegrees.toDouble())
            val visible = courses.indices.filter { i ->
                val slot = dial.slot(i, size.width)
                slot.alpha > .01f && slot.x in 0f..size.width
            }
            val from = max(-limit, ((visible.firstOrNull() ?: dial.current) - dial.pos) * STEP)
            val to = minOf(limit, ((visible.lastOrNull() ?: dial.current) - dial.pos) * STEP)
            if (to > from) {
                drawArc(
                    colors.mapHairline, (-90 + Math.toDegrees(from)).toFloat(), Math.toDegrees(to - from).toFloat(), false,
                    center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(sizes.hairline.toPx()),
                )
            }
            val tick = spacing.s6.toPx()
            for (i in 1 until courses.size) {
                if (courses[i].first == courses[i - 1].first) continue
                val angle = (i - .5f - dial.pos) * STEP
                if (abs(angle) > limit) continue
                val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                drawLine(colors.mapInkSecondary, center + direction * (radius - tick), center + direction * (radius + tick),
                    WalkMapDimensions.dialTickWidth.toPx(), StrokeCap.Round)
            }
        }
        courses.forEachIndexed { i, (group, course) ->
            key("$group:${course.log.id}") {
                val half = with(LocalDensity.current) { WalkMapDimensions.dialItemSize.toPx() / 2 }
                Box(
                    Modifier.size(WalkMapDimensions.dialItemSize)
                        .graphicsLayer {
                            val slot = dial.slot(i, width)
                            translationX = slot.x - half
                            translationY = slot.y - half
                            scaleX = slot.diameter / (half * 2)
                            scaleY = scaleX
                            alpha = slot.alpha
                        }
                        .drawBehind {
                            val on = dial.slot(i, width).on
                            val ring = (if (on) spacing.s2 else WalkMapDimensions.dialRing).toPx()
                            drawCircle(colors.mapBackground)
                            drawCircle(if (on) colors.mapInk else colors.mapHairline,
                                radius = (size.minDimension - ring) / 2, style = Stroke(ring))
                        }
                        .then(
                            // 투명해져 안 보이는 원은 TalkBack이 건너뛰게 한다
                            if (abs(i - dial.current) <= DIAL_VISIBLE_STEPS) {
                                Modifier.semantics {
                                    role = Role.RadioButton
                                    contentDescription = course.log.title
                                    selected = i == dial.current
                                    onClick { dial.pick(i); true }
                                }
                            } else {
                                Modifier.clearAndSetSemantics {}
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val shape = remember(course.log.id, course.course) {
                        fitCourseToBox(course.course.routeSegments, emptyList(), 1f)
                    }
                    DialThumbnail(shape, Modifier.fillMaxSize(.5f))
                }
            }
        }
    }
}

@Composable
private fun DialCourse(course: MapCourse, token: Int, animate: Boolean, modifier: Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val easing = WalkLogTheme.motion.easeOut
    // 코스가 바뀌는 그 프레임부터 새 진행률로 그려야 한다. LaunchedEffect 에서 되돌리면 첫 프레임에 다 그려진 선이 먼저 보인다
    val clock = remember(token, course.log.id) { Animatable(if (animate) 0f else DRAW_END_MS) }
    LaunchedEffect(clock) {
        if (animate) clock.animateTo(DRAW_END_MS, tween(DRAW_END_MS.roundToInt(), easing = LinearEasing))
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = min(maxWidth, maxHeight * WalkMapDimensions.dialCourseMaxAspect)
        val height = min(maxHeight, maxWidth)
        Spacer(
            Modifier.size(width, height).drawWithCache {
                val padX = size.width * WalkMapDimensions.dialCoursePadding
                val padY = size.height * WalkMapDimensions.dialCoursePadding
                val inner = Size(size.width - padX * 2, size.height - padY * 2)
                val shape = if (inner.minDimension > 0f) {
                    fitCourseToBox(course.course.routeSegments, course.course.pins.map { it.position }, inner.width / inner.height)
                } else null
                fun place(x: Float, y: Float) = Offset(padX + x * inner.width, padY + y * inner.height)
                val paths = shape?.segments.orEmpty().filter { it.size > 1 }.map { line ->
                    Path().apply {
                        line.forEachIndexed { i, p -> place(p.x, p.y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                    }
                }
                val measures = paths.map { PathMeasure().apply { setPath(it, false) } }
                val lengths = measures.map { it.length }
                val total = lengths.sum()
                val part = Path()
                val layer = Paint()
                val start = shape?.segments?.firstOrNull { it.isNotEmpty() }?.first()?.let { place(it.x, it.y) }
                val end = shape?.segments?.lastOrNull { it.isNotEmpty() }?.last()?.let { place(it.x, it.y) }
                val marks = shape?.marks.orEmpty().map { place(it.x, it.y) }
                val markDelays = shape?.markFractions.orEmpty().map(::photoDelay)
                val line = Stroke(WalkMapDimensions.routeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    val elapsed = clock.value
                    var left = total * easing.transform(((elapsed - LINE_DELAY_MS) / LINE_MS).coerceIn(0f, 1f))
                    paths.forEachIndexed { i, path ->
                        if (left <= 0f) return@forEachIndexed
                        if (left >= lengths[i]) {
                            drawPath(path, colors.mapInk, style = line)
                        } else {
                            part.reset()
                            measures[i].getSegment(0f, left, part, true)
                            drawPath(part, colors.mapInk, style = line)
                        }
                        left -= lengths[i]
                    }
                    start?.let {
                        dot(it, pop(elapsed, START_DELAY_MS, easing), WalkMapDimensions.dialCourseStartDot.toPx() / 2,
                            WalkMapDimensions.dialCourseStartRing.toPx(), colors.mapInk, colors.mapBackground, layer)
                    }
                    marks.forEachIndexed { i, at ->
                        dot(at, pop(elapsed, markDelays[i], easing), WalkMapDimensions.dialCoursePhotoDot.toPx() / 2,
                            spacing.s2.toPx(), colors.mapInk, colors.mapBackground, layer)
                    }
                    end?.let { dot(it, pop(elapsed, END_DELAY_MS, easing), WalkMapDimensions.dialCourseEndDot.toPx() / 2, null,
                        colors.mapInk, colors.mapBackground, layer) }
                }
            },
        )
    }
}

// 나타나는 동안 테두리와 속을 한 장으로 묶어 투명도를 한 번만 준다. 따로 주면 속 너머로 선이 비친다
private fun DrawScope.dot(center: Offset, progress: Float, radius: Float, ring: Float?, ink: Color, fill: Color, layer: Paint) {
    if (progress <= 0f) return
    val scale = POP_FROM + (1f - POP_FROM) * progress
    val fading = progress < 1f
    if (fading) drawContext.canvas.saveLayer(Rect(center, radius * scale), layer.apply { alpha = progress })
    drawCircle(ink, radius * scale, center)
    if (ring != null) drawCircle(fill, (radius - ring) * scale, center)
    if (fading) drawContext.canvas.restore()
}

@Composable
private fun DialThumbnail(shape: CourseShape?, modifier: Modifier) {
    val color = WalkLogTheme.colors.mapInk
    Spacer(
        modifier.drawWithCache {
            val stroke = WalkMapDimensions.dialRouteWidth.toPx()
            val inner = Size(size.width - stroke, size.height - stroke)
            val paths = shape?.segments.orEmpty().filter { it.size > 1 }.map { line ->
                Path().apply {
                    line.forEachIndexed { i, p ->
                        val x = stroke / 2 + p.x * inner.width
                        val y = stroke / 2 + p.y * inner.height
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
            }
            val style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind { paths.forEach { drawPath(it, color, style = style) } }
        },
    )
}

private fun pop(elapsed: Float, delay: Float, easing: Easing): Float =
    easing.transform(((elapsed - delay) / POP_MS).coerceIn(0f, 1f))

// 사진 지점은 선이 그 자리를 지나갈 즈음 나타나게 한다
private fun photoDelay(fraction: Float): Float =
    (.12f + 1.1f * (1f - (1f - fraction.coerceIn(0f, 1f)).pow(.45f)) * .9f) * 1000f

private val STEP = Math.toRadians(WalkMapDimensions.dialStepDegrees.toDouble())
private const val RUBBER_BAND = .3f
// 고른 원에서 이 칸 수보다 멀면 투명해져 보이지 않는다
private const val DIAL_VISIBLE_STEPS = 2
private const val TICK_GAP_MS = 25L
private const val STALE_VELOCITY_MS = 90L
private const val FLING_MIN_SPEED_DP_PER_MS = .2f
// 놓은 뒤 속도가 e^(-t/TAU) 로 준다고 보고 멈출 칸을 미리 정한다. UIScrollView 기본값(TAU≈500ms)은 꼬리가 길어 조금 무겁게
private const val DECAY_TAU_MS = 325f
private const val DECAY = 4f
private const val SETTLE_BASE_MS = 260f
private const val SETTLE_PER_STEP_MS = 90f
private const val SETTLE_MAX_MS = 520f
private const val FLING_MIN_MS = 280f
private const val FLING_MAX_MS = 1350f
private const val LINE_DELAY_MS = 120f
private const val LINE_MS = 1100f
private const val POP_MS = 320f
private const val POP_FROM = .3f
private const val START_DELAY_MS = 80f
private const val END_DELAY_MS = 1050f
private val DRAW_END_MS = maxOf(LINE_DELAY_MS + LINE_MS, END_DELAY_MS + POP_MS, photoDelay(1f) + POP_MS)
