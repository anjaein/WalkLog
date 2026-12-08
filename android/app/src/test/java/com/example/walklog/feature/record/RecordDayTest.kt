package com.example.walklog.feature.record

import com.example.walklog.data.recording.DayRecording
import com.example.walklog.data.recording.RecordingState
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class RecordDayTest {

    private fun day(start: Long) = DayRecording(dayStartMillis = start, points = emptyList(), photos = emptyList())

    private val dec7 = day(7L)
    private val dec8 = day(8L)
    private val dec9 = day(9L)

    @Test
    fun firstPick_followsTheName() {
        val state = RecordingState(today = dec8, yesterday = dec7)
        assertSame(dec8, state.dayToRegister(yesterday = false, registeredDayStart = null))
        assertSame(dec7, state.dayToRegister(yesterday = true, registeredDayStart = null))
    }

    @Test
    fun afterMidnight_todayKeepsFollowingTheSameDay() {
        // 8일을 등록하던 중 자정이 지나 8일이 어제가 됐다
        val state = RecordingState(today = dec9, yesterday = dec8)
        assertSame(dec8, state.dayToRegister(yesterday = false, registeredDayStart = 8L))
    }

    @Test
    fun afterMidnight_deletedYesterdayIsGone() {
        // 7일(어제)을 등록하던 중 자정이 지나 7일이 지워졌다. null 이면 화면은 마지막 값을 그대로 둔다
        val state = RecordingState(today = dec9, yesterday = dec8)
        assertNull(state.dayToRegister(yesterday = true, registeredDayStart = 7L))
    }

    @Test
    fun nothingRecordedYet_isNull() {
        assertNull(RecordingState().dayToRegister(yesterday = false, registeredDayStart = null))
    }
}
