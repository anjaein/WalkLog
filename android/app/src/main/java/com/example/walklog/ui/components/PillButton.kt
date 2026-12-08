package com.example.walklog.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.RecordingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

enum class PillSize { LARGE, MEDIUM, SMALL }

// LINE 은 옅은 테두리, OUTLINE 은 먹색 테두리(온보딩 '이메일로 계속하기').
// CREAM · CLEAR_OUTLINE 은 토마토 판 위 버튼이다(오늘의 로그 '등록하기' · '어제 거 등록하기')
enum class PillStyle { INK, TOMATO, COBALT, LINE, OUTLINE, GHOST, MUTED, CREAM, CLEAR_OUTLINE }

/**
 * 알약 모양 버튼. 높이 L 56 · M 48 · S 40.
 * 꽉 채우려면 modifier에 fillMaxWidth()를 준다.
 * 화면마다 안쪽 여백 · 아이콘 크기 · 아이콘과 글자 사이가 다르면 horizontalPadding · iconSize · iconGap 으로 바꾼다.
 * 끝 쪽 여백만 다르면(뒤 화살표가 있는 알약) endPadding 으로 바꾼다.
 * 색이 있는 로고처럼 글자 색으로 칠하면 안 되는 그림은 tintLeadingPainter = false 로 넘긴다.
 * 아이콘 대신 움직이는 표시(깜빡이는 점 등)를 앞에 두려면 leadingContent 로 넘긴다.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: PillSize = PillSize.LARGE,
    style: PillStyle = PillStyle.INK,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    leadingPainter: Painter? = null,
    tintLeadingPainter: Boolean = true,
    horizontalPadding: Dp? = null,
    iconSize: Dp? = null,
    iconGap: Dp? = null,
    endPadding: Dp? = null,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
    val shapes = WalkLogTheme.shapes
    val motion = WalkLogTheme.motion

    val container = when (style) {
        PillStyle.INK -> colors.ink
        PillStyle.TOMATO -> colors.tomato
        PillStyle.COBALT -> colors.cobalt
        PillStyle.LINE, PillStyle.OUTLINE -> colors.surface
        PillStyle.GHOST, PillStyle.CLEAR_OUTLINE -> Color.Transparent
        PillStyle.MUTED -> colors.hairline
        PillStyle.CREAM -> colors.background
    }
    val content = when (style) {
        PillStyle.INK -> colors.background
        PillStyle.TOMATO -> colors.ink
        PillStyle.COBALT -> colors.onDark
        PillStyle.LINE, PillStyle.OUTLINE -> colors.ink
        PillStyle.GHOST -> colors.inkSecondary
        PillStyle.MUTED, PillStyle.CREAM, PillStyle.CLEAR_OUTLINE -> colors.ink
    }
    val height = when (size) {
        PillSize.LARGE -> sizes.pillLarge
        PillSize.MEDIUM -> sizes.pillMedium
        PillSize.SMALL -> sizes.pillSmall
    }
    val padding = horizontalPadding ?: when (size) {
        PillSize.LARGE -> spacing.s24
        PillSize.MEDIUM -> spacing.s20
        PillSize.SMALL -> spacing.s16
    }
    val textStyle = if (size == PillSize.SMALL) WalkLogTheme.typography.buttonSmall else WalkLogTheme.typography.button
    val icon = iconSize ?: if (size == PillSize.SMALL) sizes.iconSmall else sizes.icon

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "pillPressScale",
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else motion.disabledAlpha
            }
            .height(height)
            .clip(shapes.pill)
            .background(container)
            .then(
                when (style) {
                    PillStyle.LINE -> Modifier.border(sizes.hairline, colors.hairline, shapes.pill)
                    PillStyle.OUTLINE -> Modifier.border(sizes.hairline, colors.ink, shapes.pill)
                    PillStyle.CLEAR_OUTLINE -> Modifier.border(RecordingDimensions.clearOutlineBorder, colors.ink, shapes.pill)
                    else -> Modifier
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = padding, end = endPadding ?: padding),
        horizontalArrangement = Arrangement.spacedBy(iconGap ?: spacing.s6, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingContent != null) {
            leadingContent()
        } else if (leadingPainter != null) {
            Icon(
                leadingPainter,
                contentDescription = null,
                tint = if (tintLeadingPainter) content else Color.Unspecified,
                modifier = Modifier.size(icon),
            )
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(icon))
        }
        Text(text = text, style = textStyle, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailingIcon != null) {
            Icon(trailingIcon, contentDescription = null, tint = content, modifier = Modifier.size(icon))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun PillButtonPreview() {
    WalkLogTheme {
        Column(
            modifier = Modifier.padding(WalkLogTheme.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s12),
        ) {
            PillButton("시작하기", onClick = {}, modifier = Modifier.fillMaxWidth())
            PillButton("오늘의 로그", onClick = {}, style = PillStyle.TOMATO, trailingIcon = WalkLogIcons.ChevronRight)
            PillButton("따라 걷기", onClick = {}, size = PillSize.MEDIUM, style = PillStyle.COBALT)
            PillButton("지도에서 보기", onClick = {}, size = PillSize.SMALL, style = PillStyle.LINE)
            PillButton("다음", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}
