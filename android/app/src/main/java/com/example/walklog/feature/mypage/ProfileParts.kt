package com.example.walklog.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.WalkLogTheme

/** 프로필 사진을 위가 둥근 아치(문) 모양 흰 틀에 넣는다. 사진이 없으면 사람 아이콘. */
@Composable
internal fun ArchPhoto(
    photoUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    width: Dp = WalkLogTheme.sizes.profileArchWidth,
    height: Dp = WalkLogTheme.sizes.profileArchHeight,
) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    Box(
        modifier = modifier
            .size(width, height)
            .background(colors.surface, shapes.arch)
            .padding(WalkLogTheme.spacing.s4)
            .clip(shapes.archInner),
        contentAlignment = Alignment.Center,
    ) {
        if (photoUrl == null) {
            Box(Modifier.fillMaxSize().background(colors.hairline), contentAlignment = Alignment.Center) {
                Icon(
                    WalkLogIcons.User,
                    contentDescription = contentDescription,
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(WalkLogTheme.sizes.avatar),
                )
            }
        } else {
            WalkLogPhoto(photoUrl, contentDescription, Modifier.fillMaxSize())
        }
    }
}

/** 프로필 머리 판 뒤에 까는 길 모양. 좌표는 판 크기 기준 0..1 이고, 판 밖(음수 · 1 넘음)으로 나가면 잘린다. */
internal enum class PlateRouteShape(val points: List<Pair<Float, Float>>) {
    // 프로필 편집: 프로토타입 남산 코스를 판보다 6% 크게 펼친 모양
    UPHILL(
        listOf(
            0.030f to 0.970f, 0.097f to 0.791f, 0.254f to 0.746f, 0.321f to 0.567f, 0.478f to 0.500f,
            0.522f to 0.343f, 0.657f to 0.276f, 0.724f to 0.142f, 0.903f to 0.052f,
        ),
    ),

    // 남의 프로필: 프로토타입 us-pattern(402 × 488 판)
    STAIRS(
        listOf(
            -0.025f to 0.639f, 0.109f to 0.615f, 0.164f to 0.488f, 0.328f to 0.471f, 0.398f to 0.344f,
            0.587f to 0.328f, 0.652f to 0.213f, 0.821f to 0.189f, 0.886f to 0.094f, 1.045f to 0.066f,
        ),
    ),
}

/**
 * 프로필 머리 판 뒤에 옅게 까는 길 모양 선. 판 크기에 맞춰 늘어난다.
 * [color]에 판 위 글자색(onPlate)을 넘기면 판보다 살짝 진하거나 밝은 줄로 보인다.
 */
@Composable
internal fun PlateRoute(
    shape: PlateRouteShape,
    color: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.drawWithCache {
            val path = Path().apply {
                shape.points.forEachIndexed { i, (x, y) ->
                    if (i == 0) moveTo(size.width * x, size.height * y) else lineTo(size.width * x, size.height * y)
                }
            }
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind { drawPath(path, color.copy(alpha = PLATE_ROUTE_ALPHA), style = stroke) }
        },
    )
}

private const val PLATE_ROUTE_ALPHA = 0.12f
