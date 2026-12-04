package com.example.walklog.feature.discover.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.example.walklog.R
import com.example.walklog.data.model.Visibility
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.ConfirmDialogTone
import com.example.walklog.ui.components.WalkLogConfirmDialog
import com.example.walklog.ui.components.WalkLogConfirmDialogCard
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.delay

internal enum class LogMenuPage { MAIN, VISIBILITY }

internal enum class LogMenuDialog { NONE, MAKE_PRIVATE, DELETE }

/** 뒤로 가기 · 바깥 누르기가 닫을 맨 위 겹. */
internal enum class LogMenuLayer { NONE, SIDEBAR, VISIBILITY_PAGE, PRIVATE_CONFIRM, DELETE_CONFIRM }

// 삭제 확인창은 사이드바를 닫은 뒤에 뜨므로 open과 상관없이 맨 위다
internal fun logMenuTopLayer(open: Boolean, page: LogMenuPage, dialog: LogMenuDialog): LogMenuLayer = when {
    dialog == LogMenuDialog.DELETE -> LogMenuLayer.DELETE_CONFIRM
    !open -> LogMenuLayer.NONE
    dialog == LogMenuDialog.MAKE_PRIVATE -> LogMenuLayer.PRIVATE_CONFIRM
    page == LogMenuPage.VISIBILITY -> LogMenuLayer.VISIBILITY_PAGE
    else -> LogMenuLayer.SIDEBAR
}

internal enum class VisibilityChoice { IGNORE, APPLY, CONFIRM }

/** 나만 보기로 바꿀 때만 확인을 받는다 (저장한 사람이 더는 못 보게 되므로). */
internal fun visibilityChoice(current: Visibility, chosen: Visibility): VisibilityChoice = when {
    chosen == current -> VisibilityChoice.IGNORE
    chosen == Visibility.PRIVATE -> VisibilityChoice.CONFIRM
    else -> VisibilityChoice.APPLY
}

/** 확인창이 떠 있는 동안은 아직 바꾸지 않았어도 라디오가 나만 보기를 가리킨다. */
internal fun shownVisibility(current: Visibility, dialog: LogMenuDialog): Visibility =
    if (dialog == LogMenuDialog.MAKE_PRIVATE) Visibility.PRIVATE else current

/** 메뉴가 closedAtMillis 에 닫히기 시작했을 때, 그 뒤에 띄울 토스트가 닫힘 애니메이션이 끝나기까지 더 기다릴 시간. */
internal fun toastWaitAfterMenuClose(closedAtMillis: Long, nowMillis: Long, closeMillis: Long): Long =
    (closeMillis - (nowMillis - closedAtMillis)).coerceIn(0L, closeMillis)

/**
 * 내 로그 메뉴: 어두운 막 + 오른쪽 사이드바(수정 · 공개 범위 · 공유 · 삭제)와 확인창.
 *
 * 삭제 확인창은 사이드바가 닫힌 뒤(open = false)에도 떠 있어야 하므로,
 * `if (open)`으로 감싸지 말고 상세 화면 위에 항상 그려 둔다.
 * onEdit · onShare 뒤에 사이드바를 닫을지는 부르는 쪽이 정한다. onVisibilityChange 는 사이드바를 닫아야 한다.
 * visibilityUpdating 동안은 공개 범위 라디오를 끈다(앞선 변경이 끝나기 전에 또 바꾸지 못하게).
 */
@Composable
internal fun LogMenu(
    open: Boolean,
    title: String,
    dateText: String,
    visibility: Visibility,
    visibilityUpdating: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onVisibilityChange: (Visibility) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LogMenuHost(
        open = open,
        title = title,
        dateText = dateText,
        visibility = visibility,
        visibilityUpdating = visibilityUpdating,
        onDismiss = onDismiss,
        onEdit = onEdit,
        onShare = onShare,
        onVisibilityChange = onVisibilityChange,
        onDelete = onDelete,
        modifier = modifier,
    )
}

@Composable
private fun LogMenuHost(
    open: Boolean,
    title: String,
    dateText: String,
    visibility: Visibility,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onVisibilityChange: (Visibility) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    visibilityUpdating: Boolean = false,
    initialPage: LogMenuPage = LogMenuPage.MAIN,
) {
    val colors = WalkLogTheme.colors
    val motion = WalkLogTheme.motion

    var page by rememberSaveable { mutableStateOf(initialPage) }
    var dialog by rememberSaveable { mutableStateOf(LogMenuDialog.NONE) }

    LaunchedEffect(open) {
        if (!open) {
            if (dialog == LogMenuDialog.MAKE_PRIVATE) dialog = LogMenuDialog.NONE
            // 닫히며 밀려 나가는 동안 첫 페이지로 바뀌어 보이지 않게, 다 나간 뒤에 되돌린다
            delay(motion.duration.toLong())
            page = LogMenuPage.MAIN
        }
    }

    val topLayer = logMenuTopLayer(open, page, dialog)
    val closeTop: () -> Unit = {
        when (logMenuTopLayer(open, page, dialog)) {
            LogMenuLayer.DELETE_CONFIRM, LogMenuLayer.PRIVATE_CONFIRM -> dialog = LogMenuDialog.NONE
            LogMenuLayer.VISIBILITY_PAGE -> page = LogMenuPage.MAIN
            LogMenuLayer.SIDEBAR -> onDismiss()
            LogMenuLayer.NONE -> Unit
        }
    }
    BackHandler(enabled = topLayer != LogMenuLayer.NONE, onBack = closeTop)

    // 바꾸면 사이드바가 바로 닫히고, 첫 페이지로는 다 나간 뒤 위 LaunchedEffect 가 되돌린다
    val chooseVisibility: (Visibility) -> Unit = { chosen ->
        when (visibilityChoice(visibility, chosen)) {
            VisibilityChoice.IGNORE -> Unit
            VisibilityChoice.CONFIRM -> dialog = LogMenuDialog.MAKE_PRIVATE
            VisibilityChoice.APPLY -> onVisibilityChange(chosen)
        }
    }

    // 사이드바가 끝(오른쪽)에 붙으므로, 들어오고 나가는 방향도 끝 쪽이다
    val fromEnd = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(motion.duration, easing = motion.easeOut)),
            exit = fadeOut(tween(motion.duration, easing = motion.easeOut)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.dim)
                    .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
            )
        }
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(motion.duration, easing = motion.easeOut)) { it * fromEnd },
            exit = slideOutHorizontally(tween(motion.duration, easing = motion.easeOut)) { it * fromEnd },
        ) {
            LogMenuSheet(
                page = page,
                title = title,
                dateText = dateText,
                visibility = visibility,
                radioVisibility = shownVisibility(visibility, dialog),
                radioEnabled = !visibilityUpdating,
                onDismiss = onDismiss,
                onEdit = onEdit,
                onOpenVisibility = { page = LogMenuPage.VISIBILITY },
                onBackToMain = { page = LogMenuPage.MAIN },
                onChooseVisibility = chooseVisibility,
                onShare = onShare,
                onDeleteClick = {
                    dialog = LogMenuDialog.DELETE
                    onDismiss()
                },
            )
        }
    }

    when (topLayer) {
        LogMenuLayer.PRIVATE_CONFIRM -> WalkLogConfirmDialog(
            title = stringResource(R.string.log_menu_private_title),
            body = stringResource(R.string.log_menu_private_body),
            icon = WalkLogIcons.Lock,
            confirmText = stringResource(R.string.log_menu_private_confirm),
            dismissText = stringResource(R.string.log_menu_cancel),
            onConfirm = {
                dialog = LogMenuDialog.NONE
                onVisibilityChange(Visibility.PRIVATE)
            },
            onDismiss = closeTop,
        )
        LogMenuLayer.DELETE_CONFIRM -> WalkLogConfirmDialog(
            title = stringResource(R.string.log_menu_delete_title),
            body = stringResource(R.string.log_menu_delete_body),
            icon = WalkLogIcons.Warning,
            tone = ConfirmDialogTone.DANGER,
            confirmText = stringResource(R.string.log_menu_delete_confirm),
            dismissText = stringResource(R.string.log_menu_cancel),
            onConfirm = {
                dialog = LogMenuDialog.NONE
                onDelete()
            },
            onDismiss = closeTop,
        )
        else -> Unit
    }
}

@Composable
private fun LogMenuSheet(
    page: LogMenuPage,
    title: String,
    dateText: String,
    visibility: Visibility,
    radioVisibility: Visibility,
    radioEnabled: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onOpenVisibility: () -> Unit,
    onBackToMain: () -> Unit,
    onChooseVisibility: (Visibility) -> Unit,
    onShare: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    val motion = WalkLogTheme.motion
    val menuLabel = stringResource(R.string.log_menu_label)

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(WalkLogTheme.sizes.sideSheetWidth)
            .shadow(WalkLogTheme.elevation.sideSheet, shapes.sideSheet)
            .clip(shapes.sideSheet)
            .background(colors.surface)
            // 사이드바의 빈 곳을 눌러도 뒤의 어두운 막으로 전달되어 닫히지 않게 막는다
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = menuLabel }
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
            .padding(top = WalkLogTheme.spacing.s8),
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val direction = if (targetState == LogMenuPage.VISIBILITY) 1 else -1
                val spec = tween<IntOffset>(motion.duration, easing = motion.easeOut)
                val fade = tween<Float>(motion.duration, easing = motion.easeOut)
                (slideInHorizontally(spec) { it * direction } + fadeIn(fade))
                    .togetherWith(slideOutHorizontally(spec) { -it * direction } + fadeOut(fade))
            },
            label = "logMenuPage",
        ) { shown ->
            when (shown) {
                LogMenuPage.MAIN -> LogMenuMainPage(
                    title = title,
                    dateText = dateText,
                    visibility = visibility,
                    onDismiss = onDismiss,
                    onEdit = onEdit,
                    onOpenVisibility = onOpenVisibility,
                    onShare = onShare,
                    onDeleteClick = onDeleteClick,
                )
                LogMenuPage.VISIBILITY -> LogMenuVisibilityPage(
                    selected = radioVisibility,
                    enabled = radioEnabled,
                    onBack = onBackToMain,
                    onDismiss = onDismiss,
                    onChoose = onChooseVisibility,
                )
            }
        }
    }
}

@Composable
private fun LogMenuMainPage(
    title: String,
    dateText: String,
    visibility: Visibility,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onOpenVisibility: () -> Unit,
    onShare: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography
    val isPrivate = visibility == Visibility.PRIVATE

    // 가로 화면처럼 높이가 모자라면 스크롤하고, 넉넉하면 삭제를 맨 아래에 붙인다
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Row(modifier = Modifier.padding(start = spacing.s24, end = spacing.s12, bottom = spacing.s16)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = spacing.s12),
                    verticalArrangement = Arrangement.spacedBy(spacing.s4),
                ) {
                    Text(
                        title,
                        style = typography.subhead,
                        color = colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(dateText, style = typography.label, color = colors.inkTertiary)
                }
                CircleIconButton(
                    icon = WalkLogIcons.Close,
                    contentDescription = stringResource(R.string.log_menu_close),
                    onClick = onDismiss,
                )
            }
            MenuDivider()
            MenuRow(icon = WalkLogIcons.Edit, label = stringResource(R.string.log_menu_edit), onClick = onEdit)
            MenuRow(
                icon = if (isPrivate) WalkLogIcons.Lock else WalkLogIcons.Globe,
                label = stringResource(R.string.log_menu_visibility),
                onClick = onOpenVisibility,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(
                            if (isPrivate) R.string.log_menu_visibility_private else R.string.log_menu_visibility_public,
                        ),
                        style = typography.label,
                        color = colors.inkTertiary,
                    )
                    Icon(
                        WalkLogIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(WalkLogTheme.sizes.iconXSmall),
                    )
                }
            }
            MenuRow(icon = WalkLogIcons.Share, label = stringResource(R.string.log_menu_share), onClick = onShare)
        }
        Column {
            MenuDivider()
            MenuRow(
                icon = WalkLogIcons.Trash,
                label = stringResource(R.string.log_menu_delete),
                onClick = onDeleteClick,
                tint = colors.danger,
            )
        }
    }
}

@Composable
private fun LogMenuVisibilityPage(
    selected: Visibility,
    enabled: Boolean,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onChoose: (Visibility) -> Unit,
) {
    val spacing = WalkLogTheme.spacing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.s12, end = spacing.s12, bottom = spacing.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                icon = WalkLogIcons.Back,
                contentDescription = stringResource(R.string.log_menu_back),
                onClick = onBack,
            )
            Spacer(Modifier.width(spacing.s4))
            Text(
                stringResource(R.string.log_menu_visibility),
                style = WalkLogTheme.typography.subhead,
                color = WalkLogTheme.colors.ink,
                modifier = Modifier.weight(1f),
            )
            CircleIconButton(
                icon = WalkLogIcons.Close,
                contentDescription = stringResource(R.string.log_menu_close),
                onClick = onDismiss,
            )
        }
        MenuDivider()
        Column(modifier = Modifier.selectableGroup()) {
            VisibilityRadioRow(
                icon = WalkLogIcons.Globe,
                label = stringResource(R.string.log_menu_visibility_public),
                selected = selected == Visibility.PUBLIC,
                enabled = enabled,
                onClick = { onChoose(Visibility.PUBLIC) },
            )
            VisibilityRadioRow(
                icon = WalkLogIcons.Lock,
                label = stringResource(R.string.log_menu_visibility_private),
                selected = selected == Visibility.PRIVATE,
                enabled = enabled,
                onClick = { onChoose(Visibility.PRIVATE) },
            )
        }
    }
}

@Composable
private fun MenuDivider() {
    val spacing = WalkLogTheme.spacing
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = spacing.s24, vertical = spacing.s8),
        thickness = WalkLogTheme.sizes.hairline,
        color = WalkLogTheme.colors.hairline,
    )
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = WalkLogTheme.colors.ink,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    MenuRowLayout(
        icon = icon,
        label = label,
        tint = tint,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        trailing = trailing,
    )
}

@Composable
private fun VisibilityRadioRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val disabledAlpha = WalkLogTheme.motion.disabledAlpha
    MenuRowLayout(
        icon = icon,
        label = label,
        tint = WalkLogTheme.colors.ink,
        modifier = Modifier
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else disabledAlpha },
    ) {
        MenuRadio(selected = selected)
    }
}

@Composable
private fun MenuRowLayout(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier,
    trailing: @Composable RowScope.() -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = WalkLogTheme.sizes.menuRowHeight)
            .padding(start = spacing.s24, end = spacing.s20, top = spacing.s16, bottom = spacing.s16),
        horizontalArrangement = Arrangement.spacedBy(spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(WalkLogTheme.sizes.icon))
        Text(label, style = WalkLogTheme.typography.body, color = tint, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun MenuRadio(selected: Boolean) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val shapes = WalkLogTheme.shapes
    val motion = WalkLogTheme.motion
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "menuRadioDot",
    )

    Box(
        modifier = Modifier
            .size(sizes.radio)
            .border(sizes.radioStroke, if (selected) colors.ink else colors.inkTertiary, shapes.pill),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.radioDot)
                .scale(dotScale)
                .background(colors.ink, shapes.pill),
        )
    }
}

@Composable
private fun LogMenuPreviewFrame(content: @Composable () -> Unit) {
    WalkLogTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WalkLogTheme.colors.background),
        ) {
            content()
        }
    }
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun LogMenuMainPreview() {
    LogMenuPreviewFrame {
        LogMenuHost(
            open = true,
            title = "연남동 골목 한 바퀴",
            dateText = "2026.11.18 · 수",
            visibility = Visibility.PUBLIC,
            onDismiss = {},
            onEdit = {},
            onShare = {},
            onVisibilityChange = {},
            onDelete = {},
        )
    }
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun LogMenuVisibilityPreview() {
    LogMenuPreviewFrame {
        LogMenuHost(
            open = true,
            title = "연남동 골목 한 바퀴",
            dateText = "2026.11.18 · 수",
            visibility = Visibility.PUBLIC,
            onDismiss = {},
            onEdit = {},
            onShare = {},
            onVisibilityChange = {},
            onDelete = {},
            initialPage = LogMenuPage.VISIBILITY,
        )
    }
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun LogMenuPrivateConfirmPreview() {
    LogMenuPreviewFrame {
        LogMenuHost(
            open = true,
            title = "연남동 골목 한 바퀴",
            dateText = "2026.11.18 · 수",
            visibility = Visibility.PUBLIC,
            onDismiss = {},
            onEdit = {},
            onShare = {},
            onVisibilityChange = {},
            onDelete = {},
            initialPage = LogMenuPage.VISIBILITY,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WalkLogTheme.colors.dim),
            contentAlignment = Alignment.Center,
        ) {
            WalkLogConfirmDialogCard(
                title = stringResource(R.string.log_menu_private_title),
                body = stringResource(R.string.log_menu_private_body),
                icon = WalkLogIcons.Lock,
                confirmText = stringResource(R.string.log_menu_private_confirm),
                dismissText = stringResource(R.string.log_menu_cancel),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(widthDp = 402, heightDp = 874)
@Composable
private fun LogMenuDeleteConfirmPreview() {
    LogMenuPreviewFrame {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WalkLogTheme.colors.dim),
            contentAlignment = Alignment.Center,
        ) {
            WalkLogConfirmDialogCard(
                title = stringResource(R.string.log_menu_delete_title),
                body = stringResource(R.string.log_menu_delete_body),
                icon = WalkLogIcons.Warning,
                tone = ConfirmDialogTone.DANGER,
                confirmText = stringResource(R.string.log_menu_delete_confirm),
                dismissText = stringResource(R.string.log_menu_cancel),
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
