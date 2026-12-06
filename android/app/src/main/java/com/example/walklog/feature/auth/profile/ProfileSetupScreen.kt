package com.example.walklog.feature.auth.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.feature.auth.permission.FixedActionsLayout
import com.example.walklog.feature.auth.permission.OnboardingSection
import com.example.walklog.feature.auth.permission.OnboardingStepBar
import com.example.walklog.feature.mypage.FieldLabel
import com.example.walklog.feature.mypage.HeaderColorPicker
import com.example.walklog.feature.mypage.MyPageSnackbarHost
import com.example.walklog.feature.mypage.ProfileTextField
import com.example.walklog.feature.mypage.onPlate
import com.example.walklog.feature.mypage.plate
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.OnboardingDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * ③ 처음 프로필 만들기. 프로필을 만들면 onDone. ④에서 뒤로 돌아왔으면 입력은 잠긴 채 '다음'이 onDone 만 한다.
 * 뒤로 버튼은 없고, 시스템 뒤로 가기는 로그아웃한 뒤 onExit(시작 화면으로). 프로필을 만든 뒤에는 뒤로 가기를 먹기만 한다.
 */
@Composable
fun ProfileSetupRoute(
    onDone: () -> Unit,
    onExit: () -> Unit,
    viewModel: ProfileSetupViewModel = viewModel(factory = ProfileSetupViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val latestDone by rememberUpdatedState(onDone)
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), viewModel::onPhotoPick)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileSetupEvent.Done -> latestDone()
                is ProfileSetupEvent.Message -> snackbar.showSnackbar(resources.getString(event.messageRes))
            }
        }
    }
    // 프로필을 읽는 중 · 저장 중이거나 만든 뒤에는 exit()가 false 라 뒤로 가기를 먹기만 한다
    BackHandler {
        if (viewModel.exit()) onExit()
    }
    ProfileSetupScreen(
        uiState = uiState,
        snackbar = snackbar,
        onNameChange = viewModel::onNameChange,
        onHandleChange = viewModel::onHandleChange,
        onRetryHandleCheck = viewModel::retryHandleCheck,
        onColorPick = viewModel::onColorPick,
        onPickPhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onSubmit = viewModel::submit,
    )
}

@Composable
fun ProfileSetupScreen(
    uiState: ProfileSetupUiState,
    snackbar: SnackbarHostState,
    onNameChange: (String) -> Unit,
    onHandleChange: (String) -> Unit,
    onRetryHandleCheck: () -> Unit,
    onColorPick: (HeaderColor) -> Unit,
    onPickPhoto: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background),
    ) {
        FixedActionsLayout(
            modifier = Modifier.fillMaxSize(),
            actions = {
                PillButton(
                    text = stringResource(R.string.link_next),
                    onClick = onSubmit,
                    enabled = uiState.canSubmit,
                    modifier = Modifier
                        .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s8, bottom = spacing.s24)
                        .fillMaxWidth(),
                )
            },
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                ProfileHeader(uiState, onPickPhoto)
                Column(Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s6, bottom = spacing.s24)) {
                    FieldLabel(stringResource(R.string.profile_header_color))
                    HeaderColorPicker(uiState.headerColor, onColorPick, enabled = uiState.canEdit)
                    FieldLabel(stringResource(R.string.profile_nickname))
                    ProfileTextField(uiState.name, onNameChange, keyboardType = KeyboardType.Text, enabled = uiState.canEdit)
                    FieldLabel(stringResource(R.string.profile_handle))
                    ProfileTextField(
                        uiState.handle,
                        onHandleChange,
                        prefix = "@",
                        keyboardType = KeyboardType.Ascii,
                        isError = uiState.handleCheck.isProblem(),
                        enabled = uiState.canEdit,
                    )
                    HandleStatus(uiState.handleCheck, onRetryHandleCheck)
                }
            }
        }
        MyPageSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = spacing.s32 * 3))
    }
}

/** 고른 머리 색 판 위에 단계 막대 · 사진 아치 · 이름 · 아이디를 미리 보여 준다. */
@Composable
private fun ProfileHeader(uiState: ProfileSetupUiState, onPickPhoto: () -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val plate by animateColorAsState(uiState.headerColor.plate(colors), label = "plate")
    val onPlate by animateColorAsState(uiState.headerColor.onPlate(colors), label = "onPlate")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WalkLogTheme.shapes.plate)
            .background(plate),
    ) {
        CoursePattern(onPlate, Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = spacing.s8, bottom = spacing.s20),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OnboardingStepBar(
                section = OnboardingSection.PROFILE,
                activeColor = onPlate,
                inactiveColor = onPlate.copy(alpha = WalkLogTheme.motion.disabledAlpha),
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            Spacer(Modifier.height(spacing.s16 + spacing.s2))
            Text(
                stringResource(R.string.onboarding_profile_eyebrow).uppercase(),
                style = WalkLogTheme.typography.eyebrow,
                color = onPlate,
            )
            Spacer(Modifier.height(spacing.s16 + spacing.s2))
            Box {
                SetupArch(uiState, plate)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = spacing.s12 + spacing.s2, y = spacing.s8)
                        .size(WalkLogTheme.sizes.iconButton)
                        .clip(WalkLogTheme.shapes.pill)
                        .background(colors.surface)
                        .border(OnboardingDimensions.cameraRing, plate, WalkLogTheme.shapes.pill)
                        .clickable(enabled = uiState.canEdit, role = Role.Button, onClick = onPickPhoto),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        WalkLogIcons.Camera,
                        stringResource(R.string.profile_change_photo),
                        tint = colors.ink,
                        modifier = Modifier.size(WalkLogTheme.sizes.iconSmall),
                    )
                }
            }
            Spacer(Modifier.height(spacing.s16))
            Text(
                uiState.trimmedName.ifEmpty { stringResource(R.string.onboarding_profile_name_empty) },
                style = WalkLogTheme.typography.title,
                color = onPlate,
            )
            Text(
                stringResource(R.string.handle_format, uiState.handle.ifEmpty { stringResource(R.string.onboarding_profile_handle_empty) }),
                style = WalkLogTheme.typography.label,
                color = onPlate,
            )
        }
    }
}

/** 프로필 사진 아치. 사진을 안 골랐으면 이름 첫 글자를 머리 색으로 쓴다. */
@Composable
private fun SetupArch(uiState: ProfileSetupUiState, plate: Color) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    val description = stringResource(R.string.profile_photo)
    Box(
        modifier = Modifier
            .size(WalkLogTheme.sizes.profileArchWidth, WalkLogTheme.sizes.profileArchHeight)
            .background(colors.surface, shapes.arch)
            .padding(WalkLogTheme.spacing.s4)
            .clip(shapes.archInner)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val photo = uiState.pickedPhoto?.toString() ?: uiState.savedPhotoUrl
        when {
            photo != null -> WalkLogPhoto(photo, contentDescription = null, modifier = Modifier.fillMaxSize())
            else -> Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
                val initial = uiState.initial
                if (initial != null) {
                    Text(initial, style = WalkLogTheme.typography.display, color = plate)
                } else {
                    Icon(WalkLogIcons.User, contentDescription = null, tint = colors.inkTertiary, modifier = Modifier.size(WalkLogTheme.sizes.avatar))
                }
            }
        }
    }
}

/** 머리 판 뒤에 옅게 깔린 계단 모양 코스 선(피그마 791:5195). */
@Composable
private fun CoursePattern(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val scaleX = size.width / PATTERN_WIDTH
        val scaleY = size.height / PATTERN_HEIGHT
        val path = Path().apply {
            moveTo(PATTERN[0] * scaleX, PATTERN[1] * scaleY)
            for (i in 2 until PATTERN.size step 2) lineTo(PATTERN[i] * scaleX, PATTERN[i + 1] * scaleY)
        }
        drawPath(
            path,
            color,
            alpha = PATTERN_ALPHA,
            style = Stroke(PATTERN_STROKE * scaleX, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun HandleStatus(check: HandleCheck, onRetry: () -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val (textRes, color) = when (check) {
        HandleCheck.Idle -> R.string.profile_handle_rule to colors.inkTertiary
        HandleCheck.Invalid -> R.string.error_handle_invalid to colors.danger
        HandleCheck.Checking -> R.string.onboarding_profile_handle_checking to colors.inkTertiary
        HandleCheck.Available -> R.string.onboarding_profile_handle_available to colors.ink
        HandleCheck.Taken -> R.string.error_handle_taken to colors.danger
        is HandleCheck.Failed -> check.messageRes to colors.danger
    }
    Row(
        modifier = Modifier.padding(top = spacing.s6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
    ) {
        Text(stringResource(textRes), style = WalkLogTheme.typography.caption, color = color)
        if (check is HandleCheck.Failed) {
            Text(
                stringResource(R.string.onboarding_profile_handle_retry),
                style = WalkLogTheme.typography.labelBold,
                color = colors.ink,
                modifier = Modifier
                    .clip(WalkLogTheme.shapes.chip)
                    .clickable(role = Role.Button, onClick = onRetry)
                    .padding(horizontal = spacing.s6, vertical = spacing.s4),
            )
        }
    }
}

private fun HandleCheck.isProblem(): Boolean =
    this == HandleCheck.Invalid || this == HandleCheck.Taken || this is HandleCheck.Failed

// 피그마 791:5195 코스 무늬 (402 × 332)
private const val PATTERN_WIDTH = 402f
private const val PATTERN_HEIGHT = 332f
private val PATTERN = floatArrayOf(-20f, 250f, 40f, 236f, 72f, 196f, 130f, 190f, 152f, 146f, 214f, 140f, 236f, 100f, 300f, 94f, 326f, 52f, 420f, 34f)
private const val PATTERN_STROKE = 10f
private const val PATTERN_ALPHA = 0.12f

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun ProfileSetupScreenPreview() {
    WalkLogTheme {
        ProfileSetupScreen(
            uiState = ProfileSetupUiState(name = "석두", handle = "seokdu.walks", handleCheck = HandleCheck.Available),
            snackbar = remember { SnackbarHostState() },
            onNameChange = {},
            onHandleChange = {},
            onRetryHandleCheck = {},
            onColorPick = {},
            onPickPhoto = {},
            onSubmit = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun ProfileSetupScreenEmptyPreview() {
    WalkLogTheme {
        ProfileSetupScreen(
            uiState = ProfileSetupUiState(handle = "ab", handleCheck = HandleCheck.Invalid, headerColor = HeaderColor.LEMON),
            snackbar = remember { SnackbarHostState() },
            onNameChange = {},
            onHandleChange = {},
            onRetryHandleCheck = {},
            onColorPick = {},
            onPickPhoto = {},
            onSubmit = {},
        )
    }
}
