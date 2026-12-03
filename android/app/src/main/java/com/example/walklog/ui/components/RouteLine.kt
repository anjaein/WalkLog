package com.example.walklog.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.fitRouteToBox
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 걸은 길을 선 하나로 그린다. 시작은 속 빈 점, 끝은 채운 점(프로토타입 코스 선과 같다).
 * 크기는 modifier로 정하고, 길 모양은 찌그러지지 않게 가운데에 맞춘다.
 */
@Composable
fun RouteLine(
    points: List<GeoPoint>,
    color: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    showEnds: Boolean = true,
) {
    Box(
        modifier = modifier.drawWithCache {
            val stroke = strokeWidth.toPx()
            // 끝 점이 잘리지 않게 선 굵기만큼 안쪽에 그린다
            val inset = stroke * END_DOT_RATIO
            val boxWidth = (size.width - inset * 2).coerceAtLeast(1f)
            val boxHeight = (size.height - inset * 2).coerceAtLeast(1f)
            val shape = fitRouteToBox(points, boxWidth / boxHeight)
                .map { Offset(inset + it.x * boxWidth, inset + it.y * boxHeight) }
            val path = Path().apply {
                shape.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
            val lineStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val ringStyle = Stroke(width = stroke * RING_RATIO)
            onDrawBehind {
                if (shape.isEmpty()) return@onDrawBehind
                drawPath(path, color, style = lineStyle)
                if (showEnds) {
                    drawCircle(color, radius = stroke * END_DOT_RATIO, center = shape.first(), style = ringStyle)
                    drawCircle(color, radius = stroke * END_DOT_RATIO, center = shape.last())
                }
            }
        },
    )
}

private const val END_DOT_RATIO = 1.6f
private const val RING_RATIO = 0.8f

@Preview(showBackground = true)
@Composable
private fun RouteLinePreview() {
    WalkLogTheme {
        RouteLine(
            points = listOf(
                GeoPoint(37.5560, 126.9010), GeoPoint(37.5552, 126.9030), GeoPoint(37.5541, 126.9036),
                GeoPoint(37.5530, 126.9061), GeoPoint(37.5522, 126.9080),
            ),
            color = WalkLogTheme.colors.ink,
            strokeWidth = WalkLogTheme.sizes.routeStrokeBold,
            modifier = Modifier
                .padding(WalkLogTheme.spacing.s16)
                .width(WalkLogTheme.sizes.profileArchWidth)
                .aspectRatio(2f),
        )
    }
}
