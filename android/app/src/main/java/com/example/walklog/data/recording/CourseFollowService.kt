package com.example.walklog.data.recording

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.walklog.MainActivity
import com.example.walklog.R
import com.example.walklog.WalkLogApplication
import com.example.walklog.data.model.toGeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class CourseFollowService : Service() {
    private val container get() = (application as WalkLogApplication).container
    private val repository get() = container.courseFollowRepository as ForegroundCourseFollowRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collection: Job? = null
    private var generation = -1L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            repository.state.value.courseId?.let(repository::pause)
            stopSelf(); return START_NOT_STICKY
        }
        val course = repository.course
        if (course == null || !repository.state.value.tracking) { stopSelf(); return START_NOT_STICKY }
        generation = repository.generation
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.follow_notification_title), NotificationManager.IMPORTANCE_LOW))
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_OPEN_FOLLOW, course.sourceLogId)
        val close = PendingIntent.getService(this, 31, Intent(this, CourseFollowService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_recording_notification)
            .setContentTitle(getString(R.string.follow_notification_title)).setContentText(course.title)
            .setContentIntent(PendingIntent.getActivity(this, 31, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setOngoing(true).setSilent(true).addAction(0, getString(R.string.link_stop_walking), close).build()
        try {
            ServiceCompat.startForeground(this, 31, notification, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
            collection?.cancel()
            collection = scope.launch {
                try {
                    container.locationRepository.locationUpdates().collect { fix ->
                        if (fix.accuracyMeters == null || fix.accuracyMeters in 0.0..30.0) fix.toGeoPoint()?.let(repository::accept)
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { repository.interrupt(); stopSelf() }
            }
        } catch (_: Exception) { repository.interrupt(); stopSelf() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (generation == repository.generation && repository.state.value.tracking) repository.interrupt()
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    private companion object {
        const val CHANNEL = "course_follow"
        const val STOP = "com.example.walklog.STOP_FOLLOW"
    }
}
