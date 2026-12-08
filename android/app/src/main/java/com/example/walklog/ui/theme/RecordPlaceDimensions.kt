package com.example.walklog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// 로그 남기기 ② 지도(핀 끌기)와 위치 정하기 판 (프로토타입 css/screens-map.css .rc-range · .rc-pin · .rc-tip · .rc-pmap · .rc-drop)
internal object RecordPlaceDimensions {
    // 지도 왼쪽 위 'N시 – M시' 알약 높이 (.rc-range)
    val rangeHeight = 32.dp

    // 고른 핀이 있으면 나머지 핀은 흐려진다 (.rc-pin.is-dim). 위치 정하기 판의 핀은 누를 수 없고 흐리다 (.rc-pmap .rc-pin)
    const val dimPinAlpha = 0.45f
    const val placePinAlpha = 0.55f
    // 고른 시간 밖에서 찍은 사진 칸 (.rc-card.is-out)
    const val outPhotoAlpha = 0.4f
    // 고른 핀을 잡는 범위: 핀 반지름보다 6 넓게 (.rc-pin::before inset -6)
    val pinGrabSlop = 6.dp

    // 끄는 동안 핀 옆 시각 꼬리표: 높이 32, 모서리 10, 좌우 10, 핀 중심에서 오른쪽 34 (.rc-tip)
    val tipHeight = 32.dp
    val tipShape = RoundedCornerShape(10.dp)
    val tipPaddingH = 10.dp
    val tipOffsetX = 34.dp
    val tipText = TextStyle(fontFamily = Doto, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.04.em)
    // 끌기 시작한 자리에 남는 작은 점: 10, 테 1.5 (.rc-ghost)
    val ghostDot = 10.dp
    val ghostRing = 1.5.dp

    // 위치 정하기 판을 닫을 때 흐려지며 8만큼 내려간다 (.rc-panel.leaving)
    val leaveOffset = 8.dp

    // 위치 정하기 판 위 줄: 위 14, 좌우 16, 닫기와 검색 사이 12 (.rc-ptop)
    val placeTop = 14.dp
    // '주소로 찾기' 알약: 높이 48, 좌우 16, 아이콘 22, 아이콘 사이 10 (.rc-search)
    val searchHeight = 48.dp
    val searchIcon = 22.dp
    val searchIconGap = 10.dp
    // 검은 물방울 핀: 28 × 36, 아래 끝이 그 자리. 시각 꼬리표는 핀 끝에서 오른쪽 18 · 위 38 (.rc-drop · .rc-drop + .rc-tip)
    val dropWidth = 28.dp
    val dropHeight = 36.dp
    val dropTipX = 18.dp
    val dropTipY = 38.dp
    // 물방울 테두리 2, 가운데 구멍 반지름 4 (28 × 36 칸 기준 SVG 값)
    val dropStroke = 2.dp
    val dropHole = 4.dp
}
