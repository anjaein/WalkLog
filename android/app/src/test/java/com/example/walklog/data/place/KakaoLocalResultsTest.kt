package com.example.walklog.data.place

import com.example.walklog.domain.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KakaoLocalResultsTest {

    private class MapFields(private val values: Map<String, Any?>) : JsonFields {
        override fun string(key: String): String? = values[key] as? String

        @Suppress("UNCHECKED_CAST")
        override fun child(key: String): JsonFields? = (values[key] as? Map<String, Any?>)?.let(::MapFields)
    }

    private fun fields(vararg pairs: Pair<String, Any?>) = MapFields(mapOf(*pairs))

    @Test
    fun address_jibunTitleWithRoadSubtitle() {
        val document = fields(
            "address_name" to "서울 마포구 망원동 413-2",
            "x" to "126.9045",
            "y" to "37.5561",
            "address" to mapOf("region_3depth_name" to "망원동", "main_address_no" to "413", "sub_address_no" to "2", "mountain_yn" to "N"),
            "road_address" to mapOf("address_name" to "서울 마포구 포은로8길 12"),
        )
        assertEquals(
            PlaceResult("망원동 413-2", "서울 마포구 포은로8길 12", GeoPoint(37.5561, 126.9045)),
            kakaoAddressResult(document),
        )
    }

    @Test
    fun address_withoutRoadFallsBackToFullAddress() {
        val document = fields(
            "address_name" to "서울 종로구 부암동 산 2",
            "x" to "126.96",
            "y" to "37.59",
            "address" to mapOf("region_3depth_name" to "부암동", "main_address_no" to "2", "sub_address_no" to "", "mountain_yn" to "Y"),
            "road_address" to null,
        )
        val result = kakaoAddressResult(document)!!
        assertEquals("부암동 산 2", result.title)
        assertEquals("서울 종로구 부암동 산 2", result.subtitle)
    }

    @Test
    fun address_regionOnlyUsesFullName() {
        val document = fields(
            "address_name" to "서울 마포구 망원동",
            "x" to "126.90",
            "y" to "37.55",
            "address" to mapOf("region_3depth_name" to "망원동", "main_address_no" to "", "sub_address_no" to ""),
        )
        val result = kakaoAddressResult(document)!!
        assertEquals("서울 마포구 망원동", result.title)
        assertEquals("", result.subtitle)
    }

    @Test
    fun keyword_placeNameWithRoadThenJibun() {
        val withRoad = fields("place_name" to "망원한강공원", "road_address_name" to "서울 마포구 마포나루길 467", "address_name" to "서울 마포구 망원동 205", "x" to "126.89", "y" to "37.55")
        assertEquals("서울 마포구 마포나루길 467", kakaoKeywordResult(withRoad)!!.subtitle)
        val jibunOnly = fields("place_name" to "망원시장", "road_address_name" to "", "address_name" to "서울 마포구 망원동 411", "x" to "126.90", "y" to "37.55")
        assertEquals("서울 마포구 망원동 411", kakaoKeywordResult(jibunOnly)!!.subtitle)
    }

    @Test
    fun badCoordinatesAreDropped() {
        assertNull(kakaoKeywordResult(fields("place_name" to "a", "x" to "", "y" to "37.5")))
        assertNull(kakaoKeywordResult(fields("place_name" to "a", "x" to "126.9", "y" to "120.0")))
        assertNull(kakaoAddressResult(fields("address_name" to "a", "x" to "abc", "y" to "37.5")))
    }

    @Test
    fun merge_dropsSamePlaceFromSecondList() {
        val point = GeoPoint(37.5, 126.9)
        val address = PlaceResult("망원동 413-2", "서울 마포구 포은로8길 12", point)
        val keyword = PlaceResult("망원동 413-2", "서울 마포구 포은로8길 12", GeoPoint(37.50001, 126.9))
        val other = PlaceResult("카페", "서울 마포구 포은로8길 10", point)
        assertEquals(listOf(address, other), mergePlaceResults(listOf(address), listOf(keyword, other)))
    }
}
