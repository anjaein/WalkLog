package com.example.walklog.feature.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.walklog.R
import com.example.walklog.data.recording.RecordingStopOutcome
import com.example.walklog.ui.components.WalkLogConfirmDialog
import com.example.walklog.ui.components.WalkLogIcons

/**
 * 앱 안의 '기록 멈추기'는 모두 이 확인창을 거친다 (프로토타입 rec.js confirmStop()). 알림의 멈추기는 바로 멈춘다.
 * 돌려준 함수를 부르면 창이 뜨고, '멈추기'를 누르면 [onStop]을 부른다.
 * 그날 걸은 길이 없으면(0m) 멈출 때 그날 기록이 지워지므로 [outcome]에 따라 둘째 줄만 바꾼다.
 */
@Composable
internal fun rememberStopRecordingConfirm(outcome: RecordingStopOutcome, onStop: () -> Unit): () -> Unit {
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) {
        WalkLogConfirmDialog(
            title = stringResource(R.string.recording_stop_title),
            body = stringResource(
                when (outcome) {
                    RecordingStopOutcome.KEEPS_WALK -> R.string.recording_stop_body
                    RecordingStopOutcome.DROPS_NO_WALK -> R.string.recording_stop_body_no_walk
                    RecordingStopOutcome.DROPS_NO_WALK_WITH_PHOTOS -> R.string.recording_stop_body_no_walk_photos
                },
            ),
            icon = WalkLogIcons.Stop,
            confirmText = stringResource(R.string.recording_stop_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                open = false
                onStop()
            },
            onDismiss = { open = false },
        )
    }
    return { open = true }
}
