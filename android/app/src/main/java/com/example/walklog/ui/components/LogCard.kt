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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import com.example.walklog.ui.theme.WalkLogTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 남의 로그 카드에 함께 보이는 작성자. */
@Immutable
data class LogCardAuthor(val name: String, val handle: String, val photoUrl: String?)

/**
 * 로그 한 개를 사진 카드로 보여 준다(내 로그 · 보관함 · 남의 프로필 · 탐색 피드).
 * 사진이 없으면 [accent] 판 위에 걸은 길을 크게 그린다. 내 로그는 토마토, 남의 로그는 코발트를 넘긴다.
 * [saved]가 null 이 아니면 오른쪽 위에 보관함 버튼이 생긴다.
 */
@Composable
fun LogCard(
    title: String,
    startedAt: Long,
    minutes: Int,
    coverUrl: String?,
    route: List<GeoPoint>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = WalkLogTheme.colors.myLog,
    isPrivate: Boolean = false,
    author: LogCardAuthor? = null,
    saved: Boolean? = null,
    onToggleSave: () -> Unit = {},
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val hasCover = coverUrl != null
    val contentColor = when {
        hasCover -> colors.onDark
        accent == colors.tomato || accent == colors.lemon || accent == colors.mint -> colors.ink
        else -> colors.onDark
    }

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
            .clip(WalkLogTheme.shapes.widget)
            .background(if (hasCover) colors.hairline else accent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        if (hasCover) {
            WalkLogPhoto(url = coverUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to colors.scrimWeak,
                            SCRIM_MIDDLE to colors.scrimWeak.copy(alpha = colors.scrimWeak.alpha * SCRIM_MIDDLE_FADE),
                            1f to colors.scrimStrong,
                        ),
                    ),
            )
            RouteLine(
                points = route,
                color = colors.onDark,
                strokeWidth = sizes.routeStroke,
                modifier = Modifier
                    .padding(start = spacing.s16, top = spacing.s12)
                    .size(sizes.routeMarkWidth, sizes.routeMarkHeight),
            )
        } else {
            // 사진이 없는 로그는 길 모양을 카드 오른쪽에 크게 그린다
            RouteLine(
                points = route,
                color = contentColor,
                strokeWidth = sizes.routeStrokeBold,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(COVERLESS_ROUTE_WIDTH)
                    .aspectRatio(1f)
                    .padding(spacing.s20),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(spacing.s8),
            horizontalArrangement = Arrangement.spacedBy(spacing.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPrivate) {
                Box(
                    modifier = Modifier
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
                        modifier = Modifier.size(sizes.iconSmall),
                    )
                }
            }
            if (saved != null) {
                SaveButton(saved = saved, onClick = onToggleSave)
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = spacing.s20, end = spacing.s20, bottom = spacing.s16),
            verticalArrangement = Arrangement.spacedBy(spacing.s2),
        ) {
            Text(
                text = title,
                style = WalkLogTheme.typography.title,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s6),
            ) {
                if (author != null) {
                    WalkLogAvatar(photoUrl = author.photoUrl, contentDescription = null, size = sizes.avatarSmall)
                    Text(
                        text = stringResource(R.string.handle_format, author.handle),
                        style = WalkLogTheme.typography.caption,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    MetaDot(contentColor)
                } else {
                    Text(text = walkStamp(startedAt), style = WalkLogTheme.typography.dotStamp, color = contentColor)
                }
                Text(text = walkedText(minutes), style = WalkLogTheme.typography.caption, color = contentColor, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SaveButton(saved: Boolean, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    Box(
        modifier = Modifier
            .size(sizes.iconButton)
            .clip(WalkLogTheme.shapes.pill)
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.saveButton)
                .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.pill)
                .background(colors.surface, WalkLogTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (saved) WalkLogIcons.BookmarkFill else WalkLogIcons.Bookmark,
                contentDescription = stringResource(if (saved) R.string.archive_remove else R.string.archive_add),
                tint = colors.othersLog,
                modifier = Modifier.size(sizes.iconSmall),
            )
        }
    }
}

@Composable
fun MetaDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(WalkLogTheme.sizes.dotSmall)
            .background(color, WalkLogTheme.shapes.pill),
    )
}

/** '26 11 18'처럼 연 · 월 · 일 두 자리씩. 도장 글꼴로 보여 준다. */
fun walkStamp(epochMillis: Long): String =
    SimpleDateFormat("yy MM dd", Locale.ROOT).format(Date(epochMillis))

/** '47분 걸음', '1시간 5분 걸음'. */
@Composable
fun walkedText(minutes: Int): String =
    if (minutes >= MINUTES_PER_HOUR) {
        stringResource(R.string.walked_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    } else {
        stringResource(R.string.walked_minutes, minutes)
    }

// 프로토타입 카드 비율 362 × 180
private const val LOG_CARD_ASPECT = 362f / 180f
private const val SCRIM_MIDDLE = 0.52f
private const val SCRIM_MIDDLE_FADE = 0.66f
private const val COVERLESS_ROUTE_WIDTH = 0.55f
private const val MINUTES_PER_HOUR = 60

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
                startedAt = 1_763_400_000_000,
                minutes = 47,
                coverUrl = null,
                route = PreviewRoute,
                onClick = {},
                isPrivate = true,
            )
            LogCard(
                title = "서순라길 골목",
                startedAt = 1_763_400_000_000,
                minutes = 75,
                coverUrl = null,
                route = PreviewRoute,
                onClick = {},
                accent = WalkLogTheme.colors.othersLog,
                author = LogCardAuthor("망원 고양이", "mangwon_cat", null),
                saved = true,
            )
        }
    }
}
