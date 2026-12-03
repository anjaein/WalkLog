package com.example.walklog.feature.discover.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.example.walklog.R
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.theme.WalkLogTheme

// 피그마 사진 칸 177×96 (656:2644)
private const val GRID_CELL_ASPECT = 177f / 96f
private const val GRID_COLUMNS = 2

/** 사진 위로 올라오는 흰 시트의 내용: 작성자 · 글 · 작은 코스 지도 · 기록 숫자 · 사진 칸 · 공개 범위와 반응. */
@Composable
internal fun LogDetailSheet(
    detail: LogDetailUi,
    onAuthorClick: () -> Unit,
    onPhotoClick: (Int) -> Unit,
    onViewOnMap: () -> Unit,
    bottomSpace: Dp,
    modifier: Modifier = Modifier,
    showAuthor: Boolean = true,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val motion = WalkLogTheme.motion
    Column(
        modifier = modifier
            .clip(WalkLogTheme.shapes.sheetLarge)
            .background(colors.surface)
            .padding(horizontal = spacing.gutter),
    ) {
        SheetHandle(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = spacing.s8),
        )
        Spacer(Modifier.height(spacing.s16))
        if (detail.authorHandle != null) {
            // 처음에는 작성자를 사진 위 큰 제목에서만 보여 주고, 시트를 움직이기 시작하면 시트에도 눌러서 프로필로 가는 작성자 줄이 생긴다
            AnimatedVisibility(
                visible = showAuthor,
                enter = expandVertically(tween(motion.duration, easing = motion.easeOut)) +
                    fadeIn(tween(motion.duration, easing = motion.easeOut)),
                exit = shrinkVertically(tween(motion.durationFast, easing = motion.easeOut)) +
                    fadeOut(tween(motion.durationFast, easing = motion.easeOut)),
            ) {
                Column {
                    AuthorChip(
                        handle = detail.authorHandle,
                        photoUrl = detail.authorPhotoUrl,
                        avatarSize = WalkLogTheme.sizes.logSheetAuthorAvatar,
                        color = colors.ink,
                        onClick = onAuthorClick,
                    )
                    Spacer(Modifier.height(spacing.s12))
                }
            }
        }
        if (detail.text.isNotBlank()) {
            Text(text = detail.text, style = WalkLogTheme.typography.body, color = colors.ink)
            Spacer(Modifier.height(spacing.s20))
        }
        LogCourseCard(
            course = detail.course,
            routeColor = if (detail.isMine) colors.ink else colors.othersLog,
            onViewOnMap = onViewOnMap,
        )
        Spacer(Modifier.height(spacing.s16))
        StatsRow(minutes = detail.minutes, distanceText = detail.distanceText, photoCount = detail.photos.size)
        if (detail.photos.isNotEmpty()) {
            Spacer(Modifier.height(spacing.s16))
            PhotoGrid(
                photos = detail.photos,
                onPhotoClick = onPhotoClick,
            )
        }
        Spacer(Modifier.height(spacing.s16))
        ReactionsRow(detail)
        Spacer(Modifier.height(bottomSpace))
    }
}

@Composable
internal fun SheetHandle(modifier: Modifier = Modifier) {
    val sizes = WalkLogTheme.sizes
    Box(
        modifier = modifier
            .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
            .clip(WalkLogTheme.shapes.pill)
            .background(WalkLogTheme.colors.hairline),
    )
}

/** 동그란 프로필 사진 + @아이디. 사진이 없으면 옅은 원만 그린다. */
@Composable
internal fun AuthorChip(
    handle: String,
    photoUrl: String?,
    avatarSize: Dp,
    color: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    Row(
        modifier = if (onClick != null) modifier.clickable(role = Role.Button, onClick = onClick) else modifier,
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(WalkLogTheme.shapes.pill)
                .background(colors.hairline),
        ) {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Text(
            text = handle,
            style = WalkLogTheme.typography.labelBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "47 분 · 2.8 km · 사진 9". 숫자는 숫자 글꼴, 단위는 작은 글자로 글자 바닥선을 맞춘다. */
@Composable
private fun StatsRow(minutes: Int, distanceText: String, photoCount: Int) {
    val colors = WalkLogTheme.colors
    val typography = WalkLogTheme.typography
    val separator = stringResource(R.string.log_detail_separator)
    Row(horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
        Text(minutes.toString(), style = typography.numberStat, color = colors.ink, modifier = Modifier.alignByBaseline())
        Text(stringResource(R.string.log_detail_minutes_unit), style = typography.label, color = colors.inkSecondary, modifier = Modifier.alignByBaseline())
        Text(separator, style = typography.label, color = colors.inkTertiary, modifier = Modifier.alignByBaseline())
        Text(distanceText, style = typography.numberStat, color = colors.ink, modifier = Modifier.alignByBaseline())
        Text(stringResource(R.string.log_detail_km_unit), style = typography.label, color = colors.inkSecondary, modifier = Modifier.alignByBaseline())
        Text(separator, style = typography.label, color = colors.inkTertiary, modifier = Modifier.alignByBaseline())
        Text(stringResource(R.string.log_detail_photos_label), style = typography.label, color = colors.inkSecondary, modifier = Modifier.alignByBaseline())
        Text(photoCount.toString(), style = typography.numberStat, color = colors.ink, modifier = Modifier.alignByBaseline())
    }
}

@Composable
private fun PhotoGrid(photos: List<LogPhoto>, onPhotoClick: (Int) -> Unit) {
    val spacing = WalkLogTheme.spacing
    val shown = photos.take(gridCellCount(photos.size))
    val extra = extraPhotoCount(photos.size)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        shown.chunked(GRID_COLUMNS).forEachIndexed { row, rowPhotos ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s8)) {
                rowPhotos.forEachIndexed { column, photo ->
                    val index = row * GRID_COLUMNS + column
                    PhotoCell(
                        url = photo.url,
                        index = index,
                        moreCount = if (index == shown.lastIndex) extra else 0,
                        onClick = { onPhotoClick(index) },
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(GRID_CELL_ASPECT),
                    )
                }
                repeat(GRID_COLUMNS - rowPhotos.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PhotoCell(url: String, index: Int, moreCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val label = if (moreCount > 0) {
        stringResource(R.string.log_detail_photo_more, moreCount)
    } else {
        stringResource(R.string.log_detail_photo, index + 1)
    }
    Box(
        modifier = modifier
            .clip(WalkLogTheme.shapes.photo)
            .background(colors.hairline)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        if (moreCount > 0) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.photoMoreOverlay),
            )
            Text(text = stringResource(R.string.log_detail_more_count, moreCount), style = WalkLogTheme.typography.numberBig, color = colors.onDark)
        }
    }
}

/** 내 로그: 공개 범위 + (공개면) 좋아요 · 저장 수. 남의 로그: 좋아요 · 저장 수만. */
@Composable
private fun ReactionsRow(detail: LogDetailUi) {
    val colors = WalkLogTheme.colors
    val separator = " ${stringResource(R.string.log_detail_separator)} "
    val likes = stringResource(R.string.log_detail_like_count, detail.likeCount)
    val saves = stringResource(R.string.log_detail_save_count, detail.saveCount)
    val isPrivate = detail.isMine && detail.visibility == Visibility.PRIVATE
    val text = when {
        !detail.isMine -> listOf(likes, saves)
        isPrivate -> listOf(stringResource(R.string.log_detail_visibility_private))
        else -> listOf(stringResource(R.string.log_detail_visibility_public), likes, saves)
    }.joinToString(separator)

    Row(
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (detail.isMine) {
            Icon(
                imageVector = if (isPrivate) WalkLogIcons.Lock else WalkLogIcons.Globe,
                contentDescription = null,
                tint = colors.inkTertiary,
                modifier = Modifier.size(WalkLogTheme.sizes.iconTiny),
            )
        }
        Text(text = text, style = WalkLogTheme.typography.label, color = colors.inkTertiary)
    }
}
