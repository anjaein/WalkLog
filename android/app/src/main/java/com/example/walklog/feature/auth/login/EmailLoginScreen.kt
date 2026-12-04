package com.example.walklog.feature.auth.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.feature.auth.permission.FixedActionsLayout
import com.example.walklog.feature.mypage.BackButton
import com.example.walklog.feature.mypage.MyPageSnackbarHost
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.theme.OnboardingLoginDimensions
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
fun EmailLoginRoute(
    onBack: () -> Unit,
    onSignUp: () -> Unit,
    onSignedIn: (AfterSignIn) -> Unit,
    viewModel: EmailLoginViewModel = viewModel(factory = EmailLoginViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LoginEvent.SignedIn -> onSignedIn(event.next)
                is LoginEvent.Message -> snackbar.showSnackbar(resources.getString(event.messageRes))
            }
        }
    }
    // 로그인 · 가입 요청은 기다리기를 취소해도 Firebase 에서 계속 진행돼서, 끝날 때까지 떠나지 못하게 한다
    BackHandler(enabled = uiState.busy) {}
    EmailLoginScreen(
        uiState = uiState,
        snackbar = snackbar,
        onBack = { if (!uiState.busy) onBack() },
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisible = viewModel::onTogglePasswordVisible,
        onSubmit = viewModel::submit,
        onForgotPassword = viewModel::sendPasswordReset,
        onSignUp = onSignUp,
    )
}

/** 온보딩 ② 이메일 로그인(피그마 791:5153 · ②-1 795:5183). 가입은 아래 '가입하기'로 따로 간다. */
@Composable
fun EmailLoginScreen(
    uiState: EmailLoginUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onSignUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val spacing = WalkLogTheme.spacing
    AuthFormLayout(
        eyebrow = stringResource(R.string.onboarding_email_eyebrow),
        title = stringResource(R.string.onboarding_email_title),
        snackbar = snackbar,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PillButton(
                text = stringResource(R.string.link_next),
                onClick = onSubmit,
                enabled = uiState.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            PillButton(
                text = stringResource(R.string.onboarding_go_sign_up),
                onClick = onSignUp,
                size = PillSize.MEDIUM,
                style = PillStyle.GHOST,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        EmailField(
            value = uiState.email,
            onValueChange = onEmailChange,
            errorRes = uiState.emailError,
            onNext = { focus.moveFocus(FocusDirection.Down) },
            enabled = !uiState.busy,
        )
        Spacer(Modifier.height(spacing.s20))
        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            visible = uiState.passwordVisible,
            onToggleVisible = onTogglePasswordVisible,
            placeholder = stringResource(R.string.onboarding_password_placeholder),
            onDone = {
                focus.clearFocus()
                onSubmit()
            },
            enabled = !uiState.busy,
        )
        if (uiState.formError != null) FieldNote(stringResource(uiState.formError), isError = true)
        Text(
            stringResource(R.string.onboarding_forgot_password),
            style = WalkLogTheme.typography.labelBold.copy(textDecoration = TextDecoration.Underline),
            color = WalkLogTheme.colors.inkSecondary,
            modifier = Modifier
                .padding(top = spacing.s12)
                .clip(WalkLogTheme.shapes.chip)
                .clickable(enabled = !uiState.sendingReset && !uiState.busy, role = Role.Button, onClick = onForgotPassword)
                .padding(vertical = spacing.s8),
        )
    }
}

/** ② 이메일 · 가입 화면 공통 틀: 뒤로, 머리, 칸들(스크롤), 아래 버튼. 버튼은 키보드를 따라 오르지 않는다. */
@Composable
internal fun AuthFormLayout(
    eyebrow: String,
    title: String,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background),
    ) {
        FixedActionsLayout(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            actions = {
                Column(
                    modifier = Modifier.padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s16),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = actions,
                )
            },
        ) {
            Box(Modifier.padding(start = spacing.s8, top = spacing.s12)) { BackButton(onBack) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.gutter),
            ) {
                OnboardingHeading(eyebrow = eyebrow, title = title, modifier = Modifier.padding(top = spacing.s8))
                Spacer(Modifier.height(OnboardingLoginDimensions.formTop))
                content()
                Spacer(Modifier.height(spacing.s24))
            }
        }
        MyPageSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = WalkLogTheme.sizes.pillLarge * 2 + spacing.s24),
        )
    }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun EmailLoginScreenPreview() {
    WalkLogTheme {
        EmailLoginScreen(
            EmailLoginUiState(email = "seokdu@walklog", emailError = R.string.onboarding_email_invalid),
            remember { SnackbarHostState() }, {}, {}, {}, {}, {}, {}, {},
        )
    }
}
