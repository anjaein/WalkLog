package com.example.walklog.feature.discover.detail

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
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
    authorRevealScroll: () -> Float,
    authorActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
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
            // 처음에는 작성자를 사진 위 큰 제목에서만 보여 주고, 시트를 올리는 만큼 손잡이와 글 사이가 벌어지며 시트의 작성자 줄이 위에서부터 드러난다.
            // 스크롤 값은 layout 단계에서만 읽어 매 프레임 다시 구성하지 않는다. 내용은 아래(글 쪽)에 붙여 두고 위를 잘라 낸다
            Column(
                modifier = Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                        val visible = constraints.constrainHeight(sheetAuthorVisibleHeight(authorRevealScroll(), placeable.height))
                        layout(placeable.width, visible) { placeable.place(0, visible - placeable.height) }
                    },
            ) {
                AuthorChip(
                    handle = detail.authorHandle,
                    photoUrl = detail.authorPhotoUrl,
                    avatarSize = WalkLogTheme.sizes.logSheetAuthorAvatar,
                    color = colors.ink,
                    onClick = if (authorActive) onAuthorClick else null,
                    // 덜 드러났을 때는 잘린 줄이 눌리거나 읽히지 않게 막는다
                    modifier = if (authorActive) Modifier else Modifier.clearAndSetSemantics {},
                )
                Spacer(Modifier.height(spacing.s12))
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
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = WalkLogTheme.colors
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Row(
        modifier = modifier.then(clickModifier),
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
    val likes = pluralStringResource(R.plurals.log_detail_like_count, detail.likeCount, detail.likeCount)
    val saves = pluralStringResource(R.plurals.log_detail_save_count, detail.saveCount, detail.saveCount)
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
