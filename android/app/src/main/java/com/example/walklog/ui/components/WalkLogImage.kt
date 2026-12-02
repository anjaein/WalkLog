package com.example.walklog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.example.walklog.ui.theme.WalkLogTheme

/**
 * 인터넷 주소의 사진을 꽉 채워(잘라서) 보여 준다. 불러오는 동안 · 실패하면 옅은 판만 보인다.
 * 장식용 사진이면 contentDescription 은 null.
 */
@Composable
fun WalkLogPhoto(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.background(WalkLogTheme.colors.hairline)) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 동그란 프로필 사진. 사진이 없으면 사람 모양 아이콘을 보여 준다. */
@Composable
fun WalkLogAvatar(
    photoUrl: String?,
    contentDescription: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = WalkLogTheme.shapes.pill
    if (photoUrl == null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(WalkLogTheme.colors.hairline),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = WalkLogIcons.User,
                contentDescription = contentDescription,
                tint = WalkLogTheme.colors.inkTertiary,
                modifier = Modifier.size(size / 2),
            )
        }
    } else {
        WalkLogPhoto(
            url = photoUrl,
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(shape),
        )
    }
}
