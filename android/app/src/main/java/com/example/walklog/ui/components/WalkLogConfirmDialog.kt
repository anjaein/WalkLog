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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.walklog.ui.theme.WalkLogTheme

enum class ConfirmDialogTone {
    // 되돌릴 수 있는 확인 (검정 버튼)
    INK,

    // 삭제처럼 되돌릴 수 없는 확인 (빨간 아이콘 · 본문 · 버튼)
    DANGER,
}

/**
 * 가운데 확인창. 아이콘 · 제목 · 본문 + [취소][확인] 두 버튼.
 * 바깥을 누르거나 뒤로 가기를 누르면 onDismiss가 불린다.
 */
@Composable
fun WalkLogConfirmDialog(
    title: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    icon: ImageVector? = null,
    tone: ConfirmDialogTone = ConfirmDialogTone.INK,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // 창 뒤 어둡게 하기는 검정만 되므로, 앱의 dim 토큰과 같은 진하기만 맞춘다
        val dimAmount = WalkLogTheme.colors.dim.alpha
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(dimAmount) }

        WalkLogConfirmDialogCard(
            title = title,
            confirmText = confirmText,
            dismissText = dismissText,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            body = body,
            icon = icon,
            tone = tone,
            // 그림자가 창 경계에서 잘리지 않게 여백을 둔다
            modifier = modifier.padding(WalkLogTheme.spacing.s24),
        )
    }
}

/** 확인창 카드 자체. Dialog 창은 미리보기에 그려지지 않아서 미리보기에서는 이것을 바로 쓴다. */
@Composable
internal fun WalkLogConfirmDialogCard(
    title: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    icon: ImageVector? = null,
    tone: ConfirmDialogTone = ConfirmDialogTone.INK,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val shapes = WalkLogTheme.shapes
    val typography = WalkLogTheme.typography

    val accent = if (tone == ConfirmDialogTone.DANGER) colors.danger else colors.ink
    val bodyColor = if (tone == ConfirmDialogTone.DANGER) colors.danger else colors.inkSecondary
    val confirmContent = if (tone == ConfirmDialogTone.DANGER) colors.onDark else colors.background

    Column(
        modifier = modifier
            .widthIn(max = sizes.dialogWidth)
            .fillMaxWidth()
            .shadow(WalkLogTheme.elevation.dialog, shapes.dialog)
            .clip(shapes.dialog)
            .background(colors.surface)
            .padding(spacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.s24),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.s16),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(sizes.dialogIcon))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.s8),
            ) {
                Text(title, style = typography.title, color = colors.ink, textAlign = TextAlign.Center)
                if (body != null) {
                    Text(body, style = typography.body, color = bodyColor, textAlign = TextAlign.Center)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.s12),
        ) {
            DialogButton(
                text = dismissText,
                container = colors.hairline,
                content = colors.ink,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            DialogButton(
                text = confirmText,
                container = accent,
                content = confirmContent,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DialogButton(
    text: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = WalkLogTheme.motion
    val shape = WalkLogTheme.shapes.dialogButton
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "dialogButtonPressScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(WalkLogTheme.sizes.dialogButtonHeight)
            .clip(shape)
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WalkLogTheme.typography.bodyBold, color = content, maxLines = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF8A8580)
@Composable
private fun WalkLogConfirmDialogInkPreview() {
    WalkLogTheme {
        WalkLogConfirmDialogCard(
            title = "나만 보기로 바꿀까요?",
            body = "이 로그를 저장한 사람도\n더 이상 볼 수 없어요.",
            icon = WalkLogIcons.Lock,
            confirmText = "바꾸기",
            dismissText = "취소",
            onConfirm = {},
            onDismiss = {},
            modifier = Modifier.padding(WalkLogTheme.spacing.s24),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF8A8580)
@Composable
private fun WalkLogConfirmDialogDangerPreview() {
    WalkLogTheme {
        WalkLogConfirmDialogCard(
            title = "로그를 삭제할까요?",
            body = "삭제하면 되돌릴 수 없어요",
            icon = WalkLogIcons.Warning,
            tone = ConfirmDialogTone.DANGER,
            confirmText = "삭제",
            dismissText = "취소",
            onConfirm = {},
            onDismiss = {},
            modifier = Modifier.padding(WalkLogTheme.spacing.s24),
        )
    }
}
