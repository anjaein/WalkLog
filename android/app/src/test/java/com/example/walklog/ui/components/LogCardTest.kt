package com.example.walklog.ui.components

import com.example.walklog.ui.theme.LightWalkLogColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogCardTest {
    private val colors = LightWalkLogColors

    @Test
    fun plateIsTomatoForMineAndCobaltForOthers() {
        assertEquals(colors.myLog, logCardPlateColor(colors, isMine = true))
        assertEquals(colors.othersLog, logCardPlateColor(colors, isMine = false))
    }

    @Test
    fun textIsInkOnMyPlateAndWhiteOnOthersPlate() {
        assertEquals(colors.ink, logCardContentColor(colors, isMine = true, hasCover = false))
        assertEquals(colors.onDark, logCardContentColor(colors, isMine = false, hasCover = false))
    }

    @Test
    fun textIsWhiteOverPhotoWhoeverWroteIt() {
        assertEquals(colors.onDark, logCardContentColor(colors, isMine = true, hasCover = true))
        assertEquals(colors.onDark, logCardContentColor(colors, isMine = false, hasCover = true))
    }

    @Test
    fun formatHandle_addsAtAndDropsBlank() {
        assertEquals("@mangwon_cat", formatHandle("mangwon_cat"))
        assertNull(formatHandle(" "))
        assertNull(formatHandle(null))
    }

    @Test
    fun formatDistanceKm_roundsToOneDecimalWithDot() {
        assertEquals("2.0", formatDistanceKm(2.0))
        assertEquals("2.5", formatDistanceKm(2.46))
        assertEquals("0.0", formatDistanceKm(-1.0))
        assertEquals("0.0", formatDistanceKm(Double.NaN))
    }
}
