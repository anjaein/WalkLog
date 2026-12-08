package com.example.walklog.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.ShapePoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.cleanRecordedSegments
import com.example.walklog.domain.fitRecordingGlyph
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 직접 기록한 길([fitRecordingGlyph])을 그린다. 조각마다 선을 따로 긋고, 줄여 붙인 조각 사이는 점선으로 잇는다.
 * 시작은 속 빈 원, 끝은 채운 점이고 굵기 비율은 [RouteLine]과 같다. 크기는 modifier로 정한다.
 * - [startFill]: 속 빈 원 안쪽 색. 바탕색을 주면 원 밑으로 지나가는 선이 가려진다.
 * - [placeholder]: 그릴 길이 없으면 흐린 점선 길을 대신 그린다(오늘의 로그에서 기록이 없는 날).
 */
@Composable
fun RecordingGlyphLine(
    route: WalkRoute?,
    color: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    startFill: Color = Color.Transparent,
    placeholder: Boolean = false,
) {
    Box(
        modifier = modifier.drawWithCache {
            val stroke = strokeWidth.toPx()
            val dot = stroke * END_DOT_RATIO
            val inset = dot + stroke * RING_RATIO
            val boxWidth = (size.width - inset * 2).coerceAtLeast(1f)
            val boxHeight = (size.height - inset * 2).coerceAtLeast(1f)
            val place = { p: ShapePoint -> Offset(inset + p.x * boxWidth, inset + p.y * boxHeight) }
            val glyph = route?.let { fitRecordingGlyph(it, boxWidth / boxHeight) }
            val lineStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val ringStyle = Stroke(width = stroke * RING_RATIO)
            // 길이가 거의 0인 대시에 둥근 끝을 주면 선 굵기만 한 점이 된다
            val dottedStyle = Stroke(
                width = stroke,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(DOT_DASH, stroke * DOT_GAP_RATIO)),
            )

            if (glyph == null) {
                val points = EMPTY_PATH.map(place)
                val path = points.toPath()
                return@drawWithCache onDrawBehind {
                    if (!placeholder) return@onDrawBehind
                    val faint = color.copy(alpha = color.alpha * EMPTY_ALPHA)
                    drawPath(path, faint, style = dottedStyle)
                    drawCircle(faint, radius = dot, center = points.first(), style = ringStyle)
                }
            }

            val lines = glyph.lines.map { line -> line.map(place).toPath() }
            val connectors = glyph.gapConnectors.map { (from, to) -> listOf(place(from), place(to)).toPath() }
            val start = place(glyph.start)
            val end = place(glyph.end)
            onDrawBehind {
                connectors.forEach { drawPath(it, color, style = dottedStyle) }
                lines.forEach { drawPath(it, color, style = lineStyle) }
                if (startFill.alpha > 0f) drawCircle(startFill, radius = dot, center = start)
                drawCircle(color, radius = dot, center = start, style = ringStyle)
                drawCircle(color, radius = dot, center = end)
            }
        },
    )
}

private fun List<Offset>.toPath() = Path().apply {
    forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
}

private const val END_DOT_RATIO = 1.6f
private const val RING_RATIO = 0.8f
private const val DOT_DASH = 0.01f
private const val DOT_GAP_RATIO = 2.6f
private const val EMPTY_ALPHA = 0.32f

// 기록이 없을 때 그리는 흐린 길 (프로토타입 rec.js EMPTY_PATH, 상자 안 0~1)
private val EMPTY_PATH = listOf(
    ShapePoint(.06f, .80f), ShapePoint(.22f, .64f), ShapePoint(.34f, .70f), ShapePoint(.48f, .50f),
    ShapePoint(.62f, .56f), ShapePoint(.74f, .36f), ShapePoint(.94f, .22f),
)

@Preview(showBackground = true, backgroundColor = 0xFFFF5A36)
@Composable
private fun RecordingGlyphLinePreview() {
    WalkLogTheme {
        val walk = { startLat: Double, startMillis: Long ->
            List(20) { i -> RoutePoint(GeoPoint(startLat + i * 0.0001, 126.90 + (i % 5) * 0.0001), startMillis + i * 4_000L) }
        }
        RecordingGlyphLine(
            route = cleanRecordedSegments(listOf(walk(37.55, 0L), walk(37.553, 600_000L))),
            color = WalkLogTheme.colors.ink,
            strokeWidth = WalkLogTheme.sizes.courseLine,
            startFill = WalkLogTheme.colors.tomato,
            modifier = Modifier
                .padding(WalkLogTheme.spacing.s16)
                .size(WalkLogTheme.sizes.profileArchWidth, WalkLogTheme.sizes.profileArchHeight),
        )
    }
}
