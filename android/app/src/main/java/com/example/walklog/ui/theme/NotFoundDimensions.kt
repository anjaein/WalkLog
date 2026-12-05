package com.example.walklog.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// 404 (프로토타입 js/screens/notfound.js · css .nf-, 피그마 664:3065 · 761:4718)
internal object NotFoundDimensions {
    // 피그마 '코스' 판의 크기. 꼭짓점 좌표가 이 단위로 적혀 있다
    const val artWidthUnits = 362f
    const val artHeightUnits = 359f
    val artMaxWidth = 362.dp
    val artBottomGap = 40.dp
    val actionsBottom = 34.dp

    val segmentThickness = 6.dp
    val dotStart = 14.dp
    val dotMiddle = 10.dp
    val dotEnd = 16.dp
    val dotRing = 2.5.dp

    // 떨어지기 직전 흔들림 폭, 옆으로 밀리는 최대 거리, 화면 밖으로 사라졌다고 보는 여유
    val wobble = 1.5.dp
    val drift = 40.dp
    val fallMargin = 40.dp

    // '404' 글자 크기는 화면 너비의 30%를 96~120 사이로 맞춘다
    val codeMinSize = 96.dp
    val codeMaxSize = 120.dp
    const val codeWidthFraction = 0.3f
    val codeSubGap = 8.dp

    val code = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.02).em,
    )
    val sub = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.24.em,
    )
}
