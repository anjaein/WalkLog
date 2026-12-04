package com.example.walklog.data.model

import com.example.walklog.data.firebase.*
import org.junit.Assert.*
import org.junit.Test

class PlacedPhotoTest {
    @Test fun manualPlacementOverridesMissingOrOutOfRangeCameraMetadata() {
        val photo = LogPhoto("https://test/photo", lat = 0.0, lng = 0.0, takenAt = 1,
            placedLat = 37.5, placedLng = 127.0, placedAt = 20_000)
        val read = logPhotoFromFirestore(photo.toFirestore())!!
        assertEquals(photo, read)
        val placed = read.toWalkPhoto("1")
        assertEquals(20_000L, placed.capturedAtMillis)
        assertEquals(37.5, placed.position!!.latitude, 0.0)
        assertEquals(1L, read.takenAt)
    }
    @Test fun oldPhotosKeepUsingTheirOriginalMetadata() {
        val read = logPhotoFromFirestore(mapOf("url" to "test", "lat" to 37.5, "lng" to 127.0, "takenAt" to 20_000L))!!
        assertNull(read.placedAt)
        assertEquals(20_000L, read.toWalkPhoto("1").capturedAtMillis)
    }
    @Test fun chosenWindowAndTrimmedWindowBothRoundTrip() {
        val log = WalkLog(authorId = "u", title = "walk", startedAt = 15_000, endedAt = 25_000, minutes = 1,
            distanceKm = 0.1, place = "", visibility = Visibility.PRIVATE, selectedStartedAt = 0, selectedEndedAt = 40_000)
        assertEquals(log, walkLogFromFirestore("", log.toFirestore()))
    }
}
