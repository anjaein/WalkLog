package com.example.walklog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// 온보딩 ③~⑦ (피그마 791:5193 · 792:5107 · 792:5161 · 793:5145 · 793:5211)
internal object OnboardingDimensions {
    val stepBarHeight = 4.dp
    val panelShape = RoundedCornerShape(32.dp)
    val checkIcon = 16.dp
    val cameraRing = 3.dp

    // 인화 사진: 큰 것(④ 위치), 작은 것(⑥ 사진 권한 카드)
    val printLargeWidth = 132.dp
    val printLargeHeight = 164.dp
    val printLargePhotoHeight = 130.dp
    val printSmallWidth = 56.dp
    val printSmallHeight = 70.dp
    val printSmallPhotoHeight = 55.dp
    val printSmallPadding = 3.dp

    // 산책 도장: 이중 테두리 원 · 둥근 사각형
    val stampCircle = 92.dp
    val stampRectWidth = 108.dp
    val stampRectHeight = 72.dp
    val stampBorder = 2.5.dp
    val stampRectShape = RoundedCornerShape(10.dp)
    val stampRectInnerShape = RoundedCornerShape(6.dp)

    // ⑤ 설정 화면 예시 카드
    val settingCardWidth = 256.dp
    val settingCardStroke = 1.5.dp
    val radio = 18.dp
    val radioDot = 8.dp

    // ⑥ 권한 카드
    val permissionCardHeight = 196.dp
    val permissionTile = 68.dp
    val permissionTileIcon = 36.dp

    // ⑦ 첫 코스 빈 카드
    val firstCourseWidth = 220.dp
    val firstCourseHeight = 156.dp
    val firstCourseArtWidth = 120.dp
    val firstCourseArtHeight = 34.dp
}
