package com.example.walklog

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

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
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
}
