package com.example.walklog.feature.mypage

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.BuildConfig
import com.example.walklog.R
import com.example.walklog.data.language.AppLanguage
import com.example.walklog.data.model.User
import com.example.walklog.data.model.Visibility
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogAvatar
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.launch

enum class LocationAccess { PRECISE, APPROXIMATE, DENIED }

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onOpenProfileEdit: () -> Unit,
    onSignedOut: () -> Unit,
    onSignIn: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    var showReloginDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var location by remember { mutableStateOf(context.locationAccess()) }
    // 휴대폰 설정에서 권한 · 앱 언어를 바꾸고 돌아오면 다시 읽는다
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        location = context.locationAccess()
        viewModel.refreshLanguage()
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                SettingsEvent.AccountDeleted -> onSignedOut()
                SettingsEvent.RecentLoginRequired -> showReloginDialog = true
            }
        }
    }
    // 지우는 중에 화면을 나가도 삭제는 끝까지 되지만, 결과를 받을 화면이 없어져 로그인 화면으로 넘어가지 못한다
    BackHandler(enabled = isDeletingAccount) {}
    SettingsScreen(
        uiState = uiState,
        location = location,
        snackbar = snackbar,
        isDeletingAccount = isDeletingAccount,
        showReloginDialog = showReloginDialog,
        onBack = { if (!isDeletingAccount) onBack() },
        onOpenProfileEdit = onOpenProfileEdit,
        onOpenAppSettings = { context.openAppSettings() },
        onSetVisibility = viewModel::setDefaultVisibility,
        onSetLanguage = viewModel::setLanguage,
        onSignOut = {
            viewModel.signOut()
            onSignedOut()
        },
        onSignIn = onSignIn,
        onOpenTerms = onOpenTerms,
        onOpenPrivacy = onOpenPrivacy,
        onDeleteAccount = viewModel::deleteAccount,
        onRelogin = {
            if (showReloginDialog) {
                showReloginDialog = false
                viewModel.signOut()
                onSignedOut()
            }
        },
        onDismissRelogin = { showReloginDialog = false },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    location: LocationAccess,
    snackbar: SnackbarHostState,
    isDeletingAccount: Boolean,
    showReloginDialog: Boolean,
    onBack: () -> Unit,
    onOpenProfileEdit: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSetVisibility: (Visibility) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    onSignIn: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDeleteAccount: () -> Unit,
    onRelogin: () -> Unit,
    onDismissRelogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val scope = rememberCoroutineScope()
    var showVisibilitySheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val aboutMessage = stringResource(R.string.settings_about_message, BuildConfig.VERSION_NAME)
    fun show(message: String) = scope.launch { snackbar.showSnackbar(message) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ListHeader(stringResource(R.string.screen_settings), null, onBack)
            when {
                isDeletingAccount -> LoadingState()
                uiState == SettingsUiState.Loading -> LoadingState()
                uiState == SettingsUiState.SignedOut -> SignedOutState(onSignIn)
                uiState is SettingsUiState.Error -> ErrorState(uiState.messageRes)
                uiState is SettingsUiState.Ready -> Column(
                    modifier = Modifier.padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s32),
                    verticalArrangement = Arrangement.spacedBy(spacing.s16),
                ) {
                    MeCard(uiState.user, onOpenProfileEdit)
                    SettingsCard {
                        SettingsRow(
                            label = stringResource(R.string.settings_location),
                            value = stringResource(
                                when (location) {
                                    LocationAccess.PRECISE -> R.string.settings_location_precise
                                    LocationAccess.APPROXIMATE -> R.string.settings_location_approximate
                                    LocationAccess.DENIED -> R.string.settings_location_denied
                                },
                            ),
                            onClick = onOpenAppSettings,
                        )
                    }
                    SettingsCard {
                        SettingsRow(
                            label = stringResource(R.string.settings_default_visibility),
                            value = uiState.user?.let { stringResource(it.defaultVisibility.labelRes()) },
                            onClick = { if (uiState.user != null) showVisibilitySheet = true },
                        )
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_language), stringResource(uiState.language.labelRes()), onClick = { showLanguageSheet = true })
                        RowDivider()
                        SettingsRow(stringResource(R.string.screen_terms), null, onClick = onOpenTerms)
                        RowDivider()
                        SettingsRow(stringResource(R.string.screen_privacy), null, onClick = onOpenPrivacy)
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_about), BuildConfig.VERSION_NAME, onClick = { show(aboutMessage) })
                    }
                    SettingsCard {
                        SettingsRow(stringResource(R.string.link_logout), null, showChevron = false, onClick = { showSignOutDialog = true })
                        RowDivider()
                        SettingsRow(
                            stringResource(R.string.link_delete_account),
                            null,
                            showChevron = false,
                            labelColor = colors.danger,
                            onClick = { showDeleteDialog = true },
                        )
                    }
                }
            }
        }
        MyPageSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = spacing.s24))
    }

    val user = (uiState as? SettingsUiState.Ready)?.user
    if (showVisibilitySheet && user != null) {
        ModalBottomSheet(
            onDismissRequest = { showVisibilitySheet = false },
            containerColor = colors.surface,
            shape = WalkLogTheme.shapes.sheet,
        ) {
            OptionSheet(
                title = stringResource(R.string.settings_default_visibility),
                hint = stringResource(R.string.settings_visibility_hint),
                options = Visibility.entries,
                current = user.defaultVisibility,
                label = { stringResource(it.labelRes()) },
                icon = { it.icon() },
            ) {
                onSetVisibility(it)
                showVisibilitySheet = false
            }
        }
    }
    val language = (uiState as? SettingsUiState.Ready)?.language
    if (showLanguageSheet && language != null) {
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            containerColor = colors.surface,
            shape = WalkLogTheme.shapes.sheet,
        ) {
            OptionSheet(
                title = stringResource(R.string.settings_language),
                hint = null,
                options = AppLanguage.entries,
                current = language,
                label = { stringResource(it.labelRes()) },
                icon = null,
            ) {
                showLanguageSheet = false
                onSetLanguage(it)
            }
        }
    }
    if (showSignOutDialog) {
        SettingsDialog(
            icon = WalkLogIcons.Logout,
            title = stringResource(R.string.settings_logout_title),
            body = stringResource(R.string.settings_logout_body),
            confirmText = stringResource(R.string.link_logout),
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }
    if (showDeleteDialog) {
        SettingsDialog(
            icon = WalkLogIcons.Warning,
            title = stringResource(R.string.settings_delete_title),
            body = stringResource(R.string.settings_delete_body),
            confirmText = stringResource(R.string.settings_delete_confirm),
            danger = true,
            onConfirm = {
                if (showDeleteDialog) {
                    showDeleteDialog = false
                    onDeleteAccount()
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
    if (showReloginDialog) {
        SettingsDialog(
            title = stringResource(R.string.settings_relogin_title),
            confirmText = stringResource(R.string.settings_relogin_confirm),
            onConfirm = onRelogin,
            onDismiss = onDismissRelogin,
        )
    }
}

@Composable
private fun MeCard(user: User?, onClick: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WalkLogTheme.shapes.widget)
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = spacing.s16, vertical = spacing.s12 + spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12 + spacing.s2),
    ) {
        WalkLogAvatar(user?.photoUrl, contentDescription = null, size = WalkLogTheme.sizes.avatarLarge)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s2)) {
            Text(
                text = user?.name ?: stringResource(R.string.profile_missing),
                style = WalkLogTheme.typography.subhead,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user != null) {
                Text(stringResource(R.string.handle_format, user.handle), style = WalkLogTheme.typography.caption, color = colors.inkSecondary)
            }
        }
        Icon(WalkLogIcons.ChevronRight, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(WalkLogTheme.sizes.iconSmall))
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WalkLogTheme.shapes.widget)
            .background(WalkLogTheme.colors.surface),
    ) { content() }
}

@Composable
private fun SettingsRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
    showChevron: Boolean = true,
    labelColor: Color = WalkLogTheme.colors.ink,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(WalkLogTheme.sizes.listRow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = spacing.s20, end = spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
    ) {
        Text(label, style = WalkLogTheme.typography.body, color = labelColor, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = WalkLogTheme.typography.body, color = colors.inkTertiary)
        }
        if (showChevron) {
            Icon(WalkLogIcons.ChevronRight, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(WalkLogTheme.sizes.iconSmall))
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = WalkLogTheme.spacing.s20),
        thickness = WalkLogTheme.sizes.hairline,
        color = WalkLogTheme.colors.hairline,
    )
}

@Composable
private fun <T> OptionSheet(
    title: String,
    hint: String?,
    options: List<T>,
    current: T,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector)?,
    onPick: (T) -> Unit,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Column(Modifier.padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s32)) {
        Text(title, style = WalkLogTheme.typography.title, color = colors.ink)
        if (hint != null) {
            Spacer(Modifier.height(spacing.s4))
            Text(hint, style = WalkLogTheme.typography.label, color = colors.inkTertiary)
        }
        Spacer(Modifier.height(spacing.s8))
        options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WalkLogTheme.sizes.listRow)
                    .clickable(role = Role.RadioButton) { onPick(option) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s12 + spacing.s2),
            ) {
                if (icon != null) {
                    Icon(icon(option), contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.icon))
                }
                Text(label(option), style = WalkLogTheme.typography.body, color = colors.ink, modifier = Modifier.weight(1f))
                RadioButton(
                    selected = option == current,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = colors.ink, unselectedColor = colors.inkTertiary),
                )
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector? = null,
    body: String? = null,
    danger: Boolean = false,
) {
    val colors = WalkLogTheme.colors
    val accent = if (danger) colors.danger else colors.ink
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = WalkLogTheme.shapes.widget,
        icon = icon?.let { { Icon(it, contentDescription = null, tint = accent, modifier = Modifier.size(WalkLogTheme.sizes.avatarMedium)) } },
        title = { Text(title, style = WalkLogTheme.typography.title, color = colors.ink) },
        text = body?.let { { Text(it, style = WalkLogTheme.typography.body, color = if (danger) colors.danger else colors.inkSecondary) } },
        confirmButton = {
            PillButton(confirmText, onClick = onConfirm, size = PillSize.SMALL, style = PillStyle.INK)
        },
        dismissButton = {
            PillButton(stringResource(R.string.action_cancel), onClick = onDismiss, size = PillSize.SMALL, style = PillStyle.GHOST)
        },
    )
}

private fun Visibility.labelRes(): Int = when (this) {
    Visibility.PUBLIC -> R.string.visibility_public
    Visibility.PRIVATE -> R.string.visibility_private
}

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.settings_language_system
    AppLanguage.KOREAN -> R.string.settings_language_korean
    AppLanguage.ENGLISH -> R.string.settings_language_english
}

private fun Visibility.icon(): ImageVector = when (this) {
    Visibility.PUBLIC -> WalkLogIcons.Globe
    Visibility.PRIVATE -> WalkLogIcons.Lock
}

private fun Context.locationAccess(): LocationAccess {
    fun granted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    return when {
        granted(Manifest.permission.ACCESS_FINE_LOCATION) -> LocationAccess.PRECISE
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationAccess.APPROXIMATE
        else -> LocationAccess.DENIED
    }
}

// 권한은 앱 안에서 거둘 수 없어서, 휴대폰 설정의 이 앱 화면을 연다
private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    WalkLogTheme {
        SettingsScreen(
            SettingsUiState.Ready(PreviewMe, AppLanguage.SYSTEM), LocationAccess.PRECISE, remember { SnackbarHostState() },
            isDeletingAccount = false, showReloginDialog = false,
            onBack = {}, onOpenProfileEdit = {}, onOpenAppSettings = {}, onSetVisibility = {}, onSetLanguage = {}, onSignOut = {}, onSignIn = {},
            onOpenTerms = {}, onOpenPrivacy = {}, onDeleteAccount = {}, onRelogin = {}, onDismissRelogin = {},
        )
    }
}
