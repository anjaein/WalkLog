package com.example.walklog.feature.mypage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
fun ProfileEditRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onSignIn: () -> Unit,
    viewModel: ProfileEditViewModel = viewModel(factory = ProfileEditViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), viewModel::onPhotoPick)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEditEvent.Saved -> onSaved()
                is ProfileEditEvent.Message -> snackbar.showSnackbar(resources.getString(event.messageRes))
            }
        }
    }
    ProfileEditScreen(
        uiState = uiState,
        snackbar = snackbar,
        onBack = onBack,
        onSave = viewModel::save,
        onNameChange = viewModel::onNameChange,
        onHandleChange = viewModel::onHandleChange,
        onColorPick = viewModel::onColorPick,
        onAreaChange = viewModel::onAreaChange,
        onPickPhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onSignIn = onSignIn,
    )
}

@Composable
fun ProfileEditScreen(
    uiState: ProfileEditUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onHandleChange: (String) -> Unit,
    onColorPick: (HeaderColor) -> Unit,
    onAreaChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when (uiState) {
            is ProfileEditUiState.Editing -> EditingContent(
                uiState, onBack, onSave, onNameChange, onHandleChange, onColorPick, onAreaChange, onPickPhoto,
            )
            else -> Column(Modifier.statusBarsPadding()) {
                ListHeader(stringResource(R.string.screen_profile_edit), null, onBack)
                when (uiState) {
                    ProfileEditUiState.SignedOut -> SignedOutState(onSignIn)
                    ProfileEditUiState.Missing -> MessageState(
                        title = stringResource(R.string.profile_missing),
                        body = stringResource(R.string.profile_missing_body),
                    )
                    is ProfileEditUiState.Error -> ErrorState(uiState.messageRes)
                    else -> LoadingState()
                }
            }
        }
        MyPageSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = WalkLogTheme.spacing.s24))
    }
}

@Composable
private fun EditingContent(
    state: ProfileEditUiState.Editing,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onHandleChange: (String) -> Unit,
    onColorPick: (HeaderColor) -> Unit,
    onAreaChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
) {
    val form = state.form
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val plate by animateColorAsState(form.headerColor.plate(colors), label = "plate")
    val onPlate by animateColorAsState(form.headerColor.onPlate(colors), label = "onPlate")

    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .imePadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(WalkLogTheme.shapes.plate)
                .background(plate),
        ) {
            PlateRoute(PlateRouteShape.UPHILL, onPlate, sizes.plateRouteStroke, Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = spacing.s12, end = spacing.gutter, top = spacing.s12, bottom = spacing.s20 + spacing.s2),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircleIconButton(WalkLogIcons.Back, stringResource(R.string.action_back), onBack, style = CircleIconButtonStyle.FLOAT)
                    Text(
                        stringResource(R.string.screen_profile_edit),
                        style = WalkLogTheme.typography.title,
                        color = onPlate,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = spacing.s12),
                    )
                    PillButton(
                        text = stringResource(R.string.link_save),
                        onClick = onSave,
                        size = PillSize.SMALL,
                        style = PillStyle.LINE,
                        enabled = form.canSave && !state.saving,
                    )
                }
                Spacer(Modifier.height(spacing.s4))
                Box {
                    ArchPhoto(form.previewPhoto, stringResource(R.string.profile_photo))
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = spacing.s12 + spacing.s2, y = spacing.s6)
                            .size(sizes.iconButton)
                            .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.pill)
                            .background(colors.surface, WalkLogTheme.shapes.pill)
                            .clickable(role = Role.Button, onClick = onPickPhoto),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(WalkLogIcons.Camera, stringResource(R.string.profile_change_photo), tint = colors.ink, modifier = Modifier.size(sizes.iconSmall))
                    }
                }
                Spacer(Modifier.height(spacing.s12 + spacing.s2))
                Text(form.trimmedName.ifEmpty { form.original.name }, style = WalkLogTheme.typography.title, color = onPlate)
                Text(
                    stringResource(R.string.handle_format, form.handle.ifEmpty { form.original.handle }),
                    style = WalkLogTheme.typography.caption,
                    color = onPlate,
                )
            }
        }

        Column(Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s20, bottom = spacing.s32 + spacing.s8)) {
            FieldLabel(stringResource(R.string.profile_header_color))
            HeaderColorPicker(form.headerColor, onColorPick)
            FieldLabel(stringResource(R.string.profile_nickname))
            ProfileTextField(form.name, onNameChange, keyboardType = KeyboardType.Text)
            FieldLabel(stringResource(R.string.profile_handle))
            ProfileTextField(form.handle, onHandleChange, prefix = "@", keyboardType = KeyboardType.Ascii, isError = state.handleError != null)
            if (state.handleError != null) {
                Text(
                    stringResource(state.handleError),
                    style = WalkLogTheme.typography.caption,
                    color = colors.danger,
                    modifier = Modifier.padding(top = spacing.s6),
                )
            } else {
                Text(
                    stringResource(R.string.profile_handle_rule),
                    style = WalkLogTheme.typography.caption,
                    color = colors.inkTertiary,
                    modifier = Modifier.padding(top = spacing.s6),
                )
            }
            FieldLabel(stringResource(R.string.profile_area))
            ProfileTextField(form.area, onAreaChange, keyboardType = KeyboardType.Text, placeholder = stringResource(R.string.profile_area_hint))
        }
    }
}

/** 머리 색 다섯 개 중 하나를 고르는 동그라미 줄. 온보딩 프로필 만들기도 같이 쓴다. */
@Composable
internal fun HeaderColorPicker(
    selected: HeaderColor,
    onPick: (HeaderColor) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    Row(modifier.selectableGroup().offset(x = -spacing.s6)) {
        HeaderColor.entries.forEach { color ->
            val isSelected = color == selected
            val label = stringResource(color.labelRes())
            Box(
                modifier = Modifier
                    .size(sizes.iconButton)
                    .clip(WalkLogTheme.shapes.pill)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = { onPick(color) })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(sizes.swatchRing)
                        .border(spacing.s2, if (isSelected) colors.ink else colors.background, WalkLogTheme.shapes.pill),
                )
                Box(
                    Modifier
                        .size(sizes.swatch)
                        .background(color.plate(colors), WalkLogTheme.shapes.pill),
                )
            }
        }
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text,
        style = WalkLogTheme.typography.labelBold,
        color = WalkLogTheme.colors.inkSecondary,
        modifier = Modifier.padding(top = WalkLogTheme.spacing.s16 + WalkLogTheme.spacing.s2, bottom = WalkLogTheme.spacing.s8),
    )
}

@Composable
internal fun ProfileTextField(
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    prefix: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    placeholder: String? = null,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor = when {
        isError -> colors.danger
        focused -> colors.ink
        else -> colors.hairline
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = WalkLogTheme.typography.body.copy(color = colors.ink),
        cursorBrush = SolidColor(colors.tomato),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.input)
                    .background(colors.surface, WalkLogTheme.shapes.chip)
                    .border(if (focused || isError) sizes.hairline * 2 else sizes.hairline, borderColor, WalkLogTheme.shapes.chip)
                    .padding(horizontal = WalkLogTheme.spacing.s16),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s2),
            ) {
                if (prefix != null) Text(prefix, style = WalkLogTheme.typography.body, color = colors.inkTertiary)
                Box(Modifier.weight(1f)) {
                    if (placeholder != null && value.isEmpty()) {
                        Text(placeholder, style = WalkLogTheme.typography.body, color = colors.inkTertiary)
                    }
                    inner()
                }
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ProfileEditScreenPreview() {
    WalkLogTheme {
        ProfileEditScreen(
            ProfileEditUiState.Editing(ProfileForm(PreviewMe, name = "석두 ")),
            remember { SnackbarHostState() }, {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}
