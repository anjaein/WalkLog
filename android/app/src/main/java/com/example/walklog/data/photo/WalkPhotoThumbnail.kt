package com.example.walklog.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val thumbnailReads = Semaphore(2)

internal suspend fun loadWalkPhotoThumbnail(context: Context, source: Uri, maxLongSide: Int = WALK_PHOTO_PREVIEW_SIZE): Bitmap? = thumbnailReads.withPermit {
    withContext(Dispatchers.IO) {
        try {
            when (source.scheme) {
                "content", "file" -> decodeThumbnail(maxLongSide) { options ->
                    context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
                }
                "https", "http" -> loadUploadedPhoto(source)?.let { bytes ->
                    decodeThumbnail(maxLongSide) { options -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
                }
                else -> null
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}

private inline fun decodeThumbnail(maxLongSide: Int, decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxLongSide)
    }
    return decode(options)
}

private fun loadUploadedPhoto(source: Uri): ByteArray? {
    val isStorageEmulator = source.scheme == "http" && source.host == "127.0.0.1" && source.port == 9199
    val isManagedStorage = source.scheme == "https" && source.host in setOf(
        "res.cloudinary.com",
        "firebasestorage.googleapis.com",
        "storage.googleapis.com",
    )
    if (!isStorageEmulator && !isManagedStorage) return null
    val connection = (URL(source.toString()).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5_000
        readTimeout = 5_000
        instanceFollowRedirects = false
    }
    return try {
        if (connection.responseCode == HttpURLConnection.HTTP_OK) {
            connection.inputStream.use { it.readUpTo(MAX_IMAGE_BYTES) }
        } else {
            null
        }
    } finally {
        connection.disconnect()
    }
}

private fun java.io.InputStream.readUpTo(maxBytes: Int): ByteArray? {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val length = read(buffer)
        if (length < 0) return output.toByteArray()
        if (output.size() + length > maxBytes) return null
        output.write(buffer, 0, length)
    }
}

private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
internal const val WALK_PHOTO_PREVIEW_SIZE = 320
