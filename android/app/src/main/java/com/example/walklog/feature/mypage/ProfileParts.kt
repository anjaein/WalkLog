package com.example.walklog.feature.mypage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.WalkLogTheme

/** 프로필 사진을 위가 둥근 아치(문) 모양 흰 틀에 넣는다. 사진이 없으면 사람 아이콘. */
@Composable
internal fun ArchPhoto(
    photoUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    width: Dp = WalkLogTheme.sizes.profileArchWidth,
    height: Dp = WalkLogTheme.sizes.profileArchHeight,
) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    Box(
        modifier = modifier
            .size(width, height)
            .background(colors.surface, shapes.arch)
            .padding(WalkLogTheme.spacing.s4)
            .clip(shapes.archInner),
        contentAlignment = Alignment.Center,
    ) {
        if (photoUrl == null) {
            Box(Modifier.fillMaxSize().background(colors.hairline), contentAlignment = Alignment.Center) {
                Icon(
                    WalkLogIcons.User,
                    contentDescription = contentDescription,
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(WalkLogTheme.sizes.avatar),
                )
            }
        } else {
            WalkLogPhoto(photoUrl, contentDescription, Modifier.fillMaxSize())
        }
    }
}
