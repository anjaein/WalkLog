package com.example.walklog.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.data.model.User
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.NotFoundScreen
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme
import java.util.Calendar

@Composable
fun UserProfileRoute(
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onEditProfile: () -> Unit,
    onGoHome: () -> Unit,
    viewModel: UserProfileViewModel = viewModel(factory = UserProfileViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }
    UserProfileScreen(uiState, snackbar, onBack, onOpenPost, onEditProfile, onGoHome)
}

@Composable
fun UserProfileScreen(
    uiState: UserProfileUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onEditProfile: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState == UserProfileUiState.NotFound) {
        NotFoundScreen(onGoHome = onGoHome, modifier = modifier)
        return
    }
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when (uiState) {
            is UserProfileUiState.Ready -> LazyColumn(
                contentPadding = PaddingValues(bottom = spacing.s32),
                verticalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                item { ProfileHead(uiState.user, uiState.logs.size, onEditProfile.takeIf { uiState.isMe }) }
                if (uiState.logsFailed) {
                    item { MessageState(title = stringResource(R.string.user_profile_logs_error)) }
                } else if (uiState.logs.isEmpty()) {
                    item { MessageState(title = stringResource(R.string.user_profile_no_logs)) }
                }
                items(uiState.logs, key = { it.id }) { log ->
                    LogCard(
                        title = log.title,
                        minutes = log.minutes,
                        distanceText = log.distanceText,
                        likeCount = log.likeCount,
                        coverUrl = log.coverUrl,
                        routeSegments = log.routeSegments,
                        isMine = log.isMine,
                        onClick = { onOpenPost(log.id) },
                        modifier = Modifier.padding(horizontal = spacing.gutter),
                        stampAt = log.startedAt,
                    )
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
            else -> Column(
                Modifier
                    .statusBarsPadding()
                    .padding(top = spacing.s32 * 2),
            ) {
                when (uiState) {
                    is UserProfileUiState.Error -> ErrorState(uiState.messageRes)
                    else -> LoadingState()
                }
            }
        }
        CircleIconButton(
            WalkLogIcons.Back,
            stringResource(R.string.action_back),
            onBack,
            style = CircleIconButtonStyle.FLOAT,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = spacing.s16, top = spacing.s12),
        )
        MyPageSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = spacing.s24))
    }
}

@Composable
private fun ProfileHead(user: User, logCount: Int, onEditProfile: (() -> Unit)?) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val onPlate = user.headerColor.onPlate(colors)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(user.headerColor.plate(colors), WalkLogTheme.shapes.plate)
            .statusBarsPadding()
            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s32 * 2, bottom = spacing.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArchPhoto(user.photoUrl, stringResource(R.string.profile_photo_of, user.name))
        Spacer(Modifier.height(spacing.s16))
        Text(user.name, style = WalkLogTheme.typography.display, color = onPlate, textAlign = TextAlign.Center)
        Text(stringResource(R.string.handle_format, user.handle), style = WalkLogTheme.typography.label, color = onPlate)
        if (user.bio.isNotBlank()) {
            Spacer(Modifier.height(spacing.s12))
            Text(user.bio, style = WalkLogTheme.typography.body, color = onPlate, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(spacing.s16))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
            if (user.area.isNotBlank()) InfoChip(WalkLogIcons.Pin, user.area, onPlate)
            if (user.joinedAt > 0) InfoChip(WalkLogIcons.Calendar, joinedText(user.joinedAt), onPlate)
        }
        Spacer(Modifier.height(spacing.s20))
        Text(
            pluralStringResource(R.plurals.user_profile_log_count, logCount, logCount),
            style = WalkLogTheme.typography.labelBold,
            color = onPlate,
        )
        if (onEditProfile != null) {
            Spacer(Modifier.height(spacing.s16))
            PillButton(
                text = stringResource(R.string.screen_profile_edit),
                onClick = onEditProfile,
                size = PillSize.SMALL,
                style = PillStyle.LINE,
            )
        }
    }
    Spacer(Modifier.height(spacing.s4))
}

@Composable
private fun InfoChip(icon: ImageVector, text: String, color: Color) {
    val spacing = WalkLogTheme.spacing
    Row(
        modifier = Modifier
            .height(WalkLogTheme.sizes.chip)
            .background(WalkLogTheme.colors.dim.copy(alpha = CHIP_ALPHA), WalkLogTheme.shapes.pill)
            .padding(horizontal = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(WalkLogTheme.sizes.iconSmall))
        Text(text, style = WalkLogTheme.typography.labelBold, color = color)
    }
}

@Composable
private fun joinedText(epochMillis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return stringResource(R.string.user_profile_joined, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1)
}

// 판 색 위에 옅은 먹색 칩을 올린다
private const val CHIP_ALPHA = 0.16f

@Preview(showBackground = true)
@Composable
private fun UserProfileScreenPreview() {
    WalkLogTheme {
        UserProfileScreen(
            UserProfileUiState.Ready(
                PreviewMe.copy(uid = "cat", name = "망원 고양이", handle = "mangwon_cat", headerColor = HeaderColor.COBALT),
                PreviewLogs.map { it.copy(isPrivate = false, isMine = false) },
                savedIds = setOf(PreviewLogs.first().id),
                isMe = false,
            ),
            remember { SnackbarHostState() }, {}, {}, {}, {},
        )
    }
}
