package com.example.walklog.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 이름의 숫자가 dp 값이다 (프로토타입 --space-2 ~ --space-32).
@Immutable
data class WalkLogSpacing(
    val s2: Dp = 2.dp,
    val s4: Dp = 4.dp,
    val s6: Dp = 6.dp,
    val s8: Dp = 8.dp,
    val s12: Dp = 12.dp,
    val s16: Dp = 16.dp,
    val s20: Dp = 20.dp,
    val s24: Dp = 24.dp,
    val s32: Dp = 32.dp,
    // 화면 좌우 기본 여백
    val gutter: Dp = 20.dp,
)

// 공통 컴포넌트의 정해진 크기. 화면 코드에서 dp를 직접 쓰지 않도록 여기에 모은다.
@Immutable
data class WalkLogSizes(
    val pillLarge: Dp = 56.dp,
    val pillMedium: Dp = 48.dp,
    val pillSmall: Dp = 40.dp,
    val iconButton: Dp = 48.dp,
    val icon: Dp = 24.dp,
    val iconSmall: Dp = 20.dp,
    val chip: Dp = 36.dp,
    val chipLarge: Dp = 40.dp,
    val chipPadding: Dp = 14.dp,
    val navBarPadding: Dp = 6.dp,
    val navBarItemGap: Dp = 4.dp,
    val navBarItemWidth: Dp = 64.dp,
    val navBarItemHeight: Dp = 48.dp,
    // 냅바 아래쪽 띄움. 화면 아래 여백 = navBarItemHeight + navBarPadding * 2 + navBarBottom
    val navBarBottom: Dp = 20.dp,
    // 따라 걷는 동안 냅바 지도 아이콘 오른쪽 위에 붙는 점
    val navDot: Dp = 8.dp,
    val navDotRing: Dp = 2.dp,
    val navDotOffset: Dp = 11.dp,
    val hairline: Dp = 1.dp,
    val sheetHandleWidth: Dp = 40.dp,
    val sheetHandleHeight: Dp = 4.dp,
    // 마이페이지 (홈 · 내 로그 · 보관함 · 설정 · 프로필)
    val avatarSmall: Dp = 20.dp,
    val avatarMedium: Dp = 40.dp,
    val avatar: Dp = 48.dp,
    val avatarLarge: Dp = 52.dp,
    val badge: Dp = 32.dp,
    val saveButton: Dp = 34.dp,
    val routeMarkWidth: Dp = 56.dp,
    val routeMarkHeight: Dp = 34.dp,
    val routeStroke: Dp = 2.dp,
    val routeStrokeBold: Dp = 4.dp,
    val todayWidgetHeight: Dp = 176.dp,
    val deckStep: Dp = 24.dp,
    // 홈 카드 더미 (프로토타입 screens-home.css · home.js mountDeck)
    // 다음에 들어올 카드가 투명하게 기다리는 높이 (data-slot 3)
    val deckIncomingRise: Dp = 58.dp,
    // 가로로 이만큼 넘게 움직여야 카드 끌기로 본다
    val deckDragSlop: Dp = 6.dp,
    // 놓을 때 이만큼 넘게 밀었거나, 누른 순간부터 평균 속도가 초당 이만큼(0.6px/ms)을 넘으면 넘긴다
    val deckSwipeDistance: Dp = 90.dp,
    val deckFlingVelocity: Dp = 600.dp,
    // 빈 카드 더미 크림 칸의 점선 굵기
    val deckEmptyDash: Dp = 1.5.dp,
    val dot: Dp = 6.dp,
    val dotSmall: Dp = 4.dp,
    val listRow: Dp = 56.dp,
    val input: Dp = 56.dp,
    val swatch: Dp = 36.dp,
    val swatchRing: Dp = 46.dp,
    val profileArchWidth: Dp = 120.dp,
    val profileArchHeight: Dp = 156.dp,
    val printWidth: Dp = 56.dp,
    val printHeight: Dp = 45.dp,
    // 프로필 머리 판 뒤에 깔리는 길 모양 선 굵기 (프로토타입 st-plate-course)
    val plateRouteStroke: Dp = 14.dp,
    val plateRouteStrokeBold: Dp = 16.dp,
    // 남의 프로필 (머리 판 스티커 · 인화 사진, 함께 걷기 카드, 로그 주머니)
    val iconChip: Dp = 14.dp,
    val infoChip: Dp = 32.dp,
    val profileSticker: Dp = 52.dp,
    val profilePrintWidth: Dp = 44.dp,
    val profilePrintHeight: Dp = 46.dp,
    val togetherCard: Dp = 96.dp,
    val stackAvatar: Dp = 32.dp,
    val routeDot: Dp = 32.dp,
    val pocketPhotoBorder: Dp = 3.dp,
    // 로그 카드 오른쪽 아래 좋아요 하트 (프로토타입 .ex-card-likes 14px)
    val cardLikeIcon: Dp = 14.dp,
    // 빈 화면 위에 그리는 작은 코스 그림의 너비 (프로토타입 .ex-empty-art)
    val emptyArtWidth: Dp = 180.dp,
    // 오른쪽에서 나오는 사이드바 (로그 메뉴)
    val sideSheetWidth: Dp = 260.dp,
    val menuRowHeight: Dp = 56.dp,
    val iconXSmall: Dp = 18.dp,
    val radio: Dp = 22.dp,
    val radioStroke: Dp = 2.dp,
    val radioDot: Dp = 10.dp,
    // 가운데 확인창 (WalkLogConfirmDialog)
    val dialogWidth: Dp = 326.dp,
    val dialogIcon: Dp = 40.dp,
    val dialogButtonHeight: Dp = 52.dp,
    // 로그 사진 보기 (피그마 531:2341)
    val viewerProgressHeight: Dp = 3.dp,
    val viewerButtonCircle: Dp = 40.dp,
    val viewerScrimTop: Dp = 170.dp,
    val viewerScrimBottom: Dp = 330.dp,
    val viewerThumb: Dp = 52.dp,
    val viewerThumbCurrent: Dp = 64.dp,
    val viewerThumbGap: Dp = 10.dp,
    val viewerThumbRing: Dp = 2.dp,
    val viewerThumbRingCurrent: Dp = 3.dp,
    val viewerThumbLine: Dp = 2.dp,
    val viewerTitleDot: Dp = 3.dp,
    // 사진 넘기기 탭 영역에서 뺄 위 · 아래 높이 (위 막대 · 닫기, 아래 시간 · 썸네일 줄). 상태 표시줄 · 내비게이션 바 높이는 화면이 더한다
    val viewerTapExcludeTop: Dp = 90.dp,
    val viewerTapExcludeBottom: Dp = 170.dp,
    // 사진 보기에서 이만큼 넘게 밀어야 닫기(아래) · 넘기기(옆)로 본다
    val viewerSwipeThreshold: Dp = 80.dp,
    // 로그 상세 (피그마 495:1038 · 656:2582)
    val iconTiny: Dp = 16.dp,
    // 작성자 줄 프로필 사진: 사진 위 큰 제목 위 24 · 시트 안 32
    val logAuthorAvatar: Dp = 24.dp,
    val logSheetAuthorAvatar: Dp = 32.dp,
    val toast: Dp = 42.dp,
    // 처음에 사진 아래로 시트가 보이는 높이
    val logSheetPeek: Dp = 254.dp,
    // 시트가 다 올라왔을 때 위 끝. 상태 표시줄 아래부터 잰다 (피그마 176 - 상태 표시줄 44)
    val logSheetDock: Dp = 132.dp,
    val logHeroScrimTop: Dp = 120.dp,
    val logHeroScrimBottom: Dp = 318.dp,
    // 시트를 올릴 때 큰 제목이 올라가는 거리 · 작은 제목이 따라 올라오는 거리 (프로토타입 28px · 10px)
    val logTitleShift: Dp = 28.dp,
    val logMiniTitleShift: Dp = 10.dp,
    // 이만큼 내리면 남의 로그 아래 버튼 줄이 올라오고 위 저장 버튼이 사라진다
    val logRevealScroll: Dp = 24.dp,
    // 손을 뗄 때 초당 이만큼 넘게 움직이고 있었으면 놓은 자리보다 던진 방향으로 시트를 붙인다 (Material 시트 기준 125dp/s)
    val logSheetFlingVelocity: Dp = 125.dp,
    val courseLine: Dp = 5.dp,
    val courseMarker: Dp = 12.dp,
    val courseMarkerRing: Dp = 3.dp,
    val coursePin: Dp = 28.dp,
    val coursePinBorder: Dp = 2.dp,
)

// 그림자 높이. 프로토타입 box-shadow 값을 Compose 그림자에 가깝게 옮겼다.
@Immutable
data class WalkLogElevation(
    val sheet: Dp = 6.dp,
    val float: Dp = 8.dp,
    val card: Dp = 12.dp,
    val marker: Dp = 4.dp,
    val sideSheet: Dp = 16.dp,
    val dialog: Dp = 12.dp,
)
