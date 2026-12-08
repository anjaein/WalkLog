package com.example.walklog.data.photo

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.walklog.data.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class MediaStoreGalleryRepository(context: Context) : GalleryRepository {
    private val appContext = context.applicationContext

    override fun access(): GalleryAccess = galleryAccessOf(Build.VERSION.SDK_INT) {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun canReadPhotoLocation(): Boolean = mediaLocationPermissions().all {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun photosTakenBetween(fromMillis: Long, toMillis: Long): Result<List<GalleryPhoto>> = suspendRunCatching {
        if (access() == GalleryAccess.NONE) return@suspendRunCatching emptyList()
        withContext(Dispatchers.IO) { query(fromMillis, toMillis) }
    }

    private suspend fun query(fromMillis: Long, toMillis: Long): List<GalleryPhoto> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID, DATE_TAKEN, DATE_ADDED)
        // 찍은 시각이 없는 사진은 사진첩에 들어온 시각으로 본다. DATE_ADDED 는 초 단위다
        val selection = "($DATE_TAKEN >= ? AND $DATE_TAKEN < ?) OR ($DATE_TAKEN IS NULL AND $DATE_ADDED >= ? AND $DATE_ADDED < ?)"
        val args = arrayOf(fromMillis, toMillis, ceilSeconds(fromMillis), ceilSeconds(toMillis)).map(Long::toString).toTypedArray()
        val photos = mutableListOf<GalleryPhoto>()
        appContext.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenColumn = cursor.getColumnIndexOrThrow(DATE_TAKEN)
            val addedColumn = cursor.getColumnIndexOrThrow(DATE_ADDED)
            while (cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                val takenAt = if (cursor.isNull(takenColumn)) cursor.getLong(addedColumn) * 1000 else cursor.getLong(takenColumn)
                photos += GalleryPhoto(uri, takenAt)
            }
        }
        return photos
    }

    private fun ceilSeconds(millis: Long): Long = (millis + 999) / 1000

    private companion object {
        // MediaColumns.DATE_TAKEN 은 10부터 있어서, 9 이하에서도 같은 열 이름인 ImageColumns 쪽을 쓴다
        @Suppress("DEPRECATION")
        const val DATE_TAKEN = MediaStore.Images.ImageColumns.DATE_TAKEN
        const val DATE_ADDED = MediaStore.MediaColumns.DATE_ADDED
    }
}
