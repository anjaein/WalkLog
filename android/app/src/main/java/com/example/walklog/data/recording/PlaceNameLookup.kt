package com.example.walklog.data.recording

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** 좌표가 속한 동 이름(예: 망원동). 못 찾거나 실패하면 null. */
interface PlaceNameLookup {
    suspend fun dongName(lat: Double, lng: Double): String?
}

internal class GeocoderPlaceNameLookup(context: Context) : PlaceNameLookup {
    private val appContext = context.applicationContext

    override suspend fun dongName(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.getDefault())
        val address = withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    try {
                        geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) = continuation.resume(addresses.firstOrNull())
                            override fun onError(errorMessage: String?) = continuation.resume(null)
                        })
                    } catch (e: IllegalArgumentException) {
                        continuation.resume(null)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        // API 33 아래에는 비동기 방식이 없어서, 네트워크를 기다리는 옛 방식을 IO 스레드에서 부른다
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        } ?: return null
        return pickDongName(
            fields = listOf(address.thoroughfare, address.subLocality, address.locality, address.featureName),
            addressLines = (0..address.maxAddressLineIndex).mapNotNull { address.getAddressLine(it) },
        )
    }

    private companion object {
        const val LOOKUP_TIMEOUT_MS = 10_000L
    }
}

/**
 * 동 단위 이름을 고른다. 나라 · 기기마다 동이 들어가는 칸이 달라서(지번 주소는 thoroughfare, 어떤 기기는 subLocality)
 * 칸을 차례로 보고, 없으면 주소 문장에서 동 · 가 · 읍 · 면 · 리로 끝나는 낱말을 찾는다.
 */
internal fun pickDongName(fields: List<String?>, addressLines: List<String>): String? {
    fields.firstNotNullOfOrNull { field -> field?.trim()?.takeIf(::isDongName) }?.let { return it }
    return addressLines.asSequence()
        .flatMap { it.split(' ', ',') }
        .map(String::trim)
        .firstOrNull(::isDongName)
}

internal fun isDongName(token: String): Boolean {
    if (token.length < 2) return false
    // "101동" 같은 아파트 동 번호는 숫자로 시작해서 뺀다
    if (token.first() in '가'..'힣') return token.last() in DONG_SUFFIXES
    return ROMAN_DONG.matches(token)
}

private const val DONG_SUFFIXES = "동가읍면리"

// 기기 언어가 영어면 "Mangwon-dong" 처럼 온다
private val ROMAN_DONG = Regex("^[A-Za-z][A-Za-z0-9]*-(dong|ga|eup|myeon|ri)$", RegexOption.IGNORE_CASE)

/** 기록을 시작한 뒤 처음이거나, 마지막으로 찾은 지 몇 분 지났거나, 그 자리에서 수백 m 옮겨 갔으면 다시 찾는다. */
internal fun shouldRefreshPlaceName(lastLookupAt: Long?, now: Long, movedMeters: Double?): Boolean =
    lastLookupAt == null ||
        now - lastLookupAt >= PLACE_REFRESH_INTERVAL_MS ||
        (movedMeters != null && movedMeters >= PLACE_REFRESH_DISTANCE_METERS)

internal const val PLACE_REFRESH_INTERVAL_MS = 3 * 60_000L
internal const val PLACE_REFRESH_DISTANCE_METERS = 300.0
