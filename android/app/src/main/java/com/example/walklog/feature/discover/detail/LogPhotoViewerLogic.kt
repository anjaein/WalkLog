package com.example.walklog.feature.discover.detail

import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class PhotoTapAction { PREVIOUS, NEXT, NONE }

// 프로토타입 .lg-v-hit: 왼쪽 40% 이전, 오른쪽 40% 다음. 가운데 20%는 비워 둬 잘못 넘기는 일을 줄인다
private const val TAP_ZONE_FRACTION = 0.4f

/**
 * 사진을 누른 위치로 이전 · 다음을 정한다.
 * 위 막대 · 닫기 줄(excludeTop)과 아래 시간 · 썸네일 줄(excludeBottom) 높이는 넘기기 영역에서 뺀다.
 */
internal fun photoTapAction(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    excludeTop: Float,
    excludeBottom: Float,
): PhotoTapAction = when {
    width <= 0f || y < excludeTop || y > height - excludeBottom -> PhotoTapAction.NONE
    x < width * TAP_ZONE_FRACTION -> PhotoTapAction.PREVIOUS
    x > width * (1f - TAP_ZONE_FRACTION) -> PhotoTapAction.NEXT
    else -> PhotoTapAction.NONE
}

/**
 * 썸네일 줄에서 지금 사진을 가운데에 두려면 스크롤을 어디로 옮길지(px).
 * 지금 사진 앞의 썸네일은 모두 작은 크기라서 위치를 계산으로 바로 구할 수 있다.
 * 끝을 넘는 값은 ScrollState 가 알아서 막으므로 0 아래만 자른다.
 */
internal fun thumbnailScrollTarget(
    index: Int,
    thumbPx: Int,
    currentThumbPx: Int,
    gapPx: Int,
    startPaddingPx: Int,
    viewportPx: Int,
): Int {
    val currentCenter = startPaddingPx + index * (thumbPx + gapPx) + currentThumbPx / 2
    return (currentCenter - viewportPx / 2).coerceAtLeast(0)
}

/** 아래쪽 "3 / 9". 숫자와 빗금뿐이라 언어별 문구로 두지 않았다. */
internal fun photoCountText(index: Int, total: Int): String = "${index + 1} / $total"

internal fun clampPhotoIndex(index: Int, total: Int): Int =
    if (total <= 0) 0 else index.coerceIn(0, total - 1)

/** 사진 보기에서 다음에 할 일: 그 번호 사진을 보이거나(지금 번호면 처음부터 다시), 사진 보기를 닫는다. */
internal sealed interface StoryTarget {
    data class Show(val index: Int) : StoryTarget

    data object Close : StoryTarget
}

/** 다음 사진. 마지막 사진 다음은 닫기다(인스타그램 스토리처럼). */
internal fun storyNext(index: Int, total: Int): StoryTarget =
    if (index >= total - 1) StoryTarget.Close else StoryTarget.Show(index + 1)

/** 이전 사진. 첫 사진에서는 그 사진을 처음부터 다시 보인다. */
internal fun storyPrevious(index: Int): StoryTarget = StoryTarget.Show((index - 1).coerceAtLeast(0))

/** 왼쪽 · 오른쪽 누르기를 다음 할 일로. 가운데처럼 아무것도 안 하는 곳이면 null. */
internal fun storyTapTarget(action: PhotoTapAction, index: Int, total: Int): StoryTarget? = when (action) {
    PhotoTapAction.PREVIOUS -> storyPrevious(index)
    PhotoTapAction.NEXT -> storyNext(index, total)
    PhotoTapAction.NONE -> null
}

internal enum class StorySwipe { NONE, CLOSE, NEXT, PREVIOUS }

/**
 * 손을 뗐을 때 움직인 거리(px)로 밀기를 정한다. 세로가 더 길면 아래로 밀 때만 닫고,
 * 가로가 더 길면 왼쪽으로 밀면 다음, 오른쪽으로 밀면 이전이다. threshold 를 못 넘으면 아무것도 안 한다.
 */
internal fun storySwipe(dx: Float, dy: Float, threshold: Float): StorySwipe = when {
    abs(dy) >= abs(dx) -> if (dy > threshold) StorySwipe.CLOSE else StorySwipe.NONE
    dx <= -threshold -> StorySwipe.NEXT
    dx >= threshold -> StorySwipe.PREVIOUS
    else -> StorySwipe.NONE
}

internal fun storySwipeTarget(swipe: StorySwipe, index: Int, total: Int): StoryTarget? = when (swipe) {
    StorySwipe.CLOSE -> StoryTarget.Close
    StorySwipe.NEXT -> storyNext(index, total)
    StorySwipe.PREVIOUS -> storyPrevious(index)
    StorySwipe.NONE -> null
}

/** 멈췄다 다시 갈 때 막대의 남은 만큼만 채우는 시간(ms). */
internal fun storyRemainingMillis(progress: Float, totalMillis: Int): Int =
    (totalMillis * (1f - progress.coerceIn(0f, 1f))).roundToInt()

/** 위 막대 한 칸을 얼마나 채울지: 지난 사진은 다, 지금 사진은 진행만큼, 남은 사진은 비운다. */
internal fun storySegmentFill(segment: Int, current: Int, progress: Float): Float = when {
    segment < current -> 1f
    segment == current -> progress.coerceIn(0f, 1f)
    else -> 0f
}

/** 바로 바꿔도 빈 화면이 번쩍이지 않게 미리 그려 둘 사진: 지금 사진과 앞뒤 한 장. */
internal fun storyPreloadIndices(index: Int, total: Int): List<Int> =
    listOf(index - 1, index, index + 1).filter { it in 0 until total }
