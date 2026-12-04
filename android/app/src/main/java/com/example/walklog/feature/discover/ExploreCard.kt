package com.example.walklog.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.example.walklog.R
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogCard
import com.example.walklog.ui.theme.WalkLogTheme

// 프로토타입 css/screens-explore.css 의 .ex-card(362:180)
private const val CARD_ASPECT_RATIO = 362f / 180f

// 사진 아래쪽에서 이 비율부터 어두운 그늘을 깔아 흰 글자를 읽히게 한다 (프로토타입 120px / 180px)
private const val SHADE_START_FRACTION = 0.33f

/** 탐색 피드와 검색 결과가 같이 쓰는 로그 카드. 카드 전체를 누르면 로그 상세로 간다. */
@Composable
internal fun ExploreCard(
    card: ExploreCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography
    val shape = WalkLogTheme.shapes.widget

    WalkLogCard(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT_RATIO)
            .shadow(WalkLogTheme.elevation.float, shape),
        onClick = onClick,
        // 사진이 없는 로그는 흰 글자가 읽히도록 어두운 바탕을 깐다. 사진이 있으면 불러오는 동안만 옅은 바탕이 보인다
        color = if (card.photoUrl == null) colors.inkSecondary else colors.hairline,
        shape = shape,
    ) {
        if (card.photoUrl != null) {
            AsyncImage(
                model = card.photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        SHADE_START_FRACTION to Color.Transparent,
                        1f to colors.dim,
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(spacing.s20),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.s4),
            ) {
                Text(
                    text = card.title,
                    style = typography.title,
                    color = colors.onDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CardMeta(card = card)
            }
            Spacer(Modifier.width(spacing.s12))
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s4)) {
                Text(
                    text = stringResource(R.string.explore_like_label),
                    style = typography.caption,
                    color = colors.onDark,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = card.likeCount.toString(),
                    style = typography.numberMeta,
                    color = colors.onDark,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

@Composable
private fun CardMeta(card: ExploreCardUi) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val typography = WalkLogTheme.typography
    val separator = stringResource(R.string.explore_meta_separator)

    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s6)) {
        if (card.handle != null) {
            Text(
                text = card.handle,
                style = typography.dotHandle,
                color = colors.onDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .alignByBaseline()
                    .weight(1f, fill = false),
            )
            Text(separator, style = typography.caption, color = colors.onDark, modifier = Modifier.alignByBaseline())
        }
        Row(modifier = Modifier.alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(spacing.s2)) {
            Text(card.minutes.toString(), style = typography.numberMeta, color = colors.onDark, modifier = Modifier.alignByBaseline())
            Text(
                stringResource(R.string.explore_minutes_unit),
                style = typography.caption,
                color = colors.onDark,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Text(separator, style = typography.caption, color = colors.onDark, modifier = Modifier.alignByBaseline())
        Row(modifier = Modifier.alignByBaseline(), horizontalArrangement = Arrangement.spacedBy(spacing.s2)) {
            Text(card.distanceText, style = typography.numberMeta, color = colors.onDark, modifier = Modifier.alignByBaseline())
            Text(
                stringResource(R.string.explore_km_unit),
                style = typography.caption,
                color = colors.onDark,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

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
