package com.example.walklog.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.feature.record.RecordingAction
import com.example.walklog.feature.record.rememberStopRecordingConfirm
import com.example.walklog.feature.record.rememberTodayLogSource
import com.example.walklog.ui.components.LogCard
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 로그가 없을 때의 버튼은 지도 탭 기록 버튼과 같은 규칙([RecordingAction])을 따른다.
 * 기록 중이면 확인창을 거쳐 기록을 멈추고, 그 밖에는(기록이 없어도) 오늘의 로그로 간다.
 */
@Composable
fun MyLogsRoute(
    onBack: () -> Unit,
    onOpenLog: (String) -> Unit,
    onOpenTodayLog: () -> Unit,
    onSignIn: () -> Unit,
    viewModel: MyLogsViewModel = viewModel(factory = MyLogsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stopOutcome by viewModel.stopOutcome.collectAsStateWithLifecycle()
    val confirmStop = rememberStopRecordingConfirm(stopOutcome, viewModel::stopRecording)
    MyLogsScreen(uiState, onBack, onOpenLog, onSignIn, onRecordingAction = { action ->
        when (action) {
            RecordingAction.STOP -> confirmStop()
            RecordingAction.TODAY_LOG -> onOpenTodayLog()
        }
    })
}

@Composable
fun MyLogsScreen(
    uiState: MyLogsUiState,
    onBack: () -> Unit,
    onOpenLog: (String) -> Unit,
    onSignIn: () -> Unit,
    onRecordingAction: (RecordingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val title = stringResource(R.string.screen_my_logs)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background)
            .statusBarsPadding(),
    ) {
        when (uiState) {
            MyLogsUiState.Loading -> {
                ListHeader(title, null, onBack)
                LoadingState()
            }
            MyLogsUiState.SignedOut -> {
                ListHeader(title, null, onBack)
                SignedOutState(onSignIn)
            }
            is MyLogsUiState.Error -> {
                ListHeader(title, null, onBack)
                ErrorState(uiState.messageRes)
            }
            is MyLogsUiState.Ready -> LazyColumn(
                contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, bottom = navBarClearance()),
                verticalArrangement = Arrangement.spacedBy(spacing.s12),
            ) {
                item { ListHeader(title, uiState.logs.size, onBack) }
                if (uiState.logs.isEmpty()) {
                    item {
                        val action = uiState.recordingAction
                        val todayLog = rememberTodayLogSource()
                        MessageState(
                            title = stringResource(R.string.my_logs_empty_title),
                            body = stringResource(R.string.my_logs_empty_body),
                            actionLabel = stringResource(
                                when (action) {
                                    RecordingAction.STOP -> R.string.walk_record_stop
                                    RecordingAction.TODAY_LOG -> R.string.my_logs_empty_action
                                },
                            ),
                            onAction = {
                                if (action == RecordingAction.TODAY_LOG) todayLog.mark()
                                onRecordingAction(action)
                            },
                            actionModifier = todayLog.modifier,
                            actionStyle = PillStyle.TOMATO,
                            actionTrailingIcon = if (action == RecordingAction.TODAY_LOG) WalkLogIcons.ChevronRight else null,
                        )
                    }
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
                        onClick = { onOpenLog(log.id) },
                        stampAt = log.startedAt,
                        isPrivate = log.isPrivate,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyLogsScreenPreview() {
    WalkLogTheme {
        MyLogsScreen(MyLogsUiState.Ready(PreviewLogs), {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun MyLogsEmptyPreview() {
    WalkLogTheme {
        MyLogsScreen(MyLogsUiState.Ready(emptyList()), {}, {}, {}, {})
    }
}
