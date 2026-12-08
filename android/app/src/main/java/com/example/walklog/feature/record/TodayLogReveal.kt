package com.example.walklog.feature.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 오늘의 로그 토마토 원이 퍼지기 시작할 버튼 자리(창 좌표). 여는 버튼이 눌릴 때 채우고, 오늘의 로그가 열리며 꺼내 쓴다.
 * 프로세스가 다시 뜨면 비어 있고, 그때 오늘의 로그는 아래 가운데에서 연다.
 */
internal class TodayLogRevealOrigin {
    var bounds: Rect? = null
}

internal val LocalTodayLogRevealOrigin = staticCompositionLocalOf { TodayLogRevealOrigin() }

/** 오늘의 로그를 여는 버튼. [modifier]를 버튼에 달고, 누를 때 [mark]를 부른 뒤 화면을 연다. */
internal class TodayLogSource(private val origin: TodayLogRevealOrigin) {
    private var bounds: Rect? = null
    val modifier: Modifier = Modifier.onGloballyPositioned { bounds = it.boundsInWindow() }
    fun mark() {
        origin.bounds = bounds
    }
}

@Composable
internal fun rememberTodayLogSource(): TodayLogSource {
    val origin = LocalTodayLogRevealOrigin.current
    return remember(origin) { TodayLogSource(origin) }
}
