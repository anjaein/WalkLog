package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import com.example.walklog.data.photo.photoKey
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile

/** 기록에 넣은 사진. Android Uri 를 쓰지 않아 JVM 테스트에서 다룰 수 있게 주소를 문자열로 둔다. */
internal data class StoredPhoto(
    val uri: String,
    val takenAt: Long?,
    val lat: Double?,
    val lng: Double?,
    /** 기록 중 지도에서 코스 위에 놓은 시각. */
    val placedAt: Long? = null,
)

/**
 * [uris]와 같은 사진(주소 모양이 달라도 [photoKey]가 같으면)의 놓은 시각을 [placedAt]으로 바꾸고, [fresh] 중 아직 없는 사진을 뒤에 붙인다.
 */
internal fun List<StoredPhoto>.withPlacedAt(uris: Collection<String>, placedAt: Long, fresh: List<StoredPhoto> = emptyList()): List<StoredPhoto> {
    val keys = uris.mapTo(HashSet(), ::photoKey)
    val moved = map { if (photoKey(it.uri) in keys) it.copy(placedAt = placedAt) else it }
    val known = moved.mapTo(HashSet()) { photoKey(it.uri) }
    return moved + fresh.filter { known.add(photoKey(it.uri)) }
}

internal class StoredDay(val points: List<RoutePoint>, val photos: List<StoredPhoto>)

/**
 * 하루치 기록을 [root]/yyyy-MM-dd/ 폴더 하나에 둔다.
 * - points.txt: GPS 점 한 줄씩. 4초마다 한 줄만 덧붙여서 점마다 드는 비용이 작고, 앱이 죽어도 그때까지의 점이 남는다.
 * - photos.txt: 사진 한 줄씩. 통째로 다시 써서 임시 파일을 바꿔 끼운다. 놓은 시각이 없던 때의 줄도 읽는다.
 * 읽다가 깨진 줄은 건너뛴다.
 */
internal class RecordingStorage(private val root: File) {

    fun read(dayKey: String): StoredDay {
        val dir = File(root, dayKey)
        return StoredDay(
            points = readLines(File(dir, POINTS_FILE)).mapNotNull(::decodePoint),
            photos = readLines(File(dir, PHOTOS_FILE)).mapNotNull(::decodePhoto),
        )
    }

    fun writePhotos(dayKey: String, photos: List<StoredPhoto>) {
        val dir = dayDir(dayKey)
        val target = File(dir, PHOTOS_FILE)
        val temp = File(dir, "$PHOTOS_FILE.tmp")
        FileOutputStream(temp).use { out ->
            out.write(photos.joinToString("") { encodePhoto(it) + "\n" }.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Cannot replace $target")
        }
    }

    fun openPointAppender(dayKey: String): PointAppender = PointAppender(File(dayDir(dayKey), POINTS_FILE))

    /** [oldestKeptKey]보다 오래된 날 폴더를 지우고, 지운 날에 있던 사진을 돌려준다(읽기 권한을 놓아 주려고). */
    fun deleteDaysBefore(oldestKeptKey: String): List<StoredPhoto> = deleteDays { it < oldestKeptKey }

    /**
     * 하루 기록(점 · 사진 목록)을 통째로 지우고, 그날 있던 사진을 돌려준다(읽기 권한을 놓아 주려고).
     * 사진 목록은 갤러리 주소만 적어 둔 것이라 원본 사진은 건드리지 않는다. [markClearPending] 표시는 건드리지 않는다.
     */
    fun deleteDay(dayKey: String): List<StoredPhoto> = deleteDays { it == dayKey }

    /**
     * 모든 날을 지워야 한다고 [root]에 적어 둔다. 지우기를 마치기 전에 앱이 죽거나 일부를 못 지워도
     * 표시가 남아 있으니, 다음에 읽을 때 다시 지우고 그래도 남으면 기록을 읽지 않는다.
     */
    fun markClearPending() {
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create $root")
        File(root, CLEAR_PENDING_FILE).createNewFile()
    }

    fun isClearPending(): Boolean = File(root, CLEAR_PENDING_FILE).exists()

    /** 모든 날 폴더를 지우고, 지운 날에 있던 사진을 돌려준다(읽기 권한을 놓아 주려고). 날 폴더가 하나도 남지 않았을 때에만 [markClearPending] 표시를 내린다. */
    fun deleteAllDays(): List<StoredPhoto> {
        val photos = deleteDays { true }
        if (dayDirs().isEmpty()) File(root, CLEAR_PENDING_FILE).delete()
        return photos
    }

    private fun deleteDays(shouldDelete: (String) -> Boolean): List<StoredPhoto> {
        val old = dayDirs().filter { shouldDelete(it.name) }
        return old.flatMap { dir ->
            // 사진 목록을 못 읽어도 폴더는 지운다. 그 사진의 읽기 권한만 남는다
            val photos = try {
                readLines(File(dir, PHOTOS_FILE)).mapNotNull(::decodePhoto)
            } catch (e: IOException) {
                emptyList()
            }
            dir.deleteRecursively()
            photos
        }
    }

    private fun dayDirs(): List<File> = root.listFiles().orEmpty().filter { it.isDirectory && isDayKey(it.name) }

    private fun dayDir(dayKey: String): File {
        val dir = File(root, dayKey)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create $dir")
        return dir
    }

    private fun readLines(file: File): List<String> = if (file.isFile) file.readLines(Charsets.UTF_8) else emptyList()

    private companion object {
        const val POINTS_FILE = "points.txt"
        const val PHOTOS_FILE = "photos.txt"
        const val CLEAR_PENDING_FILE = "clear-pending"
    }
}

internal class PointAppender(file: File) : Closeable {
    private val out: FileOutputStream

    init {
        // 앱이 쓰는 도중에 죽으면 마지막 줄이 줄바꿈 없이 끝날 수 있다. 그 뒤에 바로 붙이면 새 점까지 깨지므로 줄을 먼저 끊는다
        val needsNewline = file.isFile && file.length() > 0 && RandomAccessFile(file, "r").use { raf ->
            raf.seek(raf.length() - 1)
            raf.read() != '\n'.code
        }
        out = FileOutputStream(file, true)
        if (needsNewline) out.write('\n'.code)
    }

    // 버퍼 없이 바로 써서 프로세스가 죽어도 쓴 점은 남는다
    fun append(point: RoutePoint) = out.write((encodePoint(point) + "\n").toByteArray(Charsets.UTF_8))

    override fun close() = out.close()
}

internal fun encodePoint(point: RoutePoint): String =
    listOf(point.lat, point.lng, point.recordedAt, point.segment, point.accuracyMeters ?: "").joinToString(",")

internal fun decodePoint(line: String): RoutePoint? {
    val parts = line.split(',')
    if (parts.size != 5) return null
    val lat = parts[0].toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
    val lng = parts[1].toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
    val recordedAt = parts[2].toLongOrNull() ?: return null
    val segment = parts[3].toIntOrNull() ?: return null
    val accuracy = parts[4].ifEmpty { null }?.let { it.toDoubleOrNull() ?: return null }
    return RoutePoint(lat, lng, recordedAt, segment, accuracy)
}

// 주소는 맨 뒤에 둬서 주소 안의 구분 문자와 섞이지 않게 한다. content 주소에는 줄바꿈이 들어가지 않는다.
// 놓은 시각이 생기기 전 줄은 '찍은 시각 · 위도 · 경도 · 주소' 네 칸이다. 주소에 탭이 들어갈 수 있어 칸 수로는 둘을 가를 수 없어서,
// 새 줄은 숫자가 아닌 머리표로 시작한다
internal fun encodePhoto(photo: StoredPhoto): String =
    listOf(PHOTO_LINE_V2, photo.takenAt ?: "", photo.lat ?: "", photo.lng ?: "", photo.placedAt ?: "", photo.uri).joinToString("\t")

internal fun decodePhoto(line: String): StoredPhoto? {
    val v2 = line.startsWith("$PHOTO_LINE_V2\t")
    val fields = if (v2) 5 else 4
    val parts = (if (v2) line.substringAfter('\t') else line).split('\t', limit = fields)
    if (parts.size != fields || parts.last().isEmpty()) return null
    val takenAt = parts[0].ifEmpty { null }?.let { it.toLongOrNull() ?: return null }
    val lat = parts[1].ifEmpty { null }?.let { it.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null }
    val lng = parts[2].ifEmpty { null }?.let { it.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null }
    // 놓은 시각만 깨졌으면 사진은 남긴다. 줄을 버리면 이 사진의 읽기 권한을 놓아 줄 길도 없어진다
    val placedAt = if (v2) parts[3].toLongOrNull() else null
    return StoredPhoto(parts.last(), takenAt, lat, lng, placedAt)
}

private const val PHOTO_LINE_V2 = "v2"
