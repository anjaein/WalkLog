package com.example.walklog.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.delay

/**
 * 토스트 하나를 띄우고 잠시 뒤 숨긴다. 이미 떠 있을 때 다시 부르면 새 문구로 바꾸고 시간을 처음부터 다시 잰다.
 * 화면은 [rememberWalkLogToastState]로 만들고 [WalkLogToastHost]에 넘긴다.
 */
@Stable
class WalkLogToastState {
    // 숨길 때도 마지막 문구는 남겨 둬야 사라지는 애니메이션 동안 글자가 비지 않는다
    internal var current by mutableStateOf<ToastMessage?>(null)
        private set
    internal var visible by mutableStateOf(false)
        private set
    private var nextId = 0L

    fun show(message: String, icon: ImageVector? = null) {
        current = ToastMessage(message, nextId++, icon)
        visible = true
    }

    internal fun hide(id: Long) {
        if (current?.id == id) visible = false
    }
}

internal data class ToastMessage(val text: String, val id: Long, val icon: ImageVector? = null)

@Composable
fun rememberWalkLogToastState(): WalkLogToastState = remember { WalkLogToastState() }

/**
 * 피그마 Feedback/Toast: 잉크 바탕, 크림 글자, 높이 42, 알약 모양.
 * 놓는 자리(아래 고정 UI 위 12)는 부르는 쪽이 modifier 로 정한다.
 */
@Composable
fun WalkLogToastHost(
    state: WalkLogToastState,
    modifier: Modifier = Modifier,
) {
    val motion = WalkLogTheme.motion
    val message = state.current

    LaunchedEffect(message?.id) {
        val id = message?.id ?: return@LaunchedEffect
        delay(motion.toastVisibleMillis)
        state.hide(id)
    }

    AnimatedVisibility(
        visible = state.visible && message != null,
        modifier = modifier,
        enter = fadeIn(tween(motion.duration, easing = motion.easeOut)) +
            slideInVertically(tween(motion.duration, easing = motion.easeOut)) { it / 2 },
        exit = fadeOut(tween(motion.durationFast, easing = motion.easeOut)),
    ) {
        WalkLogToast(text = message?.text.orEmpty(), icon = message?.icon)
    }
}

@Composable
fun WalkLogToast(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = WalkLogTheme.colors
    Row(
        modifier = modifier
            .height(WalkLogTheme.sizes.toast)
            .clip(WalkLogTheme.shapes.pill)
            .background(colors.ink)
            .padding(horizontal = WalkLogTheme.spacing.s20)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s6),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.background, modifier = Modifier.size(WalkLogTheme.sizes.iconTiny))
        }
        Text(
            text = text,
            style = WalkLogTheme.typography.label,
            color = colors.background,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFBF8F2)
@Composable
private fun WalkLogToastPreview() {
    WalkLogTheme {
        WalkLogToast("보관함에 저장했어요", modifier = Modifier.padding(WalkLogTheme.spacing.gutter))
    }
}
