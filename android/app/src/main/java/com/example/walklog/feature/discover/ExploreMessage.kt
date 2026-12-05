package com.example.walklog.feature.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.example.walklog.R
import com.example.walklog.domain.GeoPoint
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
internal fun ExploreErrorMessage(error: ExploreError, bottomSpace: Dp, onRetry: () -> Unit) {
    ExploreMessage(
        text = stringResource(error.messageRes),
        detail = error.detailRes?.let { stringResource(it) },
        bottomSpace = bottomSpace,
        actionText = if (error.canRetry) stringResource(R.string.action_retry) else null,
        onAction = onRetry,
    )
}

/** 목록 대신 가운데에 보이는 안내 문구(빈 목록 · 오류). actionText 가 있으면 그 아래 버튼을 둔다. */
@Composable
internal fun ExploreMessage(
    text: String,
    bottomSpace: Dp,
    detail: String? = null,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WalkLogTheme.spacing.gutter)
            .padding(bottom = bottomSpace),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (detail == null) {
            Text(
                text = text,
                style = WalkLogTheme.typography.body,
                color = WalkLogTheme.colors.inkTertiary,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = text,
                style = WalkLogTheme.typography.subhead,
                color = WalkLogTheme.colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(WalkLogTheme.spacing.s6))
            Text(
                text = detail,
                style = WalkLogTheme.typography.label,
                color = WalkLogTheme.colors.inkTertiary,
                textAlign = TextAlign.Center,
            )
        }
        if (actionText != null) {
            Spacer(Modifier.height(WalkLogTheme.spacing.s16))
            PillButton(text = actionText, onClick = onAction, size = PillSize.SMALL, style = PillStyle.LINE)
        }
    }
}

// 미리보기 카드에 그릴 걸은 길
internal val PreviewCardRoute = listOf(
    GeoPoint(37.5560, 126.9010), GeoPoint(37.5552, 126.9030), GeoPoint(37.5541, 126.9036),
    GeoPoint(37.5530, 126.9061), GeoPoint(37.5522, 126.9080),
)
