package com.example.walklog.feature.discover.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.example.walklog.R
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 로그 안의 작은 코스 지도. 지도 SDK 없이 경로를 지도 바탕색 카드 위에 그린다.
 * 내 로그는 잉크, 남의 로그는 코발트 선이고, 위치가 있는 사진 몇 장을 핀으로 꽂는다.
 */
@Composable
internal fun LogCourseCard(
    course: CourseDrawing,
    routeColor: Color,
    onViewOnMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    val shape = WalkLogTheme.shapes.widget
    val courseLabel = stringResource(R.string.log_detail_course_map)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(COURSE_CARD_ASPECT)
            .clip(shape)
            .background(colors.mapLand)
            .semantics { contentDescription = courseLabel },
    ) {
        // 선 끝 · 핀이 카드 가장자리에 잘리지 않게 안쪽 여백을 두고 그린다
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.s24),
        ) {
            val boxWidth = maxWidth
            val boxHeight = maxHeight
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineWidth = sizes.courseLine.toPx()
                course.segments.filter { it.size > 1 }.forEach { segment ->
                    val path = Path().apply {
                        segment.forEachIndexed { i, p ->
                            val x = p.x * size.width
                            val y = p.y * size.height
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(path, routeColor, style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                val markerRadius = sizes.courseMarker.toPx() / 2f
                val ring = sizes.courseMarkerRing.toPx()
                course.end?.let { end ->
                    drawCircle(routeColor, markerRadius, Offset(end.x * size.width, end.y * size.height))
                }
                course.start?.let { start ->
                    val center = Offset(start.x * size.width, start.y * size.height)
                    drawCircle(colors.surface, markerRadius, center)
                    drawCircle(routeColor, markerRadius - ring / 2f, center, style = Stroke(width = ring))
                }
            }
            course.pins.forEach { pin ->
                CoursePhotoPin(
                    url = pin.url,
                    modifier = Modifier.offset(
                        x = boxWidth * pin.point.x - sizes.coursePin / 2,
                        y = boxHeight * pin.point.y - sizes.coursePin / 2,
                    ),
                    size = sizes.coursePin,
                )
            }
        }
        ViewOnMapChip(
            onClick = onViewOnMap,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun CoursePhotoPin(url: String, size: Dp, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val shape = WalkLogTheme.shapes.pill
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .shadow(WalkLogTheme.elevation.marker, shape)
            .clip(shape)
            .background(colors.hairline)
            .border(WalkLogTheme.sizes.coursePinBorder, colors.surface, shape),
    )
}

/** 칩은 34dp 남짓이라, 카드 가장자리까지의 여백도 누르는 곳에 넣어 48dp 이상으로 만든다. 눌린 표시는 칩 모양에만 그린다. */
@Composable
private fun ViewOnMapChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(spacing.s12),
    ) {
        Row(
            modifier = Modifier
                .clip(WalkLogTheme.shapes.pill)
                .background(colors.surface)
                .indication(interaction, LocalIndication.current)
                .padding(start = spacing.s12, end = spacing.s12 + spacing.s2, top = spacing.s8, bottom = spacing.s8),
            horizontalArrangement = Arrangement.spacedBy(spacing.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(WalkLogIcons.Map, contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.iconTiny))
            Text(text = stringResource(R.string.log_detail_view_on_map), style = WalkLogTheme.typography.labelBold, color = colors.ink)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun LogCourseCardPreview() {
    val course = CourseDrawing(
        segments = listOf(
            listOf(CoursePoint(0f, 0.9f), CoursePoint(0.25f, 0.7f), CoursePoint(0.45f, 0.4f), CoursePoint(0.7f, 0.3f), CoursePoint(1f, 0.05f)),
        ),
    )
    WalkLogTheme {
        LogCourseCard(
            course = course,
            routeColor = WalkLogTheme.colors.ink,
            onViewOnMap = {},
            modifier = Modifier.padding(WalkLogTheme.spacing.gutter),
        )
    }
}
