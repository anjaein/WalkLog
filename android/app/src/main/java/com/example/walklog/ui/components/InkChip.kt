package com.example.walklog.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.ui.theme.RecordingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 먹색 알약 이름표 (프로토타입 .h-chip: 홈 '오늘' · '● 걷는 중', 오늘의 로그 '어제' · '오늘').
 * [dotColor]를 주면 글자 앞에 점을 찍고, [pulse]면 그 점이 천천히 깜빡인다.
 */
@Composable
fun InkChip(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    pulse: Boolean = false,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Row(
        modifier = modifier
            .height(RecordingDimensions.chipHeight)
            .background(colors.ink, WalkLogTheme.shapes.pill)
            .padding(start = if (dotColor != null) spacing.s12 - spacing.s2 else spacing.s12, end = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s6),
    ) {
        if (dotColor != null) {
            val alpha = if (pulse) {
                rememberInfiniteTransition(label = "inkChipDot").animateFloat(
                    initialValue = 1f,
                    targetValue = RecordingDimensions.chipPulseMinAlpha,
                    animationSpec = infiniteRepeatable(
                        tween(RecordingDimensions.chipPulseMillis, easing = WalkLogTheme.motion.easeInOut),
                        RepeatMode.Reverse,
                    ),
                    label = "inkChipDotAlpha",
                )
            } else {
                null
            }
            Box(
                Modifier
                    .graphicsLayer { this.alpha = alpha?.value ?: 1f }
                    .size(RecordingDimensions.chipDot)
                    .background(dotColor, WalkLogTheme.shapes.pill),
            )
        }
        Text(text, style = WalkLogTheme.typography.labelBold, color = colors.background, maxLines = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFF5A36)
@Composable
private fun InkChipPreview() {
    WalkLogTheme {
        Column(Modifier.padding(WalkLogTheme.spacing.s16), verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8)) {
            InkChip("오늘")
            InkChip("걷는 중", dotColor = WalkLogTheme.colors.tomato, pulse = true)
        }
    }
}
