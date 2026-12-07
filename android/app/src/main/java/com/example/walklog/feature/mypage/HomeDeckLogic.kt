package com.example.walklog.feature.mypage

import kotlin.math.abs

internal enum class DeckRelease { OPEN, ADVANCE, SETTLE }

/** 가로로 [slop]보다 많이, 세로보다 더 움직였을 때만 카드 끌기로 본다. 아니면 화면 세로 스크롤 몫이다. */
internal fun isDeckDragStart(dx: Float, dy: Float, slop: Float): Boolean = abs(dx) > slop && abs(dx) > abs(dy)

/**
 * 앞 카드에서 손을 뗐을 때 할 일. 끌지 않았으면 연다.
 * [dx]가 [swipeDistance]를 넘었거나, 누른 순간부터 뗄 때까지 평균 속도(px/ms)가 [flingSpeed]를 넘었으면 넘긴다.
 */
internal fun deckRelease(
    moved: Boolean,
    dx: Float,
    elapsedMillis: Long,
    swipeDistance: Float,
    flingSpeed: Float,
    canAdvance: Boolean,
): DeckRelease = when {
    !moved -> DeckRelease.OPEN
    canAdvance && (abs(dx) > swipeDistance || abs(dx) / maxOf(1L, elapsedMillis) > flingSpeed) -> DeckRelease.ADVANCE
    else -> DeckRelease.SETTLE
}

/** 어느 쪽으로 밀어도 다음 로그로 가고, 끝이면 처음으로 돈다. */
internal fun nextDeckIndex(index: Int, count: Int): Int = if (count == 0) 0 else (index + 1) % count
