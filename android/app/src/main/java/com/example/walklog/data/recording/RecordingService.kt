package com.example.walklog.data.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.walklog.MainActivity
import com.example.walklog.R
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.LocationPermissionException
import com.example.walklog.data.model.toGpsPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as WalkLogApplication).container
    private val repository get() = container.recordingRepository as ForegroundRecordingRepository
    private var locations: Job? = null
    private var ticker: Job? = null
    private var activeRequestId = -1L

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.recording_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE) {
            repository.pause()
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
            val token = intent?.getLongExtra(EXTRA_REQUEST_ID, -1) ?: -1
            if (!repository.begin(token)) {
                if (locations?.isActive != true) stopSelf()
                return START_NOT_STICKY
            }
            activeRequestId = token
            locations?.cancel()
            locations = scope.launch {
                try {
                    container.locationRepository.locationUpdates().collect { fix ->
                        fix.toGpsPoint()?.let(repository.session::append)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    repository.session.pause(if (e is LocationPermissionException) RecordingFailure.LOCATION_PERMISSION else RecordingFailure.LOCATION_UNAVAILABLE)
                    stopSelf()
                }
            }
            ticker?.cancel()
            ticker = scope.launch {
                while (isActive) {
                    repository.session.tick()
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(this@RecordingService, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    ) {
                        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
                    }
                    delay(UPDATE_INTERVAL_MS)
                }
            }
        } catch (e: Exception) {
            repository.session.pause(if (e is SecurityException) RecordingFailure.LOCATION_PERMISSION else RecordingFailure.START_FAILED)
            stopSelf()
        }
        // 사용자가 시작한 기록만 수집한다. 프로세스 종료 후 위치 서비스를 몰래 다시 시작하지 않는다.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        repository.serviceDestroyed(activeRequestId)
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        val state = repository.state.value
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_RECORDING, true)
        val openIntent = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pause = PendingIntent.getService(this, 1, Intent(this, RecordingService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_recording_notification)
            .setContentTitle(getString(R.string.recording_notification_title))
            .setContentText(getString(R.string.recording_notification_summary, state.elapsedMillis / 60_000, state.distanceMeters / 1000))
            .setContentIntent(openIntent)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.walk_record_stop), pause)
            .build()
    }

    internal companion object {
        const val EXTRA_REQUEST_ID = "recording_request_id"
        const val ACTION_PAUSE = "com.example.walklog.PAUSE_RECORDING"
        private const val CHANNEL = "walk_recording"
        private const val NOTIFICATION_ID = 30
        private const val UPDATE_INTERVAL_MS = 1_000L
    }
}
