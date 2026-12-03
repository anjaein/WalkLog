package com.example.walklog.feature.auth.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
fun SignUpRoute(
    onBack: () -> Unit,
    onSignedIn: (AfterSignIn) -> Unit,
    viewModel: SignUpViewModel = viewModel(factory = SignUpViewModel.Factory),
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
    SignUpScreen(
        uiState = uiState,
        snackbar = snackbar,
        onBack = { if (!uiState.busy) onBack() },
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePasswordVisible = viewModel::onTogglePasswordVisible,
        onSubmit = viewModel::submit,
    )
}

/** 이메일 가입. ② 로그인 화면과 같은 틀에 비밀번호 규칙 안내가 붙는다. 비밀번호 확인 칸은 없다(피그마 개발 메모 795:5493). */
@Composable
fun SignUpScreen(
    uiState: SignUpUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    AuthFormLayout(
        eyebrow = stringResource(R.string.onboarding_sign_up_eyebrow),
        title = stringResource(R.string.onboarding_sign_up_title),
        snackbar = snackbar,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PillButton(
                text = stringResource(R.string.onboarding_sign_up_action),
                onClick = onSubmit,
                enabled = uiState.canSubmit,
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
        Spacer(Modifier.height(WalkLogTheme.spacing.s20))
        PasswordField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            visible = uiState.passwordVisible,
            onToggleVisible = onTogglePasswordVisible,
            placeholder = stringResource(R.string.onboarding_password_new_placeholder),
            onDone = {
                focus.clearFocus()
                onSubmit()
            },
            isNew = true,
            enabled = !uiState.busy,
        )
        FieldNote(stringResource(R.string.onboarding_password_rule))
        if (uiState.formError != null) FieldNote(stringResource(uiState.formError), isError = true)
    }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun SignUpScreenPreview() {
    WalkLogTheme {
        SignUpScreen(SignUpUiState(email = "seokdu@walklog.kr", password = "walklog25"), remember { SnackbarHostState() }, {}, {}, {}, {}, {})
    }
}
