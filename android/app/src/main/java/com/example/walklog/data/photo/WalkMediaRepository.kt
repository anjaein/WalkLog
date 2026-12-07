package com.example.walklog.data.photo

import android.content.ContentUris
import android.content.Context
import android.location.Geocoder
import android.net.Uri
import android.provider.MediaStore
import com.example.walklog.domain.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class LibraryPhoto(val id: Long, val uri: Uri, val takenAt: Long)
data class WalkAddress(val title: String, val address: String, val position: GeoPoint)

class WalkMediaRepository(context: Context) {
    private val appContext = context.applicationContext

    suspend fun photos(): Result<List<LibraryPhoto>> = withContext(Dispatchers.IO) {
        runCatching {
            val rows = mutableListOf<LibraryPhoto>()
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            appContext.contentResolver.query(collection,
                arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_ADDED),
                null, null, "${MediaStore.Images.Media.DATE_TAKEN} DESC")?.use { cursor ->
                while (cursor.moveToNext() && rows.size < 500) {
                    val id = cursor.getLong(0)
                    rows += LibraryPhoto(id, ContentUris.withAppendedId(collection, id),
                        cursor.getLong(1).takeIf { it > 0 } ?: cursor.getLong(2) * 1000)
                }
            }
            rows
        }
    }

    @Suppress("DEPRECATION")
    suspend fun addresses(query: String): Result<List<WalkAddress>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Geocoder.isPresent() || query.isBlank()) return@runCatching emptyList()
            Geocoder(appContext, Locale.KOREA).getFromLocationName(query.trim(), 8).orEmpty().map { address ->
                WalkAddress(address.featureName.orEmpty(), address.getAddressLine(0).orEmpty(),
                    GeoPoint(address.latitude, address.longitude))
            }
        }
    }
}
