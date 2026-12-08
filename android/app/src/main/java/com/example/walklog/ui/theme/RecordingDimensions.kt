package com.example.walklog.ui.theme

import androidx.compose.ui.unit.dp

// 직접 기록 화면: 오늘의 로그(토마토) · 홈 걷는 중 위젯 (프로토타입 css/screens-map.css .tl- · screens-home.css .h-today)
internal object RecordingDimensions {
    // 먹색 알약 이름표 높이 (.h-chip)
    val chipHeight = 28.dp
    // 검은 칩 안 토마토 점 (.h-rec)
    val chipDot = 8.dp
    // 걷는 중 점이 1.6초에 한 번 흐려졌다 돌아온다. 한쪽 방향 시간이다
    const val chipPulseMillis = 800
    const val chipPulseMinAlpha = 0.35f

    // 오늘의 로그: 닫기 버튼 아래 어제 칸 띄움. 화면 높이의 4%, 40까지 (.tl-y clamp(0, 4vh, 40px))
    const val yesterdayTopFraction = 0.04f
    val yesterdayTopMax = 40.dp
    // 어제 칸의 작은 길 · 선 굵기 · 길 오른쪽 숫자와 버튼 사이 (.tl-y-track · .tl-y-side)
    val yesterdayGlyphSize = 92.dp
    val yesterdayGlyphStroke = 2.5.dp
    val yesterdaySideGap = 10.dp
    // 토마토 판 위 테두리 알약 '어제 거 등록하기' 테두리 (.tl-line inset 1.5px)
    val clearOutlineBorder = 1.5.dp
    // 어제 · 오늘 사이 선 (.tl-hr 잉크 16%)
    const val dividerAlpha = 0.16f

    // 오늘 길 칸: 남는 높이만큼 150~300, 너비 300까지 (.tl-t-track)
    val todayGlyphMaxWidth = 300.dp
    val todayGlyphMinHeight = 150.dp
    val todayGlyphMaxHeight = 300.dp
    // 오늘 숫자 묶음(거리 · 시간) 사이 (.tl-stat-l gap 14)
    val todayStatGap = 14.dp
    // '오늘의 로그' 제목과 숫자 줄 사이 (.tl-t-row margin-top 14)
    val todayStatTop = 14.dp

    // 기록 시작 버튼의 깜빡이는 토마토 점: 1.4초에 한 번. 한쪽 방향 시간이다 (.tl-rec-dot)
    val recordDot = 10.dp
    val recordDotGap = 10.dp
    const val recordBlinkMillis = 700
    const val recordBlinkMinAlpha = 0.25f

    // 열린 뒤 어제 → 오늘 길 → 숫자 줄 → 버튼 차례로 12만큼 올라오며 나타난다 (.tl- rc-show 지연)
    val enterOffset = 12.dp
    const val enterDelayYesterdayMillis = 40
    const val enterDelayTrackMillis = 200
    const val enterDelayStatMillis = 340
    const val enterDelayButtonsMillis = 480

    // 홈 걷는 중 위젯: 동 이름이 오른쪽 길 그림을 덮지 않게 위젯 너비의 55%까지만 쓴다 (.h-today-title)
    const val widgetTitleWidthFraction = 0.55f
    // 걸은 분과 사진 수 사이 (.h-today-meta)
    val widgetMetaGap = 10.dp

    // 홈 걷는 중 위젯 오른쪽 길 (.h-today-course)
    val widgetGlyphTop = 64.dp
    val widgetGlyphMaxWidth = 200.dp
    val widgetGlyphHeight = 100.dp
    const val widgetGlyphWidthFraction = 0.44f
    val widgetGlyphStroke = 3.dp
    // 오늘 길이 아직 없을 때 그 자리의 속 빈 시작 원: 왼쪽 위 모서리가 가로 66% · 세로 50% (.h-today-origin 14px, 테두리 2.5)
    val widgetOrigin = 14.dp
    val widgetOriginBorder = 2.5.dp
    const val widgetOriginLeftFraction = 0.66f
}
