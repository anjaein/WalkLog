package com.example.walklog.data.recording

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.walklog.MainActivity
import com.example.walklog.R

/** 기록 중 알림. 서비스가 포그라운드로 띄우고, 거리 · 시간은 저장소가 점을 받을 때마다 고친다. */
internal class RecordingNotifications(context: Context) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)
    @Volatile private var lastText: String? = null

    fun build(summary: RecordedDaySummary?): Notification {
        ensureChannel()
        val text = summaryText(summary)
        lastText = text
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_record)
            .setContentTitle(appContext.getString(R.string.walk_record_active))
            .setContentText(text)
            .setContentIntent(openMapIntent())
            .addAction(0, appContext.getString(R.string.walk_record_stop), stopIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            // API 31+ 는 포그라운드 서비스 알림을 10초 늦게 띄울 수 있는데, 기록 중인지 바로 보여야 해서 즉시 띄운다
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** 보이는 문구가 바뀔 때만 다시 띄운다. 알림 권한이 없으면 띄우지 않고, 기록은 그대로 한다. */
    fun update(summary: RecordedDaySummary?) {
        if (summaryText(summary) == lastText) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            manager.notify(NOTIFICATION_ID, build(summary))
        } catch (e: SecurityException) {
            // 확인한 뒤 권한이 바로 꺼진 경우. 알림만 못 고친다
        }
    }

    // 서비스가 포그라운드를 내린 뒤에 위 update 가 늦게 도착하면 멈춘 기록의 알림이 남으므로, 기록을 끝낼 때 한 번 더 지운다
    fun cancel() {
        manager.cancel(NOTIFICATION_ID)
        lastText = null
    }

    private fun summaryText(summary: RecordedDaySummary?): String {
        val km = (summary?.distanceMeters ?: 0.0) / 1_000.0
        val (hours, minutes) = walkedHoursAndMinutes(summary?.walkedMillis ?: 0L)
        return if (hours > 0) {
            appContext.getString(R.string.walk_record_notification_hours, km, hours, minutes)
        } else {
            appContext.getString(R.string.walk_record_notification_minutes, km, minutes)
        }
    }

    private fun ensureChannel() {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName(appContext.getString(R.string.walk_record_channel))
            .setShowBadge(false)
            .build()
        manager.createNotificationChannel(channel)
    }

    private fun openMapIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_MAP, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(appContext, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun stopIntent(): PendingIntent =
        PendingIntent.getService(appContext, 0, WalkRecordingService.stopIntent(appContext), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    companion object {
        const val NOTIFICATION_ID = 4_001
        private const val CHANNEL_ID = "walk_recording"
    }
}
