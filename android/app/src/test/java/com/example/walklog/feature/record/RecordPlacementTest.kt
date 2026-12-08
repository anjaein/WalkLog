package com.example.walklog.feature.record

import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.photo.PhotoMetadata
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.cleanGpsRoute
import com.example.walklog.domain.placePhotos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordPlacementTest {
    private fun at(east: Double, north: Double = 0.0) = GeoPoint(37.5 + north / 111_195.0, 127.0 + east / 88_200.0)

    // 0초에서 100초까지 동쪽으로 100m (초당 1m, 기록 간격 10초)
    private val route = cleanGpsRoute((0..10).map { RoutePoint(at(it * 10.0), it * 10_000L) })

    @Test
    fun placedTime_winsOverPhotoLocationAndTime() {
        // 찍은 곳은 코스에서 1km 떨어졌고 찍은 시각도 고른 시간 밖이다
        val far = PhotoMetadata(at(50.0, 1_000.0).latitude, at(50.0, 1_000.0).longitude, 500_000L)

        val unplaced = placePhotos(route, listOf(recordWalkPhoto("a", far, placedAt = null)))
        val placed = placePhotos(route, listOf(recordWalkPhoto("a", far, placedAt = 30_000L)))

        assertEquals(1, unplaced.unplacedPhotos.size)
        assertEquals(1, placed.pins.size)
        assertTrue(distanceTo(placed.pins.single().position, at(30.0)) < 0.5)
    }

    @Test
    fun withoutPlacedTime_photoUsesItsOwnTimeAndLocation() {
        val metadata = PhotoMetadata(at(70.0, 5.0).latitude, at(70.0, 5.0).longitude, 20_000L)

        val photo = recordWalkPhoto("a", metadata, placedAt = null)

        assertEquals(20_000L, photo.capturedAtMillis)
        assertEquals(at(70.0, 5.0), photo.position)
    }

    @Test
    fun savedPhoto_keepsThePlacedSpotOnTheRoute() {
        val uploaded = LogPhoto(url = "u", lat = 10.0, lng = 10.0, takenAt = 1L)

        val saved = uploaded.placedOn(route, 40_000L)

        assertEquals(40_000L, saved.takenAt)
        assertTrue(distanceTo(GeoPoint(checkNotNull(saved.lat), checkNotNull(saved.lng)), at(40.0)) < 0.5)
    }

    @Test
    fun savedPhoto_placedOutsideTheRouteHasNoPinLikeStepTwo() {
        // 놓은 뒤 ①에서 시간을 줄여 놓은 시각이 코스 밖이 됐다
        val uploaded = LogPhoto(url = "u", lat = at(50.0).latitude, lng = at(50.0).longitude, takenAt = 1L)
        val shorter = route.cut(0L, 50_000L)

        val saved = uploaded.placedOn(shorter, 80_000L)

        assertEquals(80_000L, saved.takenAt)
        assertNull(saved.lat)
        assertNull(saved.lng)
        val shown = placePhotos(shorter, listOf(recordWalkPhoto("a", PhotoMetadata(null, null, null), placedAt = 80_000L)))
        assertEquals(1, shown.unplacedPhotos.size)
    }

    @Test
    fun savedPhoto_withoutPlacedTimeIsUntouched() {
        val uploaded = LogPhoto(url = "u", lat = 10.0, lng = 10.0, takenAt = 1L)

        assertSame(uploaded, uploaded.placedOn(route, null))
        assertNull(LogPhoto(url = "u").placedOn(route, null).takenAt)
    }

    // android.net.Uri 는 JVM 테스트에서 만들 수 없어서 RecordPhotoDraft 대신 같은 규칙으로 만든 WalkPhoto 로 본다
    @Test
    fun newLog_keepsOnlyPhotosPinnedOnTheRoute() {
        val photos = listOf(
            recordWalkPhoto("on", PhotoMetadata(at(20.0).latitude, at(20.0).longitude, 20_000L), placedAt = null),
            recordWalkPhoto("none", PhotoMetadata(null, null, null), placedAt = null),
            recordWalkPhoto("far", PhotoMetadata(at(50.0, 1_000.0).latitude, at(50.0, 1_000.0).longitude, 50_000L), placedAt = null),
            recordWalkPhoto("late", PhotoMetadata(null, null, 500_000L), placedAt = null),
            recordWalkPhoto("placed", PhotoMetadata(null, null, null), placedAt = 60_000L),
        )

        val logged = logPhotos(photos, placePhotos(route, photos), editing = false, WalkPhoto::id)

        assertEquals(listOf("on", "placed"), logged.map(WalkPhoto::id))
    }

    @Test
    fun newLog_leavesOutAPhotoPlacedOutsideTheChosenHours() {
        // 놓은 뒤 ①에서 시간을 줄여 놓은 시각이 코스 밖이 됐다
        val shorter = route.cut(0L, 50_000L)
        val photos = listOf(recordWalkPhoto("placed", PhotoMetadata(null, null, null), placedAt = 80_000L))

        assertTrue(logPhotos(photos, placePhotos(shorter, photos), editing = false, WalkPhoto::id).isEmpty())
    }

    @Test
    fun editedLog_keepsEveryPhotoEvenWithoutAPin() {
        val photos = listOf(
            recordWalkPhoto("none", PhotoMetadata(null, null, null), placedAt = null),
            recordWalkPhoto("late", PhotoMetadata(null, null, 500_000L), placedAt = null),
        )

        assertEquals(photos, logPhotos(photos, placePhotos(route, photos), editing = true, WalkPhoto::id))
    }

    // ①→② 사진 고르기. id 가 "rec" 로 시작하면 기록 사진, placed 가 있으면 코스 위에 놓은 사진이다
    private data class Shot(val id: String, val key: String = id, val time: Long? = null, val placed: Long? = null)

    private fun Shot.slot() = StepTwoSlot(id, key, id.startsWith("rec"), placed != null, placed ?: time)

    private fun step(inHours: List<Shot>, current: List<Shot>, pinned: Set<String>, max: Int = MAX_WALK_PHOTOS) =
        stepTwoPhotos(inHours, current, pinned, max) { it.slot() }

    @Test
    fun stepTwo_keepsAPlacedRecordedPhotoTakenOutsideTheNewHours() {
        // 10:30 에 찍은 사진을 11:40 으로 끌어 놓은 뒤 ①에서 11–12시로 바꿨다. 찍은 시각으로는 고른 시간 밖이다
        val dragged = Shot("rec-x", time = 10_30L, placed = 11_40L)

        val result = step(inHours = emptyList(), current = listOf(dragged), pinned = emptySet())

        assertEquals(listOf(dragged), result.photos)
        assertEquals(11_40L, result.photos.single().placed)
    }

    @Test
    fun stepTwo_dropsAnUnplacedRecordedPhotoOutsideTheHoursOrWithoutAPin() {
        val outside = Shot("rec-out", time = 9_00L)
        val noPin = Shot("rec-none", time = 11_10L)
        val onRoute = Shot("rec-on", time = 11_20L)

        val result = step(inHours = listOf(noPin, onRoute), current = listOf(outside, noPin), pinned = setOf("rec-on"))

        assertEquals(listOf(onRoute), result.photos)
    }

    @Test
    fun stepTwo_keepsTheUserPlacedCopyWhenTheRecordedCopyBecomesPinnable() {
        // 핀을 못 꽂아 숨겨졌던 기록 사진을 위치 정하기로 직접 넣었고, 시간을 바꾸니 기록 사진에도 핀이 꽂힌다
        val manual = Shot("manual", key = "photo-1", placed = 11_15L)
        val recorded = Shot("rec-1", key = "photo-1", time = 11_05L)

        val result = step(inHours = listOf(recorded), current = listOf(manual), pinned = setOf("rec-1"))

        assertEquals(listOf(manual), result.photos)
    }

    @Test
    fun stepTwo_keepsTheRecordedCopyWhenNeitherWasPlaced() {
        val manual = Shot("manual", key = "photo-1", time = 11_05L)
        val recorded = Shot("rec-1", key = "photo-1", time = 11_05L)

        assertEquals(listOf(recorded), step(listOf(recorded), listOf(manual), setOf("rec-1")).photos)
    }

    @Test
    fun stepTwo_overTheLimitDropsLateUnplacedRecordedPhotosFirst() {
        val recorded = (1..4).map { Shot("rec-$it", time = it.toLong()) }
        val placed = Shot("rec-placed", time = 99L, placed = 50L)
        val manual = listOf(Shot("manual-a", placed = 60L), Shot("manual-b", placed = 70L))

        val result = step(recorded, manual + placed, recorded.mapTo(HashSet(), Shot::id), max = 4)

        assertTrue(result.overflow)
        assertEquals(listOf("rec-1", "rec-placed", "manual-a", "manual-b"), result.photos.map(Shot::id))
    }

    @Test
    fun stepTwo_withinTheLimitIsInTimeOrderWithoutNotice() {
        val manual = Shot("manual", placed = 30L)
        val recorded = Shot("rec-1", time = 20L)

        val result = step(listOf(recorded), listOf(manual), setOf("rec-1"))

        assertEquals(listOf(recorded, manual), result.photos)
        assertFalse(result.overflow)
    }

    // 기록 중 지도에서 코스 위에 놓은 시각(placed)을 가진 기록 사진. 찍은 시각은 time
    private data class Recorded(val id: String, val time: Long?, val placed: Long? = null)

    @Test
    fun recordedInHours_usesThePlacedTimeWhenThereIsOne() {
        val placedIn = Recorded("placed-in", time = 10_00L, placed = 11_30L)
        val placedOut = Recorded("placed-out", time = 11_10L, placed = 13_00L)
        val takenIn = Recorded("taken-in", time = 11_20L)
        val unknown = Recorded("unknown", time = null)

        val chosen = recordedInHours(listOf(unknown, placedOut, takenIn, placedIn), 11_00L, 12_00L, Recorded::time, Recorded::placed)

        assertEquals(listOf("taken-in", "placed-in", "unknown"), chosen.map(Recorded::id))
    }

    @Test
    fun recordedPhotoPlacedOnTheRecordingMap_isPinnedAtThePlacedTime() {
        // 찍은 위치는 코스에서 1km 떨어졌지만 기록 중 지도에서 40초 자리에 놓았다
        val far = PhotoMetadata(at(50.0, 1_000.0).latitude, at(50.0, 1_000.0).longitude, 20_000L)

        val placement = placePhotos(route, listOf(recordWalkPhoto("recorded:1", far, placedAt = 40_000L)))

        assertTrue(placement.unplacedPhotos.isEmpty())
        assertTrue(distanceTo(placement.pins.single().position, at(40.0)) < 0.5)
    }

    @Test
    fun stepTwo_keepsARecordedPhotoPlacedOnTheRecordingMapLikeAPlacedOne() {
        // 기록 중 지도에서 놓은 기록 사진은 ②에서 놓은 사진처럼 같은 사진 중 남고, 12장을 넘어도 덜어 내지 않는다
        val stored = Shot("rec-stored", key = "photo-1", time = 9L, placed = 40L)
        val duplicate = Shot("manual", key = "photo-1", time = 9L)
        val recorded = (1..3).map { Shot("rec-$it", time = it.toLong()) }

        val result = step(recorded + stored, listOf(duplicate), recorded.mapTo(HashSet(), Shot::id) + "rec-stored", max = 3)

        assertTrue(result.overflow)
        assertEquals(listOf("rec-1", "rec-2", "rec-stored"), result.photos.map(Shot::id))
    }

    private fun distanceTo(a: GeoPoint, b: GeoPoint): Double {
        val dy = (a.latitude - b.latitude) * 111_195.0
        val dx = (a.longitude - b.longitude) * 88_200.0
        return kotlin.math.hypot(dx, dy)
    }
}
