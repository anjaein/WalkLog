package com.example.walklog.data.recording

import com.example.walklog.data.firebase.logPhotoFromFirestore
import com.example.walklog.data.firebase.toFirestore
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import org.json.JSONArray
import org.json.JSONObject

data class DraftPhoto(val id: String, val uri: String, val photo: LogPhoto, val uploaded: Boolean)
data class WalkDraft(
    val sessionId: String?, val ownerId: String?, val start: Long?, val end: Long?,
    val rangeStart: Float, val rangeEnd: Float, val title: String, val text: String,
    val place: String, val visibility: Visibility, val photos: List<DraftPhoto>,
)

fun WalkLocalStore.draft(key: String): WalkDraft? = runCatching {
    val json = read(key) ?: return null
    WalkDraft(json.optString("session").takeIf(String::isNotBlank), json.optString("owner").takeIf(String::isNotBlank),
        json.optLong("start").takeIf { it > 0 }, json.optLong("end").takeIf { it > 0 },
        json.optDouble("from", 0.0).toFloat(), json.optDouble("to", 1.0).toFloat(),
        json.optString("title"), json.optString("text"), json.optString("place"),
        Visibility.entries.firstOrNull { it.name == json.optString("visibility") } ?: Visibility.PRIVATE,
        json.optJSONArray("photos")?.let { array -> (0 until array.length()).mapNotNull { i ->
            val item = array.getJSONObject(i)
            val photo = logPhotoFromFirestore(item.getJSONObject("photo").toMap()) ?: return@mapNotNull null
            DraftPhoto(item.getString("id"), item.getString("uri"), photo, item.optBoolean("uploaded"))
        } }.orEmpty())
}.getOrNull()

fun WalkLocalStore.draft(key: String, value: WalkDraft?) {
    if (value == null) { write(key, null); return }
    write(key, JSONObject().put("session", value.sessionId ?: "").put("owner", value.ownerId ?: "")
        .put("start", value.start ?: 0).put("end", value.end ?: 0).put("from", value.rangeStart).put("to", value.rangeEnd)
        .put("title", value.title).put("text", value.text).put("place", value.place).put("visibility", value.visibility.name)
        .put("photos", JSONArray().also { array -> value.photos.forEach { p ->
            array.put(JSONObject().put("id", p.id).put("uri", p.uri).put("uploaded", p.uploaded).put("photo", JSONObject(p.photo.toFirestore())))
        } }))
}
