package com.example.walklog.feature.mypage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.model.HeaderColor
import com.example.walklog.ui.components.CircleIconButton
import com.example.walklog.ui.components.CircleIconButtonStyle
import com.example.walklog.ui.components.NotFoundScreen
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillSize
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.RouteLine
import com.example.walklog.ui.components.WalkLogAvatar
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.components.walkStamp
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
    UserProfileScreen(uiState, snackbar, onBack, onOpenPost, viewModel::toggleSave, onEditProfile, onGoHome)
}

@Composable
fun UserProfileScreen(
    uiState: UserProfileUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onToggleSave: (String) -> Unit,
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
            is UserProfileUiState.Ready -> {
                val pockets = uiState.user.headerColor.pocketColors(colors)
                LazyColumn(contentPadding = PaddingValues(bottom = spacing.s32 + spacing.s8)) {
                    item { ProfileHead(uiState, onEditProfile.takeIf { uiState.isMe }) }
                    if (uiState.logsFailed) {
                        item { MessageState(title = stringResource(R.string.user_profile_logs_error)) }
                    } else if (uiState.logs.isEmpty()) {
                        item { MessageState(title = stringResource(R.string.user_profile_no_logs)) }
                    }
                    itemsIndexed(uiState.logs, key = { _, log -> log.id }) { index, log ->
                        LogPocket(
                            log = log,
                            color = pockets[index % pockets.size],
                            saved = if (uiState.isMe) null else log.id in uiState.savedIds,
                            onToggleSave = { onToggleSave(log.id) },
                            onClick = { onOpenPost(log.id) },
                            modifier = Modifier.padding(start = spacing.gutter, end = spacing.gutter, top = if (index == 0) spacing.s24 else spacing.s32),
                        )
                    }
                    item { Spacer(Modifier.navigationBarsPadding()) }
                }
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
private fun ProfileHead(state: UserProfileUiState.Ready, onEditProfile: (() -> Unit)?) {
    val user = state.user
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val onPlate = user.headerColor.onPlate(colors)
    val latest = state.logs.firstOrNull()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(WalkLogTheme.shapes.plate)
            .background(user.headerColor.plate(colors)),
    ) {
        PlateRoute(PlateRouteShape.STAIRS, onPlate, sizes.plateRouteStrokeBold, Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s32 + spacing.s20, bottom = spacing.s20),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(sizes.profileArchWidth, sizes.profileArchHeight)) {
                ArchPhoto(user.photoUrl, stringResource(R.string.profile_photo_of, user.name))
                if (latest != null) {
                    latest.coverUrl?.let { cover ->
                        PrintPhoto(
                            cover,
                            Modifier
                                .align(Alignment.TopStart)
                                .offset(x = -(spacing.s32 + spacing.s16 + spacing.s2), y = spacing.s32 * 2 + spacing.s8 + spacing.s4),
                        )
                    }
                    RouteSticker(
                        latest,
                        background = if (user.headerColor == HeaderColor.LEMON) colors.surface else colors.lemon,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = spacing.s32, y = spacing.s2),
                    )
                }
            }
            Text(
                user.name,
                style = WalkLogTheme.typography.display,
                color = onPlate,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = spacing.s20, bottom = spacing.s4),
            )
            Text(stringResource(R.string.handle_format, user.handle), style = WalkLogTheme.typography.label, color = onPlate)
            if (user.bio.isNotBlank()) {
                Text(
                    user.bio,
                    style = WalkLogTheme.typography.body,
                    color = onPlate,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = spacing.s12),
                )
            }
            FlowRow(
                modifier = Modifier.padding(top = spacing.s12 + spacing.s2),
                horizontalArrangement = Arrangement.spacedBy(spacing.s8, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.s8),
            ) {
                if (user.area.isNotBlank()) InfoChip(WalkLogIcons.Pin, user.area)
                state.walkTime?.let { InfoChip(WalkLogIcons.Moon, stringResource(it.labelRes)) }
                if (user.joinedAt > 0) InfoChip(WalkLogIcons.Calendar, joinedText(user.joinedAt))
            }
            if (state.logs.isNotEmpty()) {
                TogetherCard(state.followers, state.frequent, Modifier.padding(top = spacing.s16 + spacing.s2))
            }
            if (onEditProfile != null) {
                PillButton(
                    text = stringResource(R.string.screen_profile_edit),
                    onClick = onEditProfile,
                    size = PillSize.SMALL,
                    style = PillStyle.LINE,
                    modifier = Modifier.padding(top = spacing.s16),
                )
            }
        }
    }
}

/** 아치 사진 왼쪽에 비스듬히 붙인 인화 사진(가장 최근 로그 사진). */
@Composable
private fun PrintPhoto(url: String, modifier: Modifier = Modifier) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier
            .rotate(PRINT_ROTATION)
            .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.print)
            .background(WalkLogTheme.colors.surface, WalkLogTheme.shapes.print)
            .padding(start = spacing.s4, end = spacing.s4, top = spacing.s4, bottom = spacing.s12),
    ) {
        WalkLogPhoto(url, null, Modifier.size(WalkLogTheme.sizes.profilePrintWidth, WalkLogTheme.sizes.profilePrintHeight))
    }
}

/** 아치 사진 오른쪽 위 동그란 스티커. 가장 최근에 걸은 길 모양. */
@Composable
private fun RouteSticker(log: LogItem, background: Color, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Box(
        modifier
            .rotate(STICKER_ROTATION)
            .size(WalkLogTheme.sizes.profileSticker)
            .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.pill)
            .background(background, WalkLogTheme.shapes.pill)
            .border(WalkLogTheme.sizes.pocketPhotoBorder, colors.surface, WalkLogTheme.shapes.pill)
            .padding(horizontal = spacing.s8 + spacing.s2, vertical = spacing.s12),
    ) {
        RouteLine(segments = log.routeSegments, color = colors.ink, strokeWidth = WalkLogTheme.sizes.routeStroke, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    Row(
        modifier = Modifier
            .height(WalkLogTheme.sizes.infoChip)
            .background(colors.background, WalkLogTheme.shapes.pill)
            .padding(horizontal = spacing.s12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s6),
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(WalkLogTheme.sizes.iconChip))
        Text(text, style = WalkLogTheme.typography.label, color = colors.ink)
    }
}

/** 따라 걸은 사람 | 자주 걷는 길. 흰 카드 하나를 세로 선으로 나눈다. */
@Composable
private fun TogetherCard(followers: Followers, frequent: FrequentRoutes, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.togetherCard)
            .background(colors.surface, WalkLogTheme.shapes.widget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TogetherHalf(stringResource(R.string.user_profile_followers), Modifier.weight(1f)) {
            if (followers.count == 0) {
                Text(
                    stringResource(R.string.user_profile_followers_none),
                    style = WalkLogTheme.typography.labelBold,
                    color = colors.inkTertiary,
                )
            } else {
                AvatarStack(followers)
            }
        }
        Box(
            Modifier
                .width(sizes.hairline)
                .height(sizes.pillMedium)
                .background(colors.hairline),
        )
        TogetherHalf(stringResource(R.string.user_profile_routes), Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s6)) {
                frequent.routes.forEach { route ->
                    Box(
                        Modifier
                            .size(sizes.routeDot)
                            .background(colors.background, WalkLogTheme.shapes.pill)
                            .padding(horizontal = WalkLogTheme.spacing.s6, vertical = WalkLogTheme.spacing.s8),
                    ) {
                        RouteLine(segments = route, color = colors.cobalt, strokeWidth = sizes.routeStroke, modifier = Modifier.fillMaxSize())
                    }
                }
                if (frequent.more > 0) MoreBadge(frequent.more)
            }
        }
    }
}

@Composable
private fun TogetherHalf(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8, Alignment.CenterVertically),
    ) {
        Box(Modifier.heightIn(min = WalkLogTheme.sizes.stackAvatar), contentAlignment = Alignment.Center) { content() }
        Text(label, style = WalkLogTheme.typography.caption, color = WalkLogTheme.colors.inkSecondary)
    }
}

@Composable
private fun AvatarStack(followers: Followers) {
    val colors = WalkLogTheme.colors
    val sizes = WalkLogTheme.sizes
    val overlap = WalkLogTheme.spacing.s8 + WalkLogTheme.spacing.s2
    Row {
        followers.photoUrls.take(STACK_LIMIT).forEachIndexed { i, url ->
            WalkLogAvatar(
                url,
                contentDescription = null,
                size = sizes.stackAvatar,
                modifier = Modifier
                    .offset(x = -overlap * i)
                    .border(WalkLogTheme.spacing.s2, colors.surface, WalkLogTheme.shapes.pill),
            )
        }
        val shown = followers.photoUrls.size.coerceAtMost(STACK_LIMIT)
        if (followers.count > shown) {
            MoreBadge(followers.count - shown, Modifier.offset(x = -overlap * shown))
        }
    }
}

@Composable
private fun MoreBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(WalkLogTheme.sizes.stackAvatar)
            .widthIn(min = WalkLogTheme.sizes.stackAvatar + WalkLogTheme.spacing.s4)
            .background(WalkLogTheme.colors.hairline, WalkLogTheme.shapes.pill)
            .padding(horizontal = WalkLogTheme.spacing.s6),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.user_profile_more, count), style = WalkLogTheme.typography.dotStamp, color = WalkLogTheme.colors.ink)
    }
}

/**
 * 로그 한 개를 주머니처럼 그린다. 사진 네 장이 위로 비죽 나와 있고, 앞판에 걸은 길과 보관 버튼이 있다.
 * 사진이 네 장보다 적으면 있는 사진을 돌려 채운다.
 */
@Composable
private fun LogPocket(
    log: LogItem,
    color: Color,
    saved: Boolean?,
    onToggleSave: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.pressScale else 1f,
        animationSpec = tween(motion.durationFast, easing = motion.easeOut),
        label = "pocketPressScale",
    )
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(POCKET_ASPECT)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(WalkLogTheme.shapes.widget)
                .background(color)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        ) {
            val photoWidth = maxWidth * POCKET_PHOTO_WIDTH
            POCKET_PHOTOS.forEachIndexed { i, slot ->
                PocketPhoto(
                    url = log.photoUrls.getOrNull(i % log.photoUrls.size.coerceAtLeast(1)),
                    width = photoWidth,
                    modifier = Modifier
                        .offset(x = maxWidth * slot.left, y = maxHeight * slot.top)
                        .rotate(slot.rotation),
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(POCKET_FRONT_HEIGHT)
                    .shadow(WalkLogTheme.elevation.marker, WalkLogTheme.shapes.sheet)
                    .background(color, WalkLogTheme.shapes.sheet),
            ) {
                RouteLine(
                    segments = log.routeSegments,
                    color = colors.ink,
                    strokeWidth = sizes.routeStrokeBold - sizes.hairline,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = spacing.s20 + spacing.s2, end = sizes.iconButton + spacing.s32 + spacing.s20)
                        .fillMaxWidth()
                        .fillMaxHeight(POCKET_ROUTE_HEIGHT),
                )
                if (saved != null) {
                    PocketSaveButton(saved, onToggleSave, Modifier.align(Alignment.CenterEnd).padding(end = spacing.s16))
                }
            }
        }
        Text(
            log.title,
            style = WalkLogTheme.typography.title,
            color = colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = spacing.s16, bottom = spacing.s6),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
            Text(walkStamp(log.startedAt), style = WalkLogTheme.typography.dotStamp, color = colors.inkSecondary)
            Box(Modifier.size(sizes.dotSmall).background(colors.inkTertiary, WalkLogTheme.shapes.pill))
            CountText(stringResource(R.string.user_profile_photos), log.photoUrls.size)
        }
        CountText(stringResource(R.string.user_profile_saves), log.saveCount, Modifier.padding(top = spacing.s6))
    }
}

@Composable
private fun PocketPhoto(url: String?, width: Dp, modifier: Modifier = Modifier) {
    val shape = WalkLogTheme.shapes.pocketPhoto
    Box(
        modifier
            .width(width)
            .aspectRatio(POCKET_PHOTO_ASPECT)
            .background(WalkLogTheme.colors.surface, shape)
            .padding(WalkLogTheme.sizes.pocketPhotoBorder)
            .clip(shape),
    ) {
        if (url == null) {
            Box(Modifier.fillMaxSize().background(WalkLogTheme.colors.hairline))
        } else {
            WalkLogPhoto(url, null, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PocketSaveButton(saved: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    Box(
        modifier
            .size(WalkLogTheme.sizes.iconButton)
            .clip(WalkLogTheme.shapes.pill)
            .background(colors.surface)
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (saved) WalkLogIcons.BookmarkFill else WalkLogIcons.Bookmark,
            contentDescription = stringResource(if (saved) R.string.archive_remove else R.string.archive_add),
            tint = colors.ink,
            modifier = Modifier.size(WalkLogTheme.sizes.iconSmall),
        )
    }
}

@Composable
private fun CountText(label: String, count: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
        Text(label, style = WalkLogTheme.typography.caption, color = WalkLogTheme.colors.inkSecondary)
        Text(count.toString(), style = WalkLogTheme.typography.dotStamp, color = WalkLogTheme.colors.ink)
    }
}

@Composable
private fun joinedText(epochMillis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return stringResource(R.string.user_profile_joined, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1)
}

/** 주머니에 꽂힌 사진 한 장의 자리. 왼쪽 · 위는 주머니 크기에 대한 비율, 기울기는 도. */
private data class PocketSlot(val left: Float, val top: Float, val rotation: Float)

// 프로토타입 .us-photo 자리와 기울기
private val POCKET_PHOTOS = listOf(
    PocketSlot(0.055f, 0.07f, -7f),
    PocketSlot(0.25f, 0.085f, 4f),
    PocketSlot(0.50f, 0.10f, -5f),
    PocketSlot(0.685f, 0.07f, 7f),
)

// 프로토타입 주머니 362 × 184, 사진 96 × 112(주머니 폭의 26.5%), 앞판은 아래 절반
private const val POCKET_ASPECT = 362f / 184f
private const val POCKET_PHOTO_WIDTH = 0.265f
private const val POCKET_PHOTO_ASPECT = 96f / 112f
private const val POCKET_FRONT_HEIGHT = 0.5f
private const val POCKET_ROUTE_HEIGHT = 0.48f
private const val PRINT_ROTATION = -12f
private const val STICKER_ROTATION = 8f
private const val STACK_LIMIT = 3

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun UserProfileScreenPreview() {
    WalkLogTheme {
        val logs = PreviewLogs.map { it.copy(isPrivate = false, place = "망원", saveCount = 17) }
        UserProfileScreen(
            UserProfileUiState.Ready(
                PreviewMe.copy(uid = "cat", name = "망원 고양이", handle = "mangwon_cat", headerColor = HeaderColor.COBALT),
                logs,
                savedIds = setOf(PreviewLogs.first().id),
                isMe = false,
                walkTime = WalkTime.EVENING,
                frequent = frequentRoutes(logs),
            ),
            remember { SnackbarHostState() }, {}, {}, {}, {}, {},
        )
    }
}
