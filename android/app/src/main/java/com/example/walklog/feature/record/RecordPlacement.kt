package com.example.walklog.feature.record

import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.coordinates
import com.example.walklog.data.photo.PhotoMetadata
import com.example.walklog.domain.PhotoPlacement
import com.example.walklog.domain.WalkPhoto
import com.example.walklog.domain.WalkRoute
import com.example.walklog.domain.placePhotos

/**
 * 로그 남기기 사진의 핀 자리. 코스 위에 놓은 시각([placedAt])이 있으면 찍은 위치는 버리고 그 시각으로만 놓는다.
 * 찍은 위치가 코스에서 멀어도, 찍은 시각이 고른 시간 밖이어도 사람이 정한 자리를 따른다.
 */
internal fun recordWalkPhoto(id: String, metadata: PhotoMetadata, placedAt: Long?, title: String = "", note: String = ""): WalkPhoto =
    if (placedAt != null) {
        WalkPhoto(id, placedAt, null, title, note)
    } else {
        WalkPhoto(id, metadata.takenAt?.takeIf { it >= 0 }, coordinates(metadata.lat, metadata.lng), title, note)
    }

/**
 * 올린 사진에 코스 위에 놓은 자리를 적는다. 로그 상세도 사진 위치 · 시각으로 핀을 꽂으므로
 * 놓은 시각과 그 시각의 코스 위 점을 저장해야 ②에서 본 자리 그대로 보인다.
 * ①에서 시간을 바꿔 놓은 시각이 코스 밖이 되면 ②처럼 핀 없이 둔다. 찍은 위치도 지워야 상세에서 엉뚱한 곳에 꽂히지 않는다.
 */
internal fun LogPhoto.placedOn(route: WalkRoute, placedAt: Long?): LogPhoto {
    if (placedAt == null) return this
    val position = route.positionAt(placedAt)
    return copy(lat = position?.latitude, lng = position?.longitude, takenAt = placedAt)
}

internal fun RecordUiState.placement(): PhotoPlacement = placePhotos(route, photos.map(RecordPhotoDraft::domainPhoto))

/**
 * 로그에 올리는 사진 (record.js logPhotos). 새 로그는 고른 코스 위에 핀이 꽂힌 사진만 올리고 센다.
 * 로그 수정은 이미 올린 사진을 빼지 않도록 모두 둔다.
 */
internal fun logPhotos(photos: List<RecordPhotoDraft>, placement: PhotoPlacement, editing: Boolean): List<RecordPhotoDraft> =
    logPhotos(photos, placement, editing, RecordPhotoDraft::id)

internal fun <T> logPhotos(photos: List<T>, placement: PhotoPlacement, editing: Boolean, id: (T) -> String): List<T> {
    if (editing) return photos
    val pinned = placement.pins.flatMapTo(HashSet()) { pin -> pin.photos.map(WalkPhoto::id) }
    return photos.filter { id(it) in pinned }
}

internal fun List<RecordPhotoDraft>.byTime(): List<RecordPhotoDraft> = sortedBy { it.timeMillis ?: Long.MAX_VALUE }

/**
 * ①에서 고른 시간([fromMillis] ~ [toMillis]) 안의 기록 사진, 시각 순. 기록 중 지도에서 코스 위에 놓은 사진은 놓은 시각([placedAt])으로,
 * 아니면 찍은 시각([takenAt])으로 본다. 시각을 모르는 사진은 판단할 수 없어서 남긴다([takenInRange]).
 */
internal fun <T> recordedInHours(
    photos: List<T>, fromMillis: Long, toMillis: Long, takenAt: (T) -> Long?, placedAt: (T) -> Long?,
): List<T> = photos
    .filter { takenInRange(placedAt(it) ?: takenAt(it), fromMillis, toMillis) }
    .sortedBy { placedAt(it) ?: takenAt(it) ?: Long.MAX_VALUE }

/** 위치 정하기를 처음 열 때 핀을 둘 시각: 코스 처음과 끝의 가운데. 길이 없으면 null. */
internal fun WalkRoute.initialPlaceTime(): Long? =
    startMillis?.let { start -> pointAtTime((start + checkNotNull(endMillis)) / 2)?.timestampMillis }

/** ①→② 사진 고르기에 쓰는 값. [key]가 같으면 같은 사진이다. [placed]는 ②에서 코스 위에 놓은 사진. */
internal data class StepTwoSlot(val id: String, val key: String, val recorded: Boolean, val placed: Boolean, val time: Long?)

/** [photos]는 ②에 넣을 사진(시각 순), [overflow]는 12장을 넘어 덜어 냈는지. */
internal data class StepTwoPhotos<T>(val photos: List<T>, val overflow: Boolean)

/**
 * ①에서 시간을 고른 뒤 ②에 둘 사진. [inHours]는 고른 시간 안에 찍은 기록 사진(②에 있던 것은 그 상태 그대로),
 * [current]는 지금 ②의 사진, [pinned]는 [inHours] 중 고른 코스에 핀이 꽂히는 것이다.
 * - 핀이 꽂히는 기록 사진과 코스 위에 놓은 기록 사진을 넣는다. 놓은 사진은 찍은 시각이 고른 시간 밖이어도 사람이 정한 자리라 남긴다.
 * - 직접 넣은 사진은 그대로 둔다. 같은 사진이 기록 · 직접 넣은 것으로 둘이면 코스 위에 놓은 쪽, 없으면 기록 사진을 남긴다.
 * - 12장을 넘으면 놓지 않은 기록 사진부터 늦은 것을 덜어 낸다.
 */
internal fun <T> stepTwoPhotos(
    inHours: List<T>,
    current: List<T>,
    pinned: Set<String>,
    max: Int = MAX_WALK_PHOTOS,
    slot: (T) -> StepTwoSlot,
): StepTwoPhotos<T> {
    val inHourIds = inHours.mapTo(HashSet()) { slot(it).id }
    val recorded = inHours.filter { slot(it).placed || slot(it).id in pinned } +
        current.filter { slot(it).let { s -> s.recorded && s.placed && s.id !in inHourIds } }
    val all = (recorded + current.filterNot { slot(it).recorded }).sortedBy { slot(it).time ?: Long.MAX_VALUE }
    val kept = all.groupBy { slot(it).key }.mapValues { (_, same) ->
        same.firstOrNull { slot(it).placed } ?: same.firstOrNull { slot(it).recorded } ?: same.first()
    }
    val unique = all.filter { kept[slot(it).key] === it }
    val extra = unique.size - max
    if (extra <= 0) return StepTwoPhotos(unique, overflow = false)
    val dropped = unique.indices.reversed()
        .filter { slot(unique[it]).let { s -> s.recorded && !s.placed } }
        .take(extra).toSet()
    return StepTwoPhotos(unique.filterIndexed { index, _ -> index !in dropped }.take(max), overflow = true)
}
