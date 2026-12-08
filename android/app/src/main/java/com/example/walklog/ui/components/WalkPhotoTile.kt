package com.example.walklog.ui.components

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkRecordDimensions

/**
 * 사진 줄 맨 앞 '추가' 칸 (프로토타입 .rc-add). 로그 남기기 ② 와 기록 중 지도 시트에서 같이 쓴다.
 * [loading] 이면 더하기 대신 도는 표시를 보여 준다.
 */
@Composable
internal fun AddPhotoTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = WalkLogTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val corner = WalkLogTheme.shapes.chip
    Column(
        modifier
            .pressScale(interaction)
            .size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight)
            .clip(corner)
            .background(colors.hairline)
            .drawBehind {
                val width = WalkRecordDimensions.addPhotoBorder.toPx()
                val dash = WalkRecordDimensions.addPhotoDash.toPx()
                val radius = corner.topStart.toPx(size, this) - width / 2
                drawRoundRect(
                    color = colors.inkTertiary,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(WalkRecordDimensions.addPhotoIconSize), color = colors.ink)
        } else {
            Icon(WalkLogIcons.Plus, null, Modifier.size(WalkRecordDimensions.addPhotoIconSize), tint = colors.ink)
        }
        Text(label, style = WalkLogTheme.typography.labelBold, color = colors.ink)
    }
}

/**
 * 사진 줄의 사진 한 칸 (프로토타입 .rc-card). 왼쪽 아래 찍은 시각 꼬리표, 오른쪽 위 빼기 버튼.
 * - [onRemove] 가 없으면 빼기 버튼을 그리지 않는다.
 */
@Composable
internal fun PhotoTile(
    uri: Uri,
    description: String,
    removeLabel: String,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
    time: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val shapes = WalkLogTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(interaction)
            .size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight)
            .clip(shapes.chip)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick) else Modifier),
    ) {
        WalkPhotoThumbnail(uri, description, Modifier.fillMaxSize(), shapes.chip)
        if (selected) Box(Modifier.fillMaxSize().border(WalkRecordDimensions.selectedPhotoBorder, colors.ink, shapes.chip))
        if (time != null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(spacing.s6)
                    .clip(shapes.tag)
                    .background(colors.photoMoreOverlay)
                    .padding(horizontal = WalkRecordDimensions.photoTimePaddingH, vertical = spacing.s2),
            ) {
                Text(time, style = WalkLogTheme.typography.dotTag, color = colors.onDark)
            }
        }
        if (onRemove != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(WalkRecordDimensions.removePhotoTouch)
                    .clickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                // 흰 테는 먹색 동그라미 바깥에 두른다 (box-shadow 0 0 0 1.5px)
                Box(
                    Modifier
                        .size(WalkRecordDimensions.removePhotoCircle + WalkRecordDimensions.removePhotoRing * 2)
                        .border(WalkRecordDimensions.removePhotoRing, colors.surface, shapes.pill)
                        .padding(WalkRecordDimensions.removePhotoRing)
                        .clip(shapes.pill)
                        .background(colors.ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(WalkLogIcons.CloseBold, removeLabel, Modifier.size(WalkRecordDimensions.removePhotoIconSize), tint = colors.surface)
                }
            }
        }
    }
}

@Composable
private fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val motion = WalkLogTheme.motion
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "photoTilePress",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
