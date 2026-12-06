package com.example.walklog.feature.auth.login

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.example.walklog.R
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

/** 온보딩 화면 머리: 영문 한 줄 + 큰 제목(+ 설명). 가운데 정렬. */
@Composable
internal fun OnboardingHeading(eyebrow: String, title: String, modifier: Modifier = Modifier, body: String? = null) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(eyebrow, style = WalkLogTheme.typography.eyebrow, color = colors.inkSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(spacing.s12))
        Text(title, style = WalkLogTheme.typography.display, color = colors.ink, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(spacing.s12))
            Text(body, style = WalkLogTheme.typography.body, color = colors.inkTertiary, textAlign = TextAlign.Center)
        }
    }
}

/** 이메일 칸. 형식이 틀렸으면 테두리를 빨갛게 하고 아래에 [errorRes]를 띄운다. */
@Composable
internal fun EmailField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes errorRes: Int?,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier) {
        FieldLabel(stringResource(R.string.onboarding_email_label))
        AuthTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.onboarding_email_placeholder),
            contentType = ContentType.EmailAddress,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            isError = errorRes != null,
            enabled = enabled,
        )
        if (errorRes != null) FieldNote(stringResource(errorRes), isError = true)
    }
}

/** 비밀번호 칸 + 눈 아이콘. [isNew]면 가입용(새 비밀번호 자동 완성). */
@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    placeholder: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    enabled: Boolean = true,
) {
    Column(modifier) {
        FieldLabel(stringResource(R.string.onboarding_password_label))
        AuthTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            contentType = if (isNew) ContentType.NewPassword else ContentType.Password,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            enabled = enabled,
            trailing = {
                val description = stringResource(if (visible) R.string.onboarding_password_hide else R.string.onboarding_password_show)
                Box(
                    modifier = Modifier
                        .size(WalkLogTheme.sizes.iconButton)
                        .clip(WalkLogTheme.shapes.pill)
                        .clickable(role = Role.Button, onClickLabel = description, onClick = onToggleVisible),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (visible) WalkLogIcons.EyeOff else WalkLogIcons.Eye,
                        contentDescription = description,
                        tint = WalkLogTheme.colors.inkTertiary,
                        modifier = Modifier.size(WalkLogTheme.sizes.icon),
                    )
                }
            },
        )
    }
}

@Composable
internal fun FieldNote(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    Text(
        text,
        style = WalkLogTheme.typography.caption,
        color = if (isError) WalkLogTheme.colors.danger else WalkLogTheme.colors.inkTertiary,
        modifier = modifier.padding(top = WalkLogTheme.spacing.s8),
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = WalkLogTheme.typography.labelBold,
        color = WalkLogTheme.colors.inkSecondary,
        modifier = Modifier.padding(bottom = WalkLogTheme.spacing.s8),
    )
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentType: ContentType,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    isError: Boolean = false,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val spacing = WalkLogTheme.spacing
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
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions.copy(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
        keyboardActions = keyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.contentType = contentType },
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.input)
                    .background(colors.surface, WalkLogTheme.shapes.chip)
                    .border(if (focused || isError) sizes.hairline * 2 else sizes.hairline, borderColor, WalkLogTheme.shapes.chip)
                    .padding(start = spacing.s16, end = if (trailing != null) spacing.s4 else spacing.s16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = WalkLogTheme.typography.body, color = colors.inkTertiary)
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}
