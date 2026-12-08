package com.example.walklog.feature.mypage

import androidx.annotation.StringRes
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.walklog.R
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.AppContainer
import com.example.walklog.data.HandleTakenException
import com.example.walklog.data.InvalidHandleException
import com.example.walklog.data.NetworkException
import com.example.walklog.data.NotFoundException
import com.example.walklog.data.PermissionDeniedException
import com.example.walklog.data.PhotoUnreadableException
import com.example.walklog.data.PhotoUploadException
import com.example.walklog.data.TooManyRequestsException
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.isMyLog
import com.example.walklog.data.model.toGeoSegments
import com.example.walklog.domain.GeoPoint
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.formatDistanceKm
import com.example.walklog.ui.theme.WalkLogColors
import com.example.walklog.ui.theme.WalkLogTheme

/** ViewModel 공장. 앱 시작 때 만든 Repository 모음([AppContainer])을 꺼내 넘긴다. */
internal inline fun <reified VM : ViewModel> myPageViewModelFactory(
    crossinline create: CreationExtras.(AppContainer) -> VM,
): ViewModelProvider.Factory = viewModelFactory {
    initializer { create((this[APPLICATION_KEY] as WalkLogApplication).container) }
}

/** 화면에 그릴 로그 한 개. 데이터 모델에서 카드에 쓰는 값만 뽑는다. */
@Immutable
data class LogItem(
    val id: String,
    val authorId: String,
    val title: String,
    val startedAt: Long,
    val minutes: Int,
    val coverUrl: String?,
    val routeSegments: List<List<GeoPoint>>,
    val isPrivate: Boolean,
    val distanceText: String,
    val likeCount: Int,
    val isMine: Boolean,
    val place: String = "",
    val photoUrls: List<String> = emptyList(),
    val saveCount: Int = 0,
)

internal fun WalkLog.toLogItem(currentUid: String?) = LogItem(
    id = id,
    authorId = authorId,
    title = title,
    startedAt = startedAt,
    minutes = minutes,
    coverUrl = photos.firstOrNull()?.url,
    routeSegments = route.toGeoSegments(),
    isPrivate = visibility == Visibility.PRIVATE,
    distanceText = formatDistanceKm(distanceKm),
    likeCount = likeCount.coerceAtLeast(0),
    isMine = isMyLog(authorId, currentUid),
    place = place,
    photoUrls = photos.map { it.url },
    saveCount = saveCount,
)

/** 실패 종류마다 화면 문구. 모르는 실패는 일반 오류 문구 하나로 보여 준다. */
@StringRes
internal fun Throwable.toMessageRes(): Int = when (this) {
    is NetworkException -> R.string.error_network
    is PermissionDeniedException -> R.string.error_permission
    is NotFoundException -> R.string.error_not_found
    is TooManyRequestsException -> R.string.error_too_many
    is HandleTakenException -> R.string.error_handle_taken
    is InvalidHandleException -> R.string.error_handle_invalid
    is PhotoUnreadableException -> R.string.error_photo_unreadable
    is PhotoUploadException -> R.string.error_photo_upload
    else -> R.string.error_unknown
}

/** 프로필 머리 색. 글자 색은 판이 밝으면 먹색, 어두우면 흰색. */
internal fun HeaderColor.plate(colors: WalkLogColors): Color = when (this) {
    HeaderColor.TOMATO -> colors.tomato
    HeaderColor.COBALT -> colors.cobalt
    HeaderColor.LEMON -> colors.lemon
    HeaderColor.MINT -> colors.mint
    HeaderColor.INK -> colors.ink
}

internal fun HeaderColor.onPlate(colors: WalkLogColors): Color = when (this) {
    HeaderColor.COBALT -> colors.onDark
    HeaderColor.INK -> colors.background
    else -> colors.ink
}

@StringRes
internal fun HeaderColor.labelRes(): Int = when (this) {
    HeaderColor.TOMATO -> R.string.color_tomato
    HeaderColor.COBALT -> R.string.color_cobalt
    HeaderColor.LEMON -> R.string.color_lemon
    HeaderColor.MINT -> R.string.color_mint
    HeaderColor.INK -> R.string.color_ink
}

@Composable
internal fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = WalkLogTheme.colors.ink, trackColor = WalkLogTheme.colors.hairline)
    }
}

/** 빈 목록 · 로그인 안 함 · 오류처럼 가운데에 문구를 띄우는 화면. */
@Composable
internal fun MessageState(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    actionStyle: PillStyle = PillStyle.INK,
    actionTrailingIcon: ImageVector? = WalkLogIcons.ChevronRight,
    actionModifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.s32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = WalkLogTheme.typography.subhead, color = WalkLogTheme.colors.ink, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(spacing.s6))
            Text(text = body, style = WalkLogTheme.typography.label, color = WalkLogTheme.colors.inkTertiary, textAlign = TextAlign.Center)
        }
        if (actionLabel != null) {
            Spacer(Modifier.height(spacing.s20))
            PillButton(
                text = actionLabel,
                onClick = onAction,
                modifier = actionModifier,
                size = PillSize.SMALL,
                style = actionStyle,
                trailingIcon = actionTrailingIcon,
                // 빈 화면 알약 뒤 화살표는 작게 붙이고 끝 여백을 줄인다 (프로토타입 .h-empty-cta)
                iconSize = WalkLogTheme.sizes.iconTiny,
                iconGap = spacing.s2,
                endPadding = if (actionTrailingIcon != null) spacing.s12 else null,
            )
        }
    }
}

@Composable
internal fun SignedOutState(onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    MessageState(
        title = stringResource(R.string.signed_out_title),
        body = stringResource(R.string.signed_out_body),
        actionLabel = stringResource(R.string.signed_out_action),
        onAction = onSignIn,
        modifier = modifier,
    )
}

@Composable
internal fun ErrorState(@StringRes messageRes: Int, modifier: Modifier = Modifier) {
    MessageState(title = stringResource(messageRes), body = stringResource(R.string.error_retry_hint), modifier = modifier)
}

/** 내 로그 · 보관함 머리: 뒤로 버튼, 큰 제목, 개수. */
@Composable
internal fun ListHeader(title: String, count: Int?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = WalkLogTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = spacing.s8, end = spacing.gutter, top = spacing.s16, bottom = spacing.s20),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s4),
    ) {
        BackButton(onBack)
        Text(text = title, style = WalkLogTheme.typography.display, color = WalkLogTheme.colors.ink)
        if (count != null && count > 0) {
            Text(
                text = count.toString(),
                style = WalkLogTheme.typography.numberStat,
                color = WalkLogTheme.colors.ink,
                modifier = Modifier.padding(start = spacing.s6),
            )
        }
    }
}

@Composable
internal fun BackButton(onBack: () -> Unit, tint: Color = WalkLogTheme.colors.ink) {
    val sizes = WalkLogTheme.sizes
    Box(
        modifier = Modifier
            .size(sizes.iconButton)
            .clip(WalkLogTheme.shapes.pill)
            .clickable(role = Role.Button, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            WalkLogIcons.ChevronLeft,
            contentDescription = stringResource(R.string.action_back),
            tint = tint,
            modifier = Modifier.size(sizes.icon),
        )
    }
}

/** 떠 있는 냅바에 마지막 줄이 가리지 않게 목록 아래에 비워 둘 높이. */
@Composable
internal fun navBarClearance(): Dp {
    val sizes = WalkLogTheme.sizes
    return WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        sizes.navBarItemHeight + sizes.navBarPadding * 2 + sizes.navBarBottom + WalkLogTheme.spacing.s24
}

@Composable
internal fun MyPageSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier = modifier.padding(horizontal = WalkLogTheme.spacing.gutter)) { data ->
        Snackbar(
            snackbarData = data,
            shape = WalkLogTheme.shapes.card,
            containerColor = WalkLogTheme.colors.ink,
            contentColor = WalkLogTheme.colors.background,
        )
    }
}
