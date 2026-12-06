package com.example.walklog.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.walklog.data.photo.loadWalkPhotoThumbnail
import com.example.walklog.data.photo.WALK_PHOTO_PREVIEW_SIZE
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
internal fun WalkPhotoThumbnail(
    source: Uri, description: String, modifier: Modifier = Modifier,
    shape: Shape = WalkLogTheme.shapes.card,
    resolution: Int = WALK_PHOTO_PREVIEW_SIZE,
) {
    val bitmap = rememberWalkPhotoBitmap(source, resolution)
    Box(modifier.clip(shape).background(WalkLogTheme.colors.hairline)) {
        bitmap?.let {
            Image(it.asImageBitmap(), description, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
internal fun rememberWalkPhotoBitmap(source: Uri?, resolution: Int = WALK_PHOTO_PREVIEW_SIZE): Bitmap? {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState<Bitmap?>(null, source, resolution) {
        value = null
        value = source?.let { loadWalkPhotoThumbnail(context, it, resolution) }
    }
    return bitmap
}
