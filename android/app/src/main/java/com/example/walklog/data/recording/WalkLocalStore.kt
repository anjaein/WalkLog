package com.example.walklog.data.recording

import android.content.Context
import android.util.AtomicFile
import com.example.walklog.data.firebase.toFirestore
import com.example.walklog.data.firebase.walkLogFromFirestore
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.model.toLogRoute
import com.example.walklog.data.model.toWalkRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 쓰기 순서를 유지하고, 완료된 임시 파일만 교체해 종료 중인 기록도 복구한다. */
class WalkLocalStore(context: Context) {
    private val directory = File(context.filesDir, "walk-drafts").apply { mkdirs() }
    private val writes = Channel<Pair<String, String?>>(Channel.UNLIMITED)
    private val pending = mutableMapOf<String, String?>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            for ((key, value) in writes) {
                val file = atomic(key)
                if (value == null) file.delete() else {
                    var stream: java.io.FileOutputStream? = null
                    try {
                        stream = file.startWrite()
                        stream.write(value.toByteArray(Charsets.UTF_8))
                        file.finishWrite(stream)
                    } catch (_: java.io.IOException) { file.failWrite(stream) }
                }
            }
        }
    }

    fun read(key: String): JSONObject? = runCatching {
        synchronized(pending) {
            if (pending.containsKey(key)) return pending[key]?.let(::JSONObject)
        }
        atomic(key).openRead().bufferedReader().use { JSONObject(it.readText()) }
    }.getOrNull()

    fun write(key: String, value: JSONObject?) {
        val snapshot = value?.toString()
        synchronized(pending) { pending[key] = snapshot }
        writes.trySend(key to snapshot)
    }

    private fun atomic(key: String) = AtomicFile(File(directory, key.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".json"))

    fun recording(): RecordingState? {
        val data = read("recording") ?: return null
        val log = walkLogFromFirestore("draft", data.getJSONObject("log").toMap()) ?: return null
        return RecordingState(
            sessionId = data.optString("id").takeIf(String::isNotBlank),
            startedAtMillis = data.optLong("started").takeIf { it > 0 },
            elapsedMillis = data.optLong("elapsed"), route = log.toWalkRoute(),
            failure = if (data.optBoolean("active")) RecordingFailure.INTERRUPTED else null,
        )
    }

    fun recording(state: RecordingState) {
        if (state.sessionId == null) { write("recording", null); return }
        val log = WalkLog(authorId = "", title = "", startedAt = 0, endedAt = 0,
            minutes = 0, distanceKm = 0.0, place = "", visibility = Visibility.PRIVATE, route = state.route.toLogRoute())
        write("recording", JSONObject().put("id", state.sessionId).put("started", state.startedAtMillis)
            .put("elapsed", state.elapsedMillis).put("active", state.isRecording).put("log", JSONObject(log.toFirestore())))
    }
}

internal fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { key -> jsonValue(get(key)) }
private fun jsonValue(value: Any?): Any? = when (value) {
    JSONObject.NULL -> null
    is JSONObject -> value.toMap()
    is JSONArray -> (0 until value.length()).map { jsonValue(value.get(it)) }
    else -> value
}
