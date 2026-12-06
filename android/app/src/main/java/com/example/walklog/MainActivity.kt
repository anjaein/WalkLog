package com.example.walklog

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.feature.auth.login.AppStartViewModel
import com.example.walklog.ui.navigation.WalkLogApp
import com.example.walklog.ui.theme.WalkLogTheme

class MainActivity : ComponentActivity() {
    private var recordingRequestId by mutableIntStateOf(0)
    private var followRequest by androidx.compose.runtime.mutableStateOf<String?>(null)
    private var followRequestId by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        openRecordingIfRequested(intent)
        val appStart = ViewModelProvider(this, AppStartViewModel.Factory)[AppStartViewModel::class.java]
        // 첫 화면(온보딩 · 프로필 만들기 · 위치 권한 · 홈)을 정할 때까지 스플래시를 둔다. 오래 걸리면 AppStartViewModel 이 홈으로 정한다
        splash.setKeepOnScreenCondition { appStart.start.value == null }
        // 앱 바탕이 밝은 크림색이라, 기기가 다크 모드여도 상태바 · 내비게이션 바 아이콘을 어두운 색으로 둔다
        val systemBarStyle = SystemBarStyle.light(scrim = Color.Transparent.toArgb(), darkScrim = Color.Transparent.toArgb())
        enableEdgeToEdge(statusBarStyle = systemBarStyle, navigationBarStyle = systemBarStyle)
        setContent {
            WalkLogTheme {
                val start by appStart.start.collectAsStateWithLifecycle()
                start?.let {
                    WalkLogApp((application as WalkLogApplication).container, it,
                        recordingRequestId, followRequest, followRequestId)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRecordingIfRequested(intent)
    }

    private fun openRecordingIfRequested(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_FOLLOW)?.let {
            followRequest = it
            followRequestId++
            intent.removeExtra(EXTRA_OPEN_FOLLOW)
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_RECORDING, false) == true) {
            intent.removeExtra(EXTRA_OPEN_RECORDING)
            recordingRequestId++
        }
    }

    companion object {
        const val EXTRA_OPEN_RECORDING = "open_recording"
        const val EXTRA_OPEN_FOLLOW = "open_follow"
    }
}
