package com.example.walklog.data.recording

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.walklog.WalkLogApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 앱을 나가거나 최근 앱에서 밀어 지워도 기록이 이어지도록 프로세스를 붙잡아 두는 포그라운드 서비스.
 * 위치 수집 · 저장은 [AndroidWalkRecordingRepository]가 하고, 이 서비스는 알림을 띄우고 기록이 끝나면 스스로 내려간다.
 */
class WalkRecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var foreground = false
    private var watching = false
    private var lastStartId = 0

    private val repository: WalkRecordingRepository
        get() = (application as WalkLogApplication).container.walkRecordingRepository

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        if (intent?.action == ACTION_STOP) {
            repository.stop()
            if (!foreground) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (!foreground) {
            // startForegroundService 로 띄웠으면 기록이 그새 멈췄더라도 startForeground 를 먼저 불러야 앱이 죽지 않는다
            try {
                val summary = repository.state.value.today?.let { summarizeRecordedDay(it.points) }
                ServiceCompat.startForeground(this, RecordingNotifications.NOTIFICATION_ID, RecordingNotifications(this).build(summary), foregroundType())
                foreground = true
            } catch (e: Exception) {
                // API 31+ 백그라운드 시작 제한(ForegroundServiceStartNotAllowedException), API 34+ 위치 권한 없음(SecurityException).
                // 사용자가 멈춘 것이 아니라서 0m 여도 그날 사진을 지우지 않는다
                repository.stop(discardIfNoWalk = false)
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
        if (!watching) {
            watching = true
            scope.launch { repository.state.collect { stopIfIdle() } }
        }
        stopIfIdle()
        return START_NOT_STICKY
    }

    // 프로세스가 죽은 뒤 서비스만 다시 불려도 기록은 이어 가지 않으므로(recording = false) 여기서 바로 내려간다.
    // 멈춘 직후 다시 시작하면 새 시작 요청이 이미 와 있을 수 있어서, 마지막 요청 번호로 내려가 그 요청까지 끝내지 않게 한다
    private fun stopIfIdle() {
        if (!foreground || repository.state.value.recording) return
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foreground = false
        stopSelf(lastStartId)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun foregroundType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0

    internal companion object {
        private const val ACTION_STOP = "com.example.walklog.action.STOP_RECORDING"

        fun startIntent(context: Context) = Intent(context, WalkRecordingService::class.java)

        fun stopIntent(context: Context) = Intent(context, WalkRecordingService::class.java).setAction(ACTION_STOP)
    }
}
