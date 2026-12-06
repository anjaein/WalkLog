package com.example.walklog.data.recording

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.walklog.data.LocationPermissionException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal class ForegroundRecordingRepository(context: Context) : RecordingRepository {
    private val appContext = context.applicationContext
    internal val session = RecordingSession({ UUID.randomUUID().toString() }, System::currentTimeMillis, SystemClock::elapsedRealtime)
    override val state = session.state
    private var requestId = 0L
    private val store = WalkLocalStore(appContext)
    private val persistence = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        store.recording()?.let(session::restore)
        persistence.launch { state.collect { store.recording(it) } }
    }

    override fun start(): Result<Unit> {
        if (state.value.isRecording || state.value.isStarting) return Result.success(Unit)
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            session.pause(RecordingFailure.LOCATION_PERMISSION)
            return Result.failure(LocationPermissionException(SecurityException("Precise location required")))
        }
        session.requestStart()
        val token = ++requestId
        return try {
            ContextCompat.startForegroundService(appContext, Intent(appContext, RecordingService::class.java)
                .putExtra(RecordingService.EXTRA_REQUEST_ID, token))
            Result.success(Unit)
        } catch (e: Exception) {
            session.pause(RecordingFailure.START_FAILED)
            Result.failure(e)
        }
    }

    internal fun begin(token: Long): Boolean {
        if (token != requestId || !state.value.isStarting) return false
        session.start()
        return true
    }

    internal fun serviceDestroyed(token: Long) {
        if (token == requestId && (state.value.isRecording || state.value.isStarting)) {
            session.pause(RecordingFailure.INTERRUPTED)
        }
    }

    override fun pause() {
        requestId++
        session.pause()
        appContext.stopService(Intent(appContext, RecordingService::class.java))
    }

    override fun clear(sessionId: String): Boolean {
        if (state.value.sessionId != sessionId) return false
        pause()
        return session.clear(sessionId)
    }
}
