package com.example.walklog.feature.record

import com.example.walklog.data.recording.RecordingState

/**
 * 기록 버튼(지도 탭 시트 · 다이얼 알약, 내 로그 빈 화면 버튼)이 지금 할 일. 프로토타입 js/rec.js cta() 와 같은 규칙이다.
 * 버튼으로 바로 기록을 시작하는 일은 없다. 기록 시작은 오늘의 로그(토마토 화면)에서만 한다.
 */
enum class RecordingAction {
    /** 기록 중. '기록 멈추기'(확인 창을 거친다). */
    STOP,

    /** 기록 중이 아니다(기록이 없어도). '오늘의 로그 >'로 토마토 화면을 연다. */
    TODAY_LOG,
}

fun RecordingState.recordingAction(): RecordingAction =
    if (recording) RecordingAction.STOP else RecordingAction.TODAY_LOG
