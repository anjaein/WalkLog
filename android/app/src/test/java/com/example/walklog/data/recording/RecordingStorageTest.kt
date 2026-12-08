package com.example.walklog.data.recording

import com.example.walklog.data.model.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RecordingStorageTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val root by lazy { folder.newFolder("recording") }
    private val storage by lazy { RecordingStorage(root) }

    @Test
    fun appendedPoints_areReadBackInOrder() {
        val points = listOf(
            RoutePoint(37.556, 126.901, 1_000L, segment = 0, accuracyMeters = 4.5),
            RoutePoint(37.557, 126.902, 5_000L, segment = 0),
            RoutePoint(-33.8, 151.2, 9_000L, segment = 1, accuracyMeters = 12.0),
        )
        storage.openPointAppender("2026-12-08").use { appender -> points.forEach(appender::append) }

        assertEquals(points, storage.read("2026-12-08").points)
    }

    @Test
    fun missingDay_isEmpty() {
        val day = storage.read("2026-12-08")
        assertTrue(day.points.isEmpty())
        assertTrue(day.photos.isEmpty())
    }

    @Test
    fun lineCutOffByKill_isSkippedAndNextPointSurvives() {
        val first = RoutePoint(37.5, 127.0, 1_000L)
        storage.openPointAppender("2026-12-08").use { it.append(first) }
        File(root, "2026-12-08/points.txt").appendText("37.51,127.0")

        val next = RoutePoint(37.52, 127.0, 9_000L, segment = 1)
        storage.openPointAppender("2026-12-08").use { it.append(next) }

        assertEquals(listOf(first, next), storage.read("2026-12-08").points)
    }

    @Test
    fun decodePoint_rejectsBrokenLines() {
        assertNull(decodePoint(""))
        assertNull(decodePoint("37.5,127.0,abc,0,"))
        assertNull(decodePoint("NaN,127.0,1000,0,"))
        assertNull(decodePoint("37.5,127.0,1000,0,x"))
        assertNull(decodePoint("37.5,127.0,1000,0,,extra"))
        assertEquals(RoutePoint(37.5, 127.0, 1000L, 2, null), decodePoint("37.5,127.0,1000,2,"))
    }

    @Test
    fun photos_areReplacedWhole() {
        val first = listOf(
            StoredPhoto("content://media/picker/0/com.android.providers.media.photopicker/media/1000", 1_000L, 37.5, 127.0),
            StoredPhoto("content://com.example/photo%20with%09tab", null, null, null),
        )
        storage.writePhotos("2026-12-08", first)
        assertEquals(first, storage.read("2026-12-08").photos)

        storage.writePhotos("2026-12-08", first.drop(1))
        assertEquals(first.drop(1), storage.read("2026-12-08").photos)
        assertFalse(File(root, "2026-12-08/photos.txt.tmp").exists())
    }

    @Test
    fun deleteDay_removesPointsAndPhotosAndReturnsPhotos() {
        val photo = StoredPhoto("content://media/picker/0/com.android.providers.media.photopicker/media/1000", 1_000L, 37.5, 127.0)
        storage.openPointAppender("2026-12-08").use { it.append(RoutePoint(37.5, 127.0, 1_000L)) }
        storage.writePhotos("2026-12-08", listOf(photo))
        storage.writePhotos("2026-12-07", listOf(photo))

        assertEquals(listOf(photo), storage.deleteDay("2026-12-08"))

        val day = storage.read("2026-12-08")
        assertTrue(day.points.isEmpty())
        assertTrue(day.photos.isEmpty())
        assertEquals(listOf(photo), storage.read("2026-12-07").photos)
    }

    @Test
    fun deleteDay_ignoresMissingDayAndNonDayKeys() {
        storage.writePhotos("2026-12-07", emptyList())
        assertTrue(storage.deleteDay("2026-12-08").isEmpty())
        assertTrue(storage.deleteDay("").isEmpty())
        assertTrue(File(root, "2026-12-07").isDirectory)
    }

    @Test
    fun decodePhoto_keepsTabsInsideAddress() {
        val photo = StoredPhoto("content://a/b\tc", 5L, null, 127.0)
        assertEquals(photo, decodePhoto(encodePhoto(photo)))
        assertNull(decodePhoto("1\t2\t3"))
        assertNull(decodePhoto("x\t\t\tcontent://a"))
    }

    @Test
    fun photos_withAndWithoutPlacedTime_roundTrip() {
        val photos = listOf(
            StoredPhoto("content://media/external/images/media/7", 1_000L, 37.5, 127.0, placedAt = 4_000L),
            StoredPhoto("content://media/external/images/media/8", 2_000L, null, null),
            StoredPhoto("content://com.example/photo%20with%09tab\tand tab", null, null, null, placedAt = 9_000L),
        )
        storage.writePhotos("2026-12-08", photos)

        assertEquals(photos, storage.read("2026-12-08").photos)
    }

    @Test
    fun photosWrittenBeforePlacedTime_stillLoad() {
        File(root, "2026-12-08").mkdirs()
        File(root, "2026-12-08/photos.txt").writeText(
            "1000\t37.5\t127.0\tcontent://media/external/images/media/7\n" +
                "\t\t\tcontent://a/b\tc\n",
        )

        assertEquals(
            listOf(
                StoredPhoto("content://media/external/images/media/7", 1_000L, 37.5, 127.0, placedAt = null),
                StoredPhoto("content://a/b\tc", null, null, null, placedAt = null),
            ),
            storage.read("2026-12-08").photos,
        )
    }

    @Test
    fun decodePhoto_keepsPhotoWithBrokenPlacedTime() {
        assertEquals(StoredPhoto("content://a", 1L, null, null, null), decodePhoto("v2\t1\t\t\tsoon\tcontent://a"))
        assertNull(decodePhoto("v2\t1\t\t\t5"))
        assertEquals(StoredPhoto("content://a", 1L, null, null, 5L), decodePhoto("v2\t1\t\t\t5\tcontent://a"))
    }

    @Test
    fun brokenPlacedTime_stillLoadsThePhoto() {
        File(root, "2026-12-08").mkdirs()
        File(root, "2026-12-08/photos.txt").writeText("v2\t1000\t37.5\t127.0\t12x\tcontent://media/external/images/media/7\n")

        assertEquals(
            listOf(StoredPhoto("content://media/external/images/media/7", 1_000L, 37.5, 127.0, placedAt = null)),
            storage.read("2026-12-08").photos,
        )
    }

    @Test
    fun deleteDaysBefore_keepsYesterdayTodayAndFuture() {
        listOf("2026-12-05", "2026-12-06", "2026-12-07", "2026-12-08", "2026-12-20").forEach { key ->
            storage.writePhotos(key, listOf(StoredPhoto("content://photo/$key", null, null, null)))
        }
        File(root, "notes").mkdirs()

        val released = storage.deleteDaysBefore("2026-12-07")

        assertEquals(setOf("content://photo/2026-12-05", "content://photo/2026-12-06"), released.map { it.uri }.toSet())
        assertEquals(
            setOf("2026-12-07", "2026-12-08", "2026-12-20", "notes"),
            root.listFiles().orEmpty().map { it.name }.toSet(),
        )
    }

    @Test
    fun deleteAllDays_removesEveryDayWithPointsAndPhotos() {
        listOf("2026-12-07", "2026-12-08").forEach { key ->
            storage.writePhotos(key, listOf(StoredPhoto("content://photo/$key", null, null, null)))
        }
        storage.openPointAppender("2026-12-08").use { it.append(RoutePoint(37.556, 126.901, 1_000L, segment = 0)) }
        File(root, "notes").mkdirs()

        val released = storage.deleteAllDays()

        assertEquals(setOf("content://photo/2026-12-07", "content://photo/2026-12-08"), released.map { it.uri }.toSet())
        assertEquals(setOf("notes"), root.listFiles().orEmpty().map { it.name }.toSet())
        assertTrue(storage.read("2026-12-08").points.isEmpty())
    }

    @Test
    fun clearPending_staysUntilEveryDayIsDeleted() {
        val storage = RecordingStorage(File(folder.root, "fresh"))
        storage.markClearPending()
        assertTrue(storage.isClearPending())
        storage.openPointAppender("2026-12-08").use { it.append(RoutePoint(37.556, 126.901, 1_000L, segment = 0)) }

        storage.deleteAllDays()

        assertFalse(storage.isClearPending())
        assertTrue(storage.read("2026-12-08").points.isEmpty())
    }

    @Test
    fun clearPending_isNotADayAndSurvivesFailedDelete() {
        storage.openPointAppender("2026-12-08").use { it.append(RoutePoint(37.556, 126.901, 1_000L, segment = 0)) }
        storage.markClearPending()
        val day = File(root, "2026-12-08")
        day.setWritable(false)
        try {
            // root 로 돌면 쓰기 막기가 듣지 않아 지우기가 실패하지 않는다
            assumeFalse(day.canWrite())

            storage.deleteAllDays()

            assertTrue(storage.isClearPending())
            assertTrue(day.isDirectory)
        } finally {
            day.setWritable(true)
        }

        storage.deleteAllDays()

        assertFalse(storage.isClearPending())
        assertTrue(root.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun placedAt_movesSamePhotoByKeyAndAttachesOnlyNewOnes() {
        val stored = StoredPhoto("content://media/external/images/media/7", 1_000L, null, null)
        val other = StoredPhoto("content://media/external/images/media/8", 2_000L, 37.5, 126.9)
        val samePicked = StoredPhoto("content://media/picker/0/com.android.providers.media.photopicker/media/7", 1_000L, null, null, 9_000L)
        val fresh = StoredPhoto("content://media/external/images/media/9", null, null, null, 9_000L)

        val placed = listOf(stored, other).withPlacedAt(
            listOf(samePicked.uri, fresh.uri), 9_000L, fresh = listOf(samePicked, fresh),
        )

        assertEquals(listOf(stored.copy(placedAt = 9_000L), other, fresh), placed)
    }

    @Test
    fun placedAt_writtenPhotosAreReadBack() {
        val photos = listOf(StoredPhoto("content://media/external/images/media/7", 1_000L, null, null)).withPlacedAt(
            listOf("content://media/external/images/media/7"), 5_000L,
        )
        storage.writePhotos("2026-12-08", photos)

        assertEquals(5_000L, storage.read("2026-12-08").photos.single().placedAt)
    }
}
