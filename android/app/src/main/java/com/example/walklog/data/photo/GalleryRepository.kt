package com.example.walklog.data.photo

import android.Manifest
import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build

/** 기기 사진첩에 있는 사진 한 장. [takenAt]은 찍은 시각(epoch 밀리초). */
data class GalleryPhoto(val uri: Uri, val takenAt: Long)

/** 사진첩을 얼마나 읽을 수 있는지. 14부터 '일부 사진만 허용'을 고르면 [PARTIAL]이다. */
enum class GalleryAccess { NONE, PARTIAL, FULL }

/**
 * 기기 사진첩(MediaStore). 화면 · ViewModel 이 MediaStore 를 직접 부르지 않게 이 뒤로 숨긴다.
 * 권한을 묻는 시스템 창은 Activity 가 있어야 해서 화면이 [galleryPermissions] 로 띄운다.
 */
interface GalleryRepository {
    fun access(): GalleryAccess

    /** 사진의 찍은 위치(EXIF GPS)를 읽을 수 있는지. 10부터는 [Manifest.permission.ACCESS_MEDIA_LOCATION]이 있어야 한다. */
    fun canReadPhotoLocation(): Boolean

    /**
     * [fromMillis] 이상 [toMillis] 미만에 찍은 사진. 찍은 시각이 없는 사진은 사진첩에 들어온 시각으로 본다.
     * 권한이 없으면 빈 목록. 순서는 정하지 않는다.
     */
    suspend fun photosTakenBetween(fromMillis: Long, toMillis: Long): Result<List<GalleryPhoto>>
}

/**
 * 같은 사진인지 가르는 열쇠. 시스템 사진 선택 창이 준 주소(content://media/picker/…/ID)와 사진첩 주소(content://media/external/images/media/ID)는
 * 모양이 달라도 끝의 MediaStore 번호가 같으면 같은 사진이다. 그 밖의 주소는 주소 그대로를 열쇠로 쓴다.
 */
fun photoKey(uri: String): String {
    if (!uri.startsWith(MEDIA_URI_PREFIX)) return uri
    val path = uri.substringBefore('?').substringBefore('#')
    val id = path.substringAfterLast('/')
    return if (id.isNotEmpty() && id.all(Char::isDigit)) "media:$id" else uri
}

fun Uri.photoKey(): String = photoKey(toString())

private const val MEDIA_URI_PREFIX = "content://media/"

/**
 * 사진첩을 읽으려고 물어볼 권한. 14부터는 '일부 사진만 허용'을 고를 수 있게 함께 묻는다.
 * 사진 위치 권한은 따로 창이 뜨지 않고 사진 권한을 받으면 함께 받는다. 거부돼도 위치만 비고 사진은 읽힌다.
 */
// 버전은 sdkInt 로 가르는데, Lint 는 SDK_INT 비교만 알아본다
@SuppressLint("InlinedApi")
fun galleryPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> = when {
    sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    sdkInt >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
} + mediaLocationPermissions(sdkInt)

/** 사진의 찍은 위치를 읽으려고 사진 권한과 함께 물을 권한. 9 이하는 없다. */
@SuppressLint("InlinedApi")
fun mediaLocationPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> =
    if (sdkInt >= Build.VERSION_CODES.Q) arrayOf(Manifest.permission.ACCESS_MEDIA_LOCATION) else emptyArray()

/** 받은 권한으로 사진첩 접근 정도를 정한다. */
fun galleryAccessOf(sdkInt: Int, isGranted: (String) -> Boolean): GalleryAccess = when {
    sdkInt >= Build.VERSION_CODES.TIRAMISU && isGranted(Manifest.permission.READ_MEDIA_IMAGES) -> GalleryAccess.FULL
    sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> GalleryAccess.PARTIAL
    sdkInt < Build.VERSION_CODES.TIRAMISU && isGranted(Manifest.permission.READ_EXTERNAL_STORAGE) -> GalleryAccess.FULL
    else -> GalleryAccess.NONE
}
