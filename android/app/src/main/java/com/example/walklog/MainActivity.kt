package com.example.walklog

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.feature.auth.login.AppStartViewModel
import com.example.walklog.ui.navigation.WalkLogApp
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : AppCompatActivity() {
    private val mutableOpenMapRequest = MutableStateFlow(false)

    /** 기록 중 알림을 눌러 들어오면 true. 지도 탭으로 옮긴 쪽이 [consumeOpenMapRequest]로 내린다. */
    val openMapRequest: StateFlow<Boolean> = mutableOpenMapRequest.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // 화면을 돌려 다시 만들어질 때도 같은 intent 가 남아 있어서, 처음 만들 때만 읽는다
        if (savedInstanceState == null) readOpenMapRequest(intent)
        val appStart = ViewModelProvider(this, AppStartViewModel.Factory)[AppStartViewModel::class.java]
        // 첫 화면(온보딩 · 프로필 만들기 · 위치 권한 · 홈)을 정할 때까지 스플래시를 둔다. 오래 걸리면 AppStartViewModel 이 홈으로 정한다
        splash.setKeepOnScreenCondition { appStart.start.value == null }
        // 앱 바탕이 밝은 크림색이라, 기기가 다크 모드여도 상태바 · 내비게이션 바 아이콘을 어두운 색으로 둔다
        val systemBarStyle = SystemBarStyle.light(scrim = Color.Transparent.toArgb(), darkScrim = Color.Transparent.toArgb())
        enableEdgeToEdge(statusBarStyle = systemBarStyle, navigationBarStyle = systemBarStyle)
        setContent {
            WalkLogTheme {
                val start by appStart.start.collectAsStateWithLifecycle()
                start?.let { WalkLogApp((application as WalkLogApplication).container, it) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readOpenMapRequest(intent)
    }

    fun consumeOpenMapRequest() {
        mutableOpenMapRequest.value = false
    }

    // 최근 앱에서 다시 열면 알림을 눌렀을 때의 intent 가 그대로 다시 오므로 무시하고, 읽은 extra 는 지운다
    private fun readOpenMapRequest(intent: Intent?) {
        if (intent == null || !intent.getBooleanExtra(EXTRA_OPEN_MAP, false)) return
        intent.removeExtra(EXTRA_OPEN_MAP)
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        mutableOpenMapRequest.value = true
    }

    companion object {
        /** 기록 중 알림이 MainActivity 를 열 때 붙이는 Boolean extra. true 면 지도 탭을 연다. */
        const val EXTRA_OPEN_MAP = "com.example.walklog.extra.OPEN_MAP"
    }
}
