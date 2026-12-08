package com.example.walklog.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.domain.GeoPoint
import com.example.walklog.ui.theme.WalkLogColors
import com.example.walklog.ui.theme.WalkLogTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 로그 한 개를 사진 카드로 보여 준다(홈 · 내 로그 · 보관함 · 남의 프로필 · 탐색 · 검색).
 * 사진이 없으면 내 로그는 토마토, 남의 로그는 코발트 판을 깐다. 걸은 길은 어느 쪽이든 왼쪽 위에 작게 그린다.
 * 정보 줄 앞에는 [authorHandle]('@'까지 붙인 아이디)을 두고, 없으면 [stampAt] 날짜 도장을 둔다.
 * [onClick]이 null이면 누름을 받지 않는다. 홈 카드 더미처럼 끌기 · 누르기를 바깥에서 직접 다루는 곳에서 쓴다.
 * [distanceText]는 [formatDistanceKm]으로 만든 값이다. [routeSegments]는 GPS가 끊긴 곳마다 나뉜 구간이고, 끊긴 사이는 비워 둔다.
 */
@Composable
fun LogCard(
    title: String,
    minutes: Int,
    distanceText: String,
    likeCount: Int,
    coverUrl: String?,
    routeSegments: List<List<GeoPoint>>,
    isMine: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    authorHandle: String? = null,
    stampAt: Long? = null,
    isPrivate: Boolean = false,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val shape = WalkLogTheme.shapes.widget
    val hasCover = coverUrl != null
    val contentColor = logCardContentColor(colors, isMine = isMine, hasCover = hasCover)

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "logCardPressScale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(LOG_CARD_ASPECT)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(WalkLogTheme.elevation.float, shape)
            .clip(shape)
            .background(if (hasCover) colors.hairline else logCardPlateColor(colors, isMine))
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        if (hasCover) {
            WalkLogPhoto(url = coverUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            SHADE_START_FRACTION to Color.Transparent,
                            1f to colors.dim,
                        ),
                    ),
            )
        }
        RouteLine(
            segments = routeSegments,
            color = contentColor,
            strokeWidth = sizes.routeStroke,
            modifier = Modifier
                .padding(start = spacing.s16, top = spacing.s12)
                .size(sizes.routeMarkWidth, sizes.routeMarkHeight),
        )

        if (isPrivate) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.s8)
                    .padding(spacing.s6)
                    .size(sizes.badge)
                    .clip(WalkLogTheme.shapes.pill)
                    .background(colors.dim),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    WalkLogIcons.Lock,
                    contentDescription = stringResource(R.string.log_private),
                    tint = colors.onDark,
                    modifier = Modifier.size(sizes.iconTiny),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(spacing.s20),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.s4),
            ) {
                Text(
                    text = title,
                    style = WalkLogTheme.typography.title,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                LogCardMeta(
                    authorHandle = authorHandle,
                    stampAt = stampAt,
                    minutes = minutes,
                    distanceText = distanceText,
                    color = contentColor,
                )
            }
            Spacer(Modifier.width(spacing.s12))
            LogCardLikes(likeCount = likeCount, color = contentColor)
        }
    }
}

/** '@아이디 · 47분 · 2.3km'. 아이디가 없으면 그 자리에 날짜 도장, 둘 다 없으면 시간 · 거리만. */
@Composable
private fun LogCardMeta(
    authorHandle: String?,
    stampAt: Long?,
    minutes: Int,
    distanceText: String,
    color: Color,
) {
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography
    val separator = stringResource(R.string.meta_separator)

    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s6)) {
        if (authorHandle != null) {
            Text(
                text = authorHandle,
                style = typography.dotHandle,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .alignByBaseline()
                    .weight(1f, fill = false),
            )
            Text(separator, style = typography.caption, color = color, modifier = Modifier.alignByBaseline())
        } else if (stampAt != null) {
            Text(
                walkStamp(stampAt),
                style = typography.dotStamp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .alignByBaseline()
                    .weight(1f, fill = false),
            )
            Text(separator, style = typography.caption, color = color, modifier = Modifier.alignByBaseline())
        }
        MetaNumber(minutes.toString(), stringResource(R.string.log_minutes_unit), color, Modifier.alignByBaseline())
        Text(separator, style = typography.caption, color = color, modifier = Modifier.alignByBaseline())
        MetaNumber(distanceText, stringResource(R.string.log_km_unit), color, Modifier.alignByBaseline())
    }
}

@Composable
private fun MetaNumber(number: String, unit: String, color: Color, modifier: Modifier = Modifier) {
    val typography = WalkLogTheme.typography
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s2)) {
        Text(number, style = typography.numberMeta, color = color, maxLines = 1, modifier = Modifier.alignByBaseline())
        Text(unit, style = typography.caption, color = color, maxLines = 1, modifier = Modifier.alignByBaseline())
    }
}

@Composable
private fun LogCardLikes(likeCount: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4),
    ) {
        Icon(
            WalkLogIcons.Heart,
            contentDescription = stringResource(R.string.explore_like_label),
            tint = color,
            modifier = Modifier.size(WalkLogTheme.sizes.cardLikeIcon),
        )
        Text(text = likeCount.toString(), style = WalkLogTheme.typography.numberMeta, color = color, maxLines = 1)
    }
}

/** 사진이 없는 카드의 판 색. */
fun logCardPlateColor(colors: WalkLogColors, isMine: Boolean): Color =
    if (isMine) colors.myLog else colors.othersLog

/** 사진 위는 그늘이 깔려 흰 글자. 판 위는 토마토(내 로그)면 먹색, 코발트(남의 로그)면 흰 글자. */
fun logCardContentColor(colors: WalkLogColors, isMine: Boolean, hasCover: Boolean): Color = when {
    hasCover -> colors.onDark
    isMine -> colors.ink
    else -> colors.onDark
}

/** 빈 아이디는 없는 것으로 보고, 있으면 '@'를 붙인다. */
fun formatHandle(handle: String?): String? = handle?.takeIf { it.isNotBlank() }?.let { "@$it" }

// 기기 언어가 쉼표 소수점을 쓰더라도 카드에는 '2.4'처럼 점으로 보여 준다
fun formatDistanceKm(km: Double): String {
    val safe = if (km.isFinite()) km.coerceAtLeast(0.0) else 0.0
    return String.format(Locale.ROOT, "%.1f", safe)
}

/** '26 11 18'처럼 연 · 월 · 일 두 자리씩. 도장 글꼴로 보여 준다. */
fun walkStamp(epochMillis: Long): String =
    SimpleDateFormat("yy MM dd", Locale.ROOT).format(Date(epochMillis))

// 프로토타입 카드 비율 362 × 180
internal const val LOG_CARD_ASPECT = 362f / 180f

// 사진 아래쪽에서 이 비율부터 어두운 그늘을 깔아 흰 글자를 읽히게 한다 (프로토타입 120px / 180px)
private const val SHADE_START_FRACTION = 0.33f

private val PreviewRoute = listOf(
    GeoPoint(37.5560, 126.9010), GeoPoint(37.5552, 126.9030), GeoPoint(37.5541, 126.9036),
    GeoPoint(37.5530, 126.9061), GeoPoint(37.5522, 126.9080),
)

@Preview(showBackground = true)
@Composable
private fun LogCardPreview() {
    WalkLogTheme {
        Column(
            modifier = Modifier.padding(WalkLogTheme.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s12),
        ) {
            LogCard(
                title = "망원 한강공원 저녁 산책",
                minutes = 47,
                distanceText = "2.3",
                likeCount = 12,
                coverUrl = null,
                routeSegments = listOf(PreviewRoute),
                isMine = true,
                onClick = {},
                stampAt = 1_763_400_000_000,
                isPrivate = true,
            )
            LogCard(
                title = "서순라길 골목",
                minutes = 75,
                distanceText = "4.1",
                likeCount = 7,
                coverUrl = null,
                routeSegments = listOf(PreviewRoute),
                isMine = false,
                onClick = {},
                authorHandle = "@mangwon_cat",
            )
        }
    }
}
