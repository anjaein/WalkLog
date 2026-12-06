package com.example.walklog.ui.theme

import androidx.compose.ui.unit.dp

internal object WalkMapDimensions {
    val sheetHandleWidth = 36.dp
    val overlayTopInset = 42.dp
    val expandedSheetSpace = 260.dp
    val collapsedSheetSpace = 126.dp
    val expandedRouteInset = 80.dp
    val collapsedRouteInset = 34.dp
    val followExpandedSheetSpace = 460.dp
    val followCollapsedSheetSpace = 164.dp
    val followRouteInset = 64.dp
    val followPhotoThumbnail = 32.dp
    val followPhotoHeight = 230.dp
    const val followPhotoResolution = 1080
    const val followSheetMaxFraction = .78f
    const val maximumMapZoom = 8f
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
    const val timeSheetMaxFraction = .86f
    val recordingSheetSpace = 164.dp
    val dismissDrag = 48.dp
    val hourRowHeight = 36.dp
    val courseMapHeight = 434.dp
    val minMapHeight = 200.dp
    val coursePanelHeight = 288.dp
    val photoPanelHeight = 224.dp
    val editorFooterHeight = 100.dp
    val timelineHeight = 112.dp
    val timelinePhoto = 28.dp
    val photoGridGap = 4.dp
    val completionRouteHeight = 360.dp
    val addressResultsHeight = 200.dp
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
