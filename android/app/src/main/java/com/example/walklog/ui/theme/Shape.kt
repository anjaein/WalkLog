package com.example.walklog.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

@Immutable
data class WalkLogShapes(
    val chip: CornerBasedShape = RoundedCornerShape(12.dp),
    val card: CornerBasedShape = RoundedCornerShape(16.dp),
    val modal: CornerBasedShape = RoundedCornerShape(20.dp),
    val widget: CornerBasedShape = RoundedCornerShape(24.dp),
    // 아래에서 올라오는 시트는 위 두 모서리만 둥글다
    val sheet: CornerBasedShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    val pill: CornerBasedShape = RoundedCornerShape(percent = 50),
    // 프로필 사진 아치(위가 둥근 문 모양)
    val arch: CornerBasedShape = RoundedCornerShape(topStart = 60.dp, topEnd = 60.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
    val archInner: CornerBasedShape = RoundedCornerShape(topStart = 56.dp, topEnd = 56.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
    val print: CornerBasedShape = RoundedCornerShape(2.dp),
    // 프로필 머리 판: 아래 두 모서리만 둥글다
    val plate: CornerBasedShape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
    // 남의 프로필 로그 주머니에 꽂힌 사진
    val pocketPhoto: CornerBasedShape = RoundedCornerShape(14.dp),
    // 오른쪽(끝)에 붙는 사이드바는 시작 쪽 두 모서리만 둥글다
    val sideSheet: CornerBasedShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
    val dialog: CornerBasedShape = RoundedCornerShape(24.dp),
    val dialogButton: CornerBasedShape = RoundedCornerShape(12.dp),
    // 로그 상세처럼 사진 위로 올라오는 큰 시트
    val sheetLarge: CornerBasedShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    val photo: CornerBasedShape = RoundedCornerShape(12.dp),
    // 사진 칸 위 찍은 시각 꼬리표
    val tag: CornerBasedShape = RoundedCornerShape(6.dp),
    // 40 × 40 작은 사진 (.rc-mini img)
    val thumb: CornerBasedShape = RoundedCornerShape(8.dp),
    // 홈 빈 카드 더미 앞 카드 안의 크림 칸 (프로토타입 .h-deck.is-fresh .h-card.is-empty i)
    val deckEmptySlot: CornerBasedShape = RoundedCornerShape(14.dp),
)

internal fun WalkLogShapes.toMaterialShapes() = Shapes(
    small = chip,
    medium = card,
    large = widget,
)
