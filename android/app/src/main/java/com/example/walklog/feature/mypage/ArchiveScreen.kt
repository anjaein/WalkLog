package com.example.walklog.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.LogCardAuthor
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
fun ArchiveRoute(
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onSignIn: () -> Unit,
    viewModel: ArchiveViewModel = viewModel(factory = ArchiveViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }
    ArchiveScreen(uiState, snackbar, onBack, onOpenPost, viewModel::remove, onSignIn)
}

@Composable
fun ArchiveScreen(
    uiState: ArchiveUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onRemove: (String) -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val title = stringResource(R.string.screen_archive)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background)
            .statusBarsPadding(),
    ) {
        when (uiState) {
            ArchiveUiState.Loading -> Column {
                ListHeader(title, null, onBack)
                LoadingState()
            }
            ArchiveUiState.SignedOut -> Column {
                ListHeader(title, null, onBack)
                SignedOutState(onSignIn)
            }
            is ArchiveUiState.Error -> Column {
                ListHeader(title, null, onBack)
                ErrorState(uiState.messageRes)
            }
            is ArchiveUiState.Ready -> LazyColumn(
                contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, bottom = navBarClearance()),
                verticalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                item { ListHeader(title, uiState.items.size, onBack) }
                if (uiState.items.isEmpty()) {
                    item {
                        MessageState(
                            title = stringResource(R.string.archive_empty_title),
                            body = stringResource(R.string.archive_empty_body),
                        )
                    }
                }
                items(uiState.items, key = { it.log.id }) { item ->
                    LogCard(
                        title = item.log.title,
                        startedAt = item.log.startedAt,
                        minutes = item.log.minutes,
                        coverUrl = item.log.coverUrl,
                        route = item.log.route,
                        accent = WalkLogTheme.colors.othersLog,
                        author = item.author,
                        saved = true,
                        onToggleSave = { onRemove(item.log.id) },
                        onClick = { onOpenPost(item.log.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
        MyPageSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarClearance()),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ArchiveScreenPreview() {
    WalkLogTheme {
        val author = LogCardAuthor("망원 고양이", "mangwon_cat", null)
        ArchiveScreen(
            ArchiveUiState.Ready(PreviewLogs.map { ArchiveItem(it.copy(isPrivate = false), author) }),
            remember { SnackbarHostState() }, {}, {}, {}, {},
        )
    }
}
