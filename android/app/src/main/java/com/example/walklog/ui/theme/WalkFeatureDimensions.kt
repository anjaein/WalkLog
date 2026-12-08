package com.example.walklog.ui.theme

import androidx.compose.ui.unit.dp

internal object WalkMapDimensions {
    val sheetHandleWidth = 36.dp
    val overlayTopInset = 42.dp
    val expandedSheetSpace = 260.dp
    val collapsedSheetSpace = 126.dp
    val expandedRouteInset = 80.dp
    val collapsedRouteInset = 34.dp
    // 따라 걷는 중. 프로토타입 screens-map.css ④ · .mp-thumb · .mp-dot-s · .mp-dot-e · .mp-here 값
    val followPhotoPin = 36.dp
    val followPhotoPinBorder = 2.5.dp
    val followEndpoint = 16.dp
    val followStartRing = 3.dp
    // 현재 위치는 프로토타입(점 20 · 후광 44)보다 줄였다. 지도에서 건물을 가려서(12/08 재인님 피드백). 점 10 + 테두리 2 = 지름 14
    val followHere = 10.dp
    val followHereBorder = 2.dp
    val followHereHalo = 28.dp
    const val followHereHaloAlpha = .14f
    // --shadow-marker: 0 3px 10px. 안드로이드 그림자 반지름은 CSS 흐림 값보다 작게 줘야 같은 번짐이 된다
    val markerShadowRadius = 8.dp
    val markerShadowY = 3.dp
    const val markerShadowAlpha = .2f
    const val followArrivePulse = 1.6f
    val followNextPhoto = 28.dp
    val followNextGap = 10.dp
    val followSliderPadding = 28.dp
    const val followCardAspect = 362f / 200f
    val followCaptionTop = 28.dp
    val followCaptionHorizontal = 18.dp
    val followCaptionBottom = 14.dp
    const val followCaptionScrimAlpha = .5f
    const val followPassedAlpha = .5f
    val pinCardWidth = 144.dp
    val pinCardPhotoHeight = 82.dp
    val courseCardWidth = 300.dp
    // 지도 탭 첫 화면(코스 다이얼). 프로토타입 screens-map.css .mp-card 값
    val dialHeaderTop = 14.dp
    val dialCourseMinHeight = 180.dp
    val dialHeight = 106.dp
    // 원들은 반지름 300 원 위에 15도 간격으로 놓이고, 고른 원의 중심이 다이얼 위에서 40 아래에 온다
    val dialRadius = 300.dp
    val dialCenterTop = 40.dp
    val dialItemSize = 64.dp
    val dialNeighborSize = 48.dp
    val dialOuterSize = 36.dp
    val dialRing = 1.5.dp
    val dialRouteWidth = 1.5.dp
    val dialTickWidth = 1.5.dp
    val dialCourseStartDot = 14.dp
    val dialCourseStartRing = 2.5.dp
    val dialCourseEndDot = 16.dp
    val dialCoursePhotoDot = 10.dp
    const val dialStepDegrees = 15f
    const val dialArcLimitDegrees = 52f
    // 큰 코스 칸은 가로가 세로의 1.05배를 넘지 않고, 선은 안쪽 4% 여백 안에 그린다
    const val dialCourseMaxAspect = 1.05f
    const val dialCoursePadding = .04f
    // 큰 코스 칸을 칸 너비의 이 비율만큼 끌면 한 코스 넘어간다. 375 폭 화면에서 다이얼 한 칸(300 × sin 15° ≈ 78)과 비슷하게 맞췄다
    const val dialCourseStepFraction = .23f
    val toggleItemWidth = 48.dp
    val toggleItemHeight = 40.dp
    val photoPinSize = 40.dp
    val selectedPinRadius = 28.dp
    val routeWidth = 6.dp
    val miniatureRouteWidth = 2.dp
    val startPointRadius = 5.dp
    val endPointRadius = 6.dp
    val pinCountRadius = 9.dp

    // Original Figma map illustration coordinates.
    const val previewFrameWidth = 402f
    const val previewArtworkLeft = -184
    const val mapArtworkTop = -111
    const val followArtworkTop = -61
    const val recordArtworkTop = -250
}

internal object WalkRecordDimensions {
    val timeSheetSpace = 370.dp
    const val timeSheetFraction = .57f
    val selectedTimeHeight = 44.dp
    val timeOptionHeight = 32.dp
    val tabRowHeight = 56.dp
    val routePreviewHeight = 160.dp
    val headerHeight = 64.dp
    val stageMarkSpacing = 3.dp
    val stageMarkWidth = 14.dp
    val tabUnderlineWidth = 34.dp
    val photoTileWidth = 96.dp
    val photoTileHeight = 128.dp
    val addPhotoIconSize = 22.dp
    val selectedPhotoBorder = 3.dp
    val removePhotoIconSize = 12.dp
    val visibilityHeight = 52.dp
    val visibilityIconSize = 18.dp
    val titleFieldHeight = 52.dp
    val descriptionFieldHeight = 120.dp
}

// 홈 오늘 위젯 · 따라 걷는 중 (피그마 476:1643, 코스 진행 그림 478:1242)
internal object HomeFollowDimensions {
    val chipEndPadding = 10.dp
    val chipVerticalPadding = 5.dp
    val handleTop = 2.dp
    val bottomPadding = 22.dp
    val remainingGap = 3.dp
    val artWidth = 120.dp
    val artHeight = 104.dp
    val artEndPadding = 14.dp
    // 그림 안쪽 여백. 끝 네모(10)가 잘리지 않게 반 크기만큼 들인다
    val artInset = 5.dp
    val walkedStroke = 5.dp
    val aheadStroke = 3.dp
    val aheadDash = 1.dp
    val aheadGap = 8.dp
    val startRadius = 3.75.dp
    val startRing = 2.5.dp
    val endSize = 10.dp
    val endCorner = 2.dp
    val hereRadius = 5.dp
    val hereRing = 3.dp
    val hereHaloRadius = 13.dp
    const val aheadAlpha = 0.7f
    const val hereHaloAlpha = 0.25f
}
