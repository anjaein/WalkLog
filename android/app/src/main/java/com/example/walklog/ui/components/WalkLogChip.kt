package com.example.walklog.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 고르는 칩 (탐색 주제, 추천 · 첫 사진 같은 빠른 선택, 기록 태그).
 * 기본 높이 36, large = true면 40 (탐색 필터 줄).
 * multiSelect 면 여러 개를 고르는 칩이라 체크박스로 읽힌다(기록 태그). 아니면 하나만 고르는 라디오 버튼.
 */
@Composable
fun WalkLogChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    enabled: Boolean = true,
    multiSelect: Boolean = false,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val shapes = WalkLogTheme.shapes
    val motion = WalkLogTheme.motion

    val container by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.surface,
        animationSpec = tween(motion.durationFast),
        label = "chipContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.background else colors.ink,
        animationSpec = tween(motion.durationFast),
        label = "chipContent",
    )

    Box(
        modifier = modifier
            .height(if (large) sizes.chipLarge else sizes.chip)
            .clip(shapes.pill)
            .background(container)
            .then(if (selected) Modifier else Modifier.border(sizes.hairline, colors.hairline, shapes.pill))
            .then(
                if (multiSelect) {
                    Modifier.toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
                } else {
                    Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                },
            )
            .padding(horizontal = if (large) WalkLogTheme.spacing.s16 else sizes.chipPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = WalkLogTheme.typography.labelBold, color = content, maxLines = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun WalkLogChipPreview() {
    WalkLogTheme {
        Row(
            modifier = Modifier.padding(WalkLogTheme.spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8),
        ) {
            WalkLogChip("내 주변 2km", selected = true, onClick = {}, large = true)
            WalkLogChip("단풍", selected = false, onClick = {}, large = true)
            WalkLogChip("추천", selected = false, onClick = {})
        }
    }
}
