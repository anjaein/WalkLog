package com.example.walklog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 카드 묶음 안에서 카드 한 장의 왼쪽 위(돌리기 전)와 기울기(도). */
@Immutable
internal data class DeckCardPosition(val x: Dp, val y: Dp, val rotation: Float)

// 온보딩 ① 로그인 · ② 이메일 · 가입 화면 값. 피그마 791:5051 · 791:5153 (402 폭 프레임) 기준
internal object OnboardingLoginDimensions {
    // 상태바 아래에서 제목 위 영문 한 줄까지
    val startTop = 68.dp
    // ② 제목 아래에서 첫 칸까지
    val formTop = 40.dp

    // ① 아래에 흩어진 로그 카드 묶음. 피그마 프레임 폭 그대로 그리고 화면 밖은 잘라 낸다
    val deckWidth = 402.dp
    val deckHeight = 480.dp
    val deckCardWidth = 196.dp
    val deckCardHeight = 248.dp
    val deckCourseWidth = 164.dp
    val deckCourseHeight = 70.dp
    val deckCourseTop = 88.dp
    val deckPrintLeft = 88.dp
    val deckPrintTop = 130.dp
    val deckPrintWidth = 92.dp
    val deckPrintHeight = 112.dp
    val deckPrintInset = 5.dp
    val deckPrintBottomInset = 18.dp
    val deckLabelShape = RoundedCornerShape(8.dp)
    val deckPrintShape = RoundedCornerShape(3.dp)

    // 아래에 깔리는 카드부터: 상수 · 경의선 · 연남 · 성미산 · 망원
    val deckCardPositions = listOf(
        DeckCardPosition((-2).dp, 218.dp, 16f),
        DeckCardPosition(220.dp, 226.dp, -14f),
        DeckCardPosition((-68).dp, 22.dp, -13f),
        DeckCardPosition(278.dp, 26.dp, 11f),
        DeckCardPosition(108.dp, 80.dp, 6f),
    )
    const val DECK_PRINT_ROTATION = -6f

    // 카드가 아래에서 올라오며 한 장씩 놓이는 움직임 (프로토타입 ob-deal)
    val deckDealOffset = 120.dp
    const val DECK_DEAL_MILLIS = 720
    const val DECK_DEAL_DELAY_MILLIS = 180
    const val DECK_DEAL_STEP_MILLIS = 90
}
