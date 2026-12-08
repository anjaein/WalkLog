package com.example.walklog.data.place

import com.example.walklog.domain.GeoPoint

/**
 * 응답 JSON 객체 하나를 읽는 쪽. 단위 테스트에서는 android.jar 의 org.json 이 빈 껍데기라서,
 * 결과를 고르는 규칙은 이 인터페이스로 읽고 org.json 은 실제 앱에서만 붙인다.
 */
internal interface JsonFields {
    /** 없거나 null 이면 null. */
    fun string(key: String): String?

    fun child(key: String): JsonFields?
}

/**
 * 카카오 로컬 주소 검색(address.json) 문서 하나. 지번이 있으면 프로토타입처럼 "망원동 413-2"를 제목으로,
 * 도로명 주소를 아래 줄로 둔다.
 */
internal fun kakaoAddressResult(document: JsonFields): PlaceResult? {
    val position = kakaoPosition(document) ?: return null
    val full = document.string("address_name").clean()
    val jibun = document.child("address")
    val road = document.child("road_address")?.string("address_name").clean()
    val dong = jibun?.string("region_3depth_name").clean()
    val main = jibun?.string("main_address_no").clean()
    val sub = jibun?.string("sub_address_no").clean()
    val mountain = if (jibun?.string("mountain_yn") == "Y") MOUNTAIN_PREFIX else ""
    val number = when {
        main.isEmpty() -> ""
        sub.isEmpty() || sub == "0" -> "$mountain$main"
        else -> "$mountain$main-$sub"
    }
    val title = when {
        dong.isNotEmpty() && number.isNotEmpty() -> "$dong $number"
        road.isNotEmpty() -> road
        else -> full
    }
    if (title.isEmpty()) return null
    val subtitle = listOf(road, full).firstOrNull { it.isNotEmpty() && it != title }.orEmpty()
    return PlaceResult(title, subtitle, position)
}

/** 카카오 로컬 키워드 검색(keyword.json) 문서 하나. 장소 이름 아래에 도로명(없으면 지번) 주소. */
internal fun kakaoKeywordResult(document: JsonFields): PlaceResult? {
    val position = kakaoPosition(document) ?: return null
    val title = document.string("place_name").clean()
    if (title.isEmpty()) return null
    val subtitle = document.string("road_address_name").clean().ifEmpty { document.string("address_name").clean() }
    return PlaceResult(title, subtitle, position)
}

/** 주소 검색과 키워드 검색이 같은 곳을 함께 주면 한 줄만 남긴다. 앞 목록이 먼저다. */
internal fun mergePlaceResults(vararg lists: List<PlaceResult>): List<PlaceResult> =
    lists.asSequence().flatten().distinctBy { it.title to it.subtitle }.toList()

// 카카오 좌표는 문자열이고 x 가 경도, y 가 위도다
private fun kakaoPosition(document: JsonFields): GeoPoint? {
    val lng = document.string("x")?.toDoubleOrNull() ?: return null
    val lat = document.string("y")?.toDoubleOrNull() ?: return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return GeoPoint(lat, lng)
}

private fun String?.clean(): String = this?.trim().orEmpty()

private const val MOUNTAIN_PREFIX = "산 "
