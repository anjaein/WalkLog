package com.example.walklog.data.place

import com.example.walklog.BuildConfig
import com.example.walklog.domain.GeoPoint

/** 주소 · 장소 검색 결과 한 줄. [title]은 굵은 첫 줄, [subtitle]은 그 아래 전체 주소. */
data class PlaceResult(
    val title: String,
    val subtitle: String,
    val position: GeoPoint,
)

/** 주소 · 장소 이름 검색. 화면은 어떤 지도 서비스를 쓰는지 몰라도 된다. */
interface AddressSearchRepository {
    /** [near] 가 있으면 그 둘레 결과를 먼저 받는다. 결과 순서는 정하지 않는다. */
    suspend fun search(query: String, near: GeoPoint?): Result<List<PlaceResult>>
}

/** 검색 키(local.properties 의 KAKAO_REST_API_KEY)가 들어 있는지. */
fun isAddressSearchConfigured(): Boolean = BuildConfig.KAKAO_REST_API_KEY.isNotBlank()
