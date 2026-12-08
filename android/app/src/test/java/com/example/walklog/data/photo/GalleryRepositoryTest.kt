package com.example.walklog.data.photo

import android.Manifest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GalleryRepositoryTest {

    @Test
    fun permissions_perAndroidVersion() {
        val location = Manifest.permission.ACCESS_MEDIA_LOCATION
        assertArrayEquals(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), galleryPermissions(28))
        assertArrayEquals(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, location), galleryPermissions(32))
        assertArrayEquals(arrayOf(Manifest.permission.READ_MEDIA_IMAGES, location), galleryPermissions(33))
        assertArrayEquals(
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED, location),
            galleryPermissions(34),
        )
    }

    @Test
    fun access_fullPartialOrNone() {
        val partialOnly = setOf(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertEquals(GalleryAccess.PARTIAL, galleryAccessOf(34) { it in partialOnly })
        assertEquals(GalleryAccess.FULL, galleryAccessOf(34) { it in partialOnly + Manifest.permission.READ_MEDIA_IMAGES })
        assertEquals(GalleryAccess.NONE, galleryAccessOf(34) { false })
        assertEquals(GalleryAccess.FULL, galleryAccessOf(33) { it == Manifest.permission.READ_MEDIA_IMAGES })
        // 13 아래에서 새 권한 이름은 의미가 없다
        assertEquals(GalleryAccess.NONE, galleryAccessOf(32) { it == Manifest.permission.READ_MEDIA_IMAGES })
        assertEquals(GalleryAccess.FULL, galleryAccessOf(32) { it == Manifest.permission.READ_EXTERNAL_STORAGE })
    }

    @Test
    fun photoKey_pickerAndGalleryUrisOfOnePhotoMatch() {
        val picker = photoKey("content://media/picker/0/com.android.providers.media.photopicker/media/1000000034")
        assertEquals(picker, photoKey("content://media/external/images/media/1000000034"))
        assertEquals(picker, photoKey("content://media/external_primary/images/media/1000000034?requireOriginal=1"))
        assertEquals(picker, photoKey("content://media/picker_get_content/0/com.android.providers.media.photopicker/media/1000000034"))
    }

    @Test
    fun photoKey_otherUrisStayAsTheyAre() {
        assertNotEquals(photoKey("content://media/external/images/media/12"), photoKey("content://media/external/images/media/13"))
        assertEquals("https://example.com/a/12", photoKey("https://example.com/a/12"))
        assertEquals("content://other.provider/images/12", photoKey("content://other.provider/images/12"))
        assertEquals("content://media/external/images/media", photoKey("content://media/external/images/media"))
    }
}
