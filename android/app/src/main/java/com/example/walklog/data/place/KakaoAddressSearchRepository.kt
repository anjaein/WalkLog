package com.example.walklog.data.place

import com.example.walklog.data.suspendRunCatching
import com.example.walklog.domain.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** 카카오 로컬 REST API 로 주소(address.json)와 장소 이름(keyword.json)을 함께 찾는다. */
class KakaoAddressSearchRepository(private val restApiKey: String) : AddressSearchRepository {

    override suspend fun search(query: String, near: GeoPoint?): Result<List<PlaceResult>> {
        val text = query.trim()
        if (text.isEmpty()) return Result.success(emptyList())
        if (restApiKey.isBlank()) return Result.failure(IllegalStateException("KAKAO_REST_API_KEY is blank. Check local.properties."))
        return coroutineScope {
            val addresses = async { request(addressUrl(text), ::kakaoAddressResult) }
            val keywords = async { request(keywordUrl(text, near), ::kakaoKeywordResult) }
            val results = listOf(addresses.await(), keywords.await())
            // 한쪽만 실패하면 받은 쪽 결과라도 보여 준다
            if (results.all { it.isFailure }) {
                results.first()
            } else {
                Result.success(mergePlaceResults(*results.map { it.getOrDefault(emptyList()) }.toTypedArray()))
            }
        }
    }

    private suspend fun request(url: String, map: (JsonFields) -> PlaceResult?): Result<List<PlaceResult>> = suspendRunCatching {
        val body = withContext(Dispatchers.IO) { getText(url) }
        val documents = JSONObject(body).optJSONArray("documents") ?: return@suspendRunCatching emptyList()
        (0 until documents.length()).mapNotNull { index -> documents.optJSONObject(index)?.let { map(OrgJsonFields(it)) } }
    }

    private suspend fun getText(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection 은 막혀 있는 동안 코루틴 취소를 듣지 않아서, 기다리던 쪽이 취소되면 연결을 끊어 깨운다
            return coroutineScope {
                val response = async { read(connection, checkActive = { ensureActive() }) }
                try {
                    response.await()
                } catch (e: CancellationException) {
                    connection.disconnect()
                    throw e
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun read(connection: HttpURLConnection, checkActive: () -> Unit): String {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Authorization", "KakaoAK $restApiKey")
        checkActive()
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw IOException("Kakao local search failed ($code): $text")
        return text
    }

    private fun addressUrl(query: String) = "$BASE_URL/address.json?query=${encode(query)}&size=$ADDRESS_SIZE"

    private fun keywordUrl(query: String, near: GeoPoint?): String {
        val around = near?.let {
            "&x=${coordinate(it.longitude)}&y=${coordinate(it.latitude)}&radius=$KEYWORD_RADIUS_METERS&sort=distance"
        }.orEmpty()
        return "$BASE_URL/keyword.json?query=${encode(query)}&size=$KEYWORD_SIZE$around"
    }

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun coordinate(value: Double) = String.format(Locale.ROOT, "%.6f", value)

    private companion object {
        const val BASE_URL = "https://dapi.kakao.com/v2/local/search"
        const val TIMEOUT_MS = 10_000
        const val ADDRESS_SIZE = 10
        const val KEYWORD_SIZE = 15

        // 키워드 검색이 받는 가장 넓은 반경. 이보다 먼 곳은 어차피 코스에서 너무 멀다
        const val KEYWORD_RADIUS_METERS = 20_000
    }
}

private class OrgJsonFields(private val json: JSONObject) : JsonFields {
    override fun string(key: String): String? = if (json.isNull(key)) null else json.optString(key)

    override fun child(key: String): JsonFields? = json.optJSONObject(key)?.let(::OrgJsonFields)
}
