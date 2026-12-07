package com.example.walklog.feature.mypage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDeckLogicTest {

    private fun release(moved: Boolean = true, dx: Float, elapsed: Long, canAdvance: Boolean = true) = deckRelease(
        moved = moved,
        dx = dx,
        elapsedMillis = elapsed,
        swipeDistance = 90f,
        flingSpeed = 0.6f,
        canAdvance = canAdvance,
    )

    @Test
    fun dragStart_needsMoreThanSlopAndMoreSidewaysThanDown() {
        assertFalse(isDeckDragStart(dx = 6f, dy = 0f, slop = 6f))
        assertTrue(isDeckDragStart(dx = 7f, dy = 0f, slop = 6f))
        assertTrue(isDeckDragStart(dx = -7f, dy = 3f, slop = 6f))
        assertFalse(isDeckDragStart(dx = 10f, dy = 10f, slop = 6f))
        assertFalse(isDeckDragStart(dx = 10f, dy = -12f, slop = 6f))
    }

    @Test
    fun release_withoutDragOpensLog() {
        assertEquals(DeckRelease.OPEN, release(moved = false, dx = 0f, elapsed = 100))
        assertEquals(DeckRelease.OPEN, release(moved = false, dx = 200f, elapsed = 100, canAdvance = false))
    }

    @Test
    fun release_farEnoughAdvancesEitherWay() {
        assertEquals(DeckRelease.ADVANCE, release(dx = 91f, elapsed = 1_000))
        assertEquals(DeckRelease.ADVANCE, release(dx = -91f, elapsed = 1_000))
        assertEquals(DeckRelease.SETTLE, release(dx = 90f, elapsed = 1_000))
    }

    @Test
    fun release_fastShortFlickAdvances() {
        assertEquals(DeckRelease.ADVANCE, release(dx = 40f, elapsed = 50))
        assertEquals(DeckRelease.SETTLE, release(dx = 40f, elapsed = 100))
        assertEquals(DeckRelease.ADVANCE, release(dx = -2f, elapsed = 0))
    }

    @Test
    fun release_singleLogAlwaysSettles() {
        assertEquals(DeckRelease.SETTLE, release(dx = 300f, elapsed = 50, canAdvance = false))
    }

    @Test
    fun nextIndex_wrapsAround() {
        assertEquals(1, nextDeckIndex(0, 3))
        assertEquals(0, nextDeckIndex(2, 3))
        assertEquals(0, nextDeckIndex(0, 1))
        assertEquals(0, nextDeckIndex(0, 0))
    }
}
