package com.example.walklog.feature.discover.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogPhotoViewerLogicTest {

    private fun tap(x: Float, y: Float) = photoTapAction(
        x = x,
        y = y,
        width = 400f,
        height = 800f,
        excludeTop = 90f,
        excludeBottom = 170f,
    )

    @Test
    fun photoTapAction_leftFortyPercentIsPrevious() {
        assertEquals(PhotoTapAction.PREVIOUS, tap(0f, 400f))
        assertEquals(PhotoTapAction.PREVIOUS, tap(159f, 400f))
    }

    @Test
    fun photoTapAction_rightFortyPercentIsNext() {
        assertEquals(PhotoTapAction.NEXT, tap(241f, 400f))
        assertEquals(PhotoTapAction.NEXT, tap(400f, 400f))
    }

    @Test
    fun photoTapAction_middleDoesNothing() {
        assertEquals(PhotoTapAction.NONE, tap(200f, 400f))
        assertEquals(PhotoTapAction.NONE, tap(161f, 400f))
        assertEquals(PhotoTapAction.NONE, tap(239f, 400f))
    }

    @Test
    fun photoTapAction_topAndBottomBandsAreExcluded() {
        assertEquals(PhotoTapAction.NONE, tap(10f, 89f))
        assertEquals(PhotoTapAction.PREVIOUS, tap(10f, 90f))
        assertEquals(PhotoTapAction.NEXT, tap(390f, 630f))
        assertEquals(PhotoTapAction.NONE, tap(390f, 631f))
    }

    @Test
    fun photoTapAction_emptySizeDoesNothing() {
        assertEquals(PhotoTapAction.NONE, photoTapAction(0f, 0f, 0f, 0f, 0f, 0f))
    }

    @Test
    fun thumbnailScrollTarget_centersCurrentThumb() {
        // 썸네일 52, 지금 64, 간격 10, 앞 여백 20, 화면 400: 4번째(인덱스 3)의 가운데 = 20 + 3*62 + 32 = 238
        assertEquals(238 - 200, thumbnailScrollTarget(3, 52, 64, 10, 20, 400))
        assertEquals(20 + 8 * 62 + 32 - 200, thumbnailScrollTarget(8, 52, 64, 10, 20, 400))
    }

    @Test
    fun thumbnailScrollTarget_neverNegative() {
        assertEquals(0, thumbnailScrollTarget(0, 52, 64, 10, 20, 400))
        assertEquals(0, thumbnailScrollTarget(1, 52, 64, 10, 20, 400))
    }

    @Test
    fun photoCountText_isOneBased() {
        assertEquals("1 / 9", photoCountText(0, 9))
        assertEquals("9 / 9", photoCountText(8, 9))
    }

    @Test
    fun clampPhotoIndex_keepsIndexInRange() {
        assertEquals(0, clampPhotoIndex(-1, 5))
        assertEquals(4, clampPhotoIndex(10, 5))
        assertEquals(2, clampPhotoIndex(2, 5))
        assertEquals(0, clampPhotoIndex(3, 0))
    }

    @Test
    fun storyNext_advancesAndClosesAfterLast() {
        assertEquals(StoryTarget.Show(1), storyNext(0, 3))
        assertEquals(StoryTarget.Show(2), storyNext(1, 3))
        assertEquals(StoryTarget.Close, storyNext(2, 3))
        assertEquals(StoryTarget.Close, storyNext(0, 1))
    }

    @Test
    fun storyPrevious_goesBackAndRestartsFirst() {
        assertEquals(StoryTarget.Show(1), storyPrevious(2))
        // 첫 사진은 같은 번호를 돌려줘서 화면이 그 사진의 막대를 처음부터 다시 채운다
        assertEquals(StoryTarget.Show(0), storyPrevious(0))
    }

    @Test
    fun storyTapTarget_mapsZones() {
        assertEquals(StoryTarget.Show(3), storyTapTarget(PhotoTapAction.NEXT, 2, 5))
        assertEquals(StoryTarget.Close, storyTapTarget(PhotoTapAction.NEXT, 4, 5))
        assertEquals(StoryTarget.Show(1), storyTapTarget(PhotoTapAction.PREVIOUS, 2, 5))
        assertNull(storyTapTarget(PhotoTapAction.NONE, 2, 5))
    }

    @Test
    fun storySwipe_downClosesSidewaysTurns() {
        assertEquals(StorySwipe.CLOSE, storySwipe(dx = 10f, dy = 120f, threshold = 80f))
        assertEquals(StorySwipe.NONE, storySwipe(dx = 10f, dy = 60f, threshold = 80f))
        // 위로 밀기는 닫지 않는다
        assertEquals(StorySwipe.NONE, storySwipe(dx = 10f, dy = -200f, threshold = 80f))
        assertEquals(StorySwipe.NEXT, storySwipe(dx = -120f, dy = 30f, threshold = 80f))
        assertEquals(StorySwipe.PREVIOUS, storySwipe(dx = 120f, dy = 30f, threshold = 80f))
        assertEquals(StorySwipe.NONE, storySwipe(dx = 70f, dy = 10f, threshold = 80f))
    }

    @Test
    fun storySwipeTarget_followsSwipe() {
        assertEquals(StoryTarget.Close, storySwipeTarget(StorySwipe.CLOSE, 1, 3))
        assertEquals(StoryTarget.Show(2), storySwipeTarget(StorySwipe.NEXT, 1, 3))
        assertEquals(StoryTarget.Close, storySwipeTarget(StorySwipe.NEXT, 2, 3))
        assertEquals(StoryTarget.Show(0), storySwipeTarget(StorySwipe.PREVIOUS, 1, 3))
        assertNull(storySwipeTarget(StorySwipe.NONE, 1, 3))
    }

    @Test
    fun storyRemainingMillis_fillsOnlyWhatIsLeft() {
        assertEquals(5_000, storyRemainingMillis(0f, 5_000))
        assertEquals(2_000, storyRemainingMillis(0.6f, 5_000))
        assertEquals(0, storyRemainingMillis(1f, 5_000))
        assertEquals(5_000, storyRemainingMillis(-1f, 5_000))
    }

    @Test
    fun storySegmentFill_pastFullCurrentPartialFutureEmpty() {
        assertEquals(1f, storySegmentFill(segment = 0, current = 2, progress = 0.3f), 0f)
        assertEquals(0.3f, storySegmentFill(segment = 2, current = 2, progress = 0.3f), 0f)
        assertEquals(0f, storySegmentFill(segment = 3, current = 2, progress = 0.3f), 0f)
    }

    @Test
    fun storyPreloadIndices_keepsNeighborsInRange() {
        assertEquals(listOf(0, 1), storyPreloadIndices(0, 5))
        assertEquals(listOf(1, 2, 3), storyPreloadIndices(2, 5))
        assertEquals(listOf(3, 4), storyPreloadIndices(4, 5))
        assertEquals(listOf(0), storyPreloadIndices(0, 1))
    }
}
