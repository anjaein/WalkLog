package com.example.walklog.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.ui.theme.NotFoundDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 404. 없는 로그 · 사용자이거나 볼 권한이 없을 때 그 화면 자리에 그린다(프로토타입 js/screens/notfound.js).
 * 먹색 고리 코스의 구간과 점이 제각각 떨어져 화면 밖으로 사라지고, 다 떨어진 뒤 고리를 누르면 다시 그려서 한 번 더 떨어진다.
 */
@Composable
fun NotFoundScreen(onGoHome: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val paneTitle = stringResource(R.string.screen_not_found)

    var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var artCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val elapsed = remember { mutableFloatStateOf(0f) }
    var falls by remember { mutableStateOf(randomFalls()) }
    var piecesVisible by remember { mutableStateOf(!reduceMotion) }
    var done by remember { mutableStateOf(false) }
    var playCount by remember { mutableIntStateOf(0) }
    val appear = remember { Animatable(1f) }
    val easeOut = WalkLogTheme.motion.easeOut

    // 고리 위 끝에서 화면 아래 끝까지 + 여유. 조각이 이보다 내려가면 사라진 것으로 본다
    fun fallLimitPx(): Float {
        val root = rootCoordinates ?: return Float.MAX_VALUE
        val art = artCoordinates ?: return Float.MAX_VALUE
        val artTop = root.localPositionOf(art, Offset.Zero).y
        return root.size.height - artTop + with(density) { NotFoundDimensions.fallMargin.toPx() } * 2
    }

    LaunchedEffect(playCount, reduceMotion) {
        if (playCount > 0) {
            elapsed.floatValue = 0f
            piecesVisible = true
            appear.snapTo(0f)
            launch { appear.animateTo(1f, tween(REPLAY_FADE_MS, easing = easeOut)) }
            delay(REPLAY_DELAY_MS)
        }
        if (reduceMotion) {
            piecesVisible = false
            done = true
            return@LaunchedEffect
        }
        falls = randomFalls()
        elapsed.floatValue = 0f
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            elapsed.floatValue = (now - start) / NANOS_PER_SECOND
            val art = artCoordinates ?: continue
            val scale = art.size.width / NotFoundDimensions.artWidthUnits
            val limit = fallLimitPx()
            val allGone = PIECES.indices.all { i ->
                pieceCenterY(PIECES[i], scale) + fallDistancePx(falls[i], elapsed.floatValue, density.density) > limit
            }
            if (allGone) break
        }
        piecesVisible = false
        done = true
    }

    val screenWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val codeSize = (screenWidth * NotFoundDimensions.codeWidthFraction)
        .coerceIn(NotFoundDimensions.codeMinSize, NotFoundDimensions.codeMaxSize)
    val codeStyle = with(density) {
        NotFoundDimensions.code.copy(fontSize = codeSize.toSp(), lineHeight = codeSize.toSp())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(colors.background)
            .semantics { this.paneTitle = paneTitle }
            .onGloballyPositioned { rootCoordinates = it },
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.gutter),
            contentAlignment = Alignment.Center,
        ) {
            // 조각은 고리 판 밖(화면 아래)까지 떨어져야 해서 판을 자르지 않는 겹친 층에 그린다. 글자보다 먼저 그려야 조각이 글자 뒤로 지나간다
            Canvas(
                modifier = Modifier
                    .padding(bottom = NotFoundDimensions.artBottomGap)
                    .widthIn(max = NotFoundDimensions.artMaxWidth)
                    .fillMaxWidth()
                    .aspectRatio(NotFoundDimensions.artWidthUnits / NotFoundDimensions.artHeightUnits)
                    .graphicsLayer { alpha = appear.value },
            ) {
                if (piecesVisible) drawPieces(falls, elapsed.floatValue, colors.ink, colors.background)
            }
            Box(
                modifier = Modifier
                    .padding(bottom = NotFoundDimensions.artBottomGap)
                    .widthIn(max = NotFoundDimensions.artMaxWidth)
                    .fillMaxWidth()
                    .aspectRatio(NotFoundDimensions.artWidthUnits / NotFoundDimensions.artHeightUnits)
                    .onGloballyPositioned { artCoordinates = it }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.not_found_replay),
                    ) {
                        if (done) {
                            done = false
                            playCount++
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = stringResource(R.string.not_found_code), style = codeStyle, color = colors.ink)
                    Spacer(Modifier.height(NotFoundDimensions.codeSubGap))
                    Text(
                        text = stringResource(R.string.not_found_sub),
                        style = NotFoundDimensions.sub,
                        color = colors.inkSecondary,
                    )
                }
            }
        }
        PillButton(
            text = stringResource(R.string.link_go_home),
            onClick = onGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter)
                .navigationBarsPadding()
                .padding(bottom = NotFoundDimensions.actionsBottom),
        )
    }
}

private enum class PieceKind { SEGMENT, START, MIDDLE, END }

/** 피그마 단위 좌표의 조각 하나. 구간이면 (x1, y1) → (x2, y2), 점이면 (x1, y1)만 쓴다. */
private class Piece(val kind: PieceKind, val x1: Float, val y1: Float, val x2: Float = x1, val y2: Float = y1)

/** 한 번 떨어질 때마다 새로 뽑는 값. 시작 시각(초), 가속(dp/s²), 회전 속도(도/초), 옆으로 밀리는 비율(-1~1). */
private class Fall(val startSec: Float, val gravity: Float, val spinDegPerSec: Float, val drift: Float)

// 피그마 761:4718 '코스'의 꼭짓점. 처음이 출발(채운 점), 마지막이 끝(속 빈 큰 점)
private val COURSE = listOf(
    52.01f to 320.52f, 20.14f to 191.37f, 64.21f to 67.29f, 162.53f to 10f, 268.29f to 33.73f,
    341.85f to 148.65f, 334.73f to 296.46f, 248.64f to 344.25f, 150.32f to 339.51f, 88.96f to 349f,
)

// 구간을 먼저 그리고 점을 그 위에 그린다
private val PIECES: List<Piece> =
    COURSE.zipWithNext { (x1, y1), (x2, y2) -> Piece(PieceKind.SEGMENT, x1, y1, x2, y2) } +
        COURSE.mapIndexed { i, (x, y) ->
            val kind = when (i) {
                0 -> PieceKind.START
                COURSE.lastIndex -> PieceKind.END
                else -> PieceKind.MIDDLE
            }
            Piece(kind, x, y)
        }

// 피그마 움직임 메모: 선 0.35~1.9초, 점 0.5~2.3초에 순서 없이 시작, 직전 0.18초 흔들림,
// 가속 1800~3400 px/s², 선만 −220~+220°/s 회전, 옆으로 ±40px 밀림(0.9초에 걸쳐)
private fun randomFalls(): List<Fall> = PIECES.map { piece ->
    val segment = piece.kind == PieceKind.SEGMENT
    Fall(
        startSec = if (segment) Random.nextFloat(0.35f, 1.9f) else Random.nextFloat(0.5f, 2.3f),
        gravity = Random.nextFloat(1800f, 3400f),
        spinDegPerSec = if (segment) Random.nextFloat(-220f, 220f) else 0f,
        drift = Random.nextFloat(-1f, 1f),
    )
}

private fun Random.nextFloat(from: Float, until: Float) = from + nextFloat() * (until - from)

private fun pieceCenterY(piece: Piece, scale: Float) = (piece.y1 + piece.y2) / 2 * scale

private fun fallDistancePx(fall: Fall, t: Float, density: Float): Float {
    val f = t - fall.startSec
    return if (f <= 0f) 0f else 0.5f * fall.gravity * f * f * density
}

private fun DrawScope.drawPieces(falls: List<Fall>, t: Float, ink: Color, cream: Color) {
    val scale = size.width / NotFoundDimensions.artWidthUnits
    val wobble = NotFoundDimensions.wobble.toPx()
    val drift = NotFoundDimensions.drift.toPx()
    PIECES.forEachIndexed { i, piece ->
        val fall = falls[i]
        val segment = piece.kind == PieceKind.SEGMENT
        var dx = 0f
        var dy = 0f
        var spin = 0f
        val wobbleFrom = fall.startSec - WOBBLE_SEC
        if (t >= fall.startSec) {
            val f = t - fall.startSec
            dy = fallDistancePx(fall, t, density)
            dx = fall.drift * drift * min(1f, f / DRIFT_SEC)
            spin = fall.spinDegPerSec * f
        } else if (t >= wobbleFrom) {
            val k = sin((t - wobbleFrom) * WOBBLE_RATE)
            dx = k * wobble
            if (segment) spin = k * WOBBLE_DEG
        }
        val center = Offset((piece.x1 + piece.x2) / 2 * scale + dx, (piece.y1 + piece.y2) / 2 * scale + dy)
        if (segment) {
            val length = hypot(piece.x2 - piece.x1, piece.y2 - piece.y1) * scale
            val angle = Math.toDegrees(atan2(piece.y2 - piece.y1, piece.x2 - piece.x1).toDouble()).toFloat()
            val thickness = NotFoundDimensions.segmentThickness.toPx()
            rotate(angle + spin, pivot = center) {
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(center.x - length / 2, center.y - thickness / 2),
                    size = Size(length, thickness),
                    cornerRadius = CornerRadius(thickness / 2),
                )
            }
        } else {
            val diameter = when (piece.kind) {
                PieceKind.START -> NotFoundDimensions.dotStart
                PieceKind.END -> NotFoundDimensions.dotEnd
                else -> NotFoundDimensions.dotMiddle
            }.toPx()
            translate(center.x, center.y) {
                if (piece.kind == PieceKind.START) {
                    drawCircle(ink, radius = diameter / 2, center = Offset.Zero)
                } else {
                    val ring = NotFoundDimensions.dotRing.toPx()
                    drawCircle(cream, radius = diameter / 2, center = Offset.Zero)
                    drawCircle(ink, radius = (diameter - ring) / 2, center = Offset.Zero, style = Stroke(ring))
                }
            }
        }
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000f
private const val WOBBLE_SEC = 0.18f
private const val WOBBLE_RATE = 70f
private const val WOBBLE_DEG = 3f
private const val DRIFT_SEC = 0.9f
private const val REPLAY_FADE_MS = 280
private const val REPLAY_DELAY_MS = 500L

@Preview(showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun NotFoundScreenPreview() {
    WalkLogTheme {
        NotFoundScreen(onGoHome = {})
    }
}
