package com.example.walklog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

// 로그 남기기 ② 위에 뜨는 사진 고르기 · 주소 찾기 판 (프로토타입 css/screens-map.css .rc-pick · .rc-tile · .rc-addr)
internal object RecordPickDimensions {
    // 사진 칸 사이 (.rc-grid gap 4)
    val gridGap = 4.dp
    const val gridColumns = 3
    // 고른 칸: 먹색 안쪽 테 3, 사진은 94% 로 줄고 모서리 9 (.rc-tile.is-on)
    val selectedBorder = 3.dp
    const val selectedPhotoScale = 0.94f
    val selectedPhotoShape = RoundedCornerShape(9.dp)
    // 오른쪽 위 고른 차례 동그라미: 24, 흰 테 2 (.rc-check)
    val check = 24.dp
    val checkRing = 2.dp
    // 왼쪽 아래 찍은 시각 꼬리표 (.rc-ttime padding 3px 6px)
    val stampPaddingH = 6.dp
    val stampPaddingV = 3.dp
    // 아래 '넣기' 버튼 칸 (.rc-pick-foot padding 16 · 24)
    val footTop = 16.dp
    val footBottom = 24.dp

    // 주소 찾기 위 여백 (.rc-addr padding-top 14), 입력 칸 테 2 · 아이콘 22 (.rc-addr-in)
    val addressTop = 14.dp
    val addressFieldBorder = 2.dp
    val addressIcon = 22.dp
    val addressIconGap = 10.dp
    // '취소' 좌우 (.rc-addr-cancel padding 0 4)
    val cancelPaddingH = 4.dp
    // '코스에서 가까운 순' 위 · 아래 (.rc-addr-h margin 24 0 8)
    val captionTop = 24.dp
    // 결과 줄 위아래 (.rc-addr-row padding 14 16)
    val rowPaddingV = 14.dp
    // 코스에서 먼 줄은 흐리게 (.rc-addr-row.is-far)
    const val farRowAlpha = 0.45f
    // 토스트는 화면 아래에서 96 위 ({ bottom: 96 })
    val toastBottom = 96.dp
}
