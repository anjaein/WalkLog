package com.example.walklog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.walklog.ui.theme.WalkLogTheme

/** 바텀시트 위쪽 손잡이. 로그 상세 · 지도 보기 · 따라 걷기 시트가 같이 쓴다 */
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
