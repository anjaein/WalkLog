package com.example.walklog.data.search

import java.text.Normalizer

// 프로토타입(js/screens/explore.js)이 최근 검색어를 6개까지 남긴다
const val MAX_RECENT_SEARCHES = 6

// \s 는 줄 바꿈 안 되는 공백(U+00A0)과 전각 공백(U+3000)을 못 잡아서, 유니코드 공백 문자(\p{Z})도 함께 본다
private val WHITESPACE = Regex("[\\s\\p{Z}]+")

// iOS 등에서 온 글자는 한글이 자모로 풀린(NFD) 채 올 수 있어서 NFC 로 모아야 '망원'끼리 같은 글자로 비교된다
fun normalizeSearchQuery(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFC).replace(WHITESPACE, " ").trim()

fun addRecentSearch(recents: List<String>, query: String, max: Int = MAX_RECENT_SEARCHES): List<String> {
    val normalized = normalizeSearchQuery(query)
    if (normalized.isEmpty()) return recents.take(max)
    return (listOf(normalized) + recents.filter { it != normalized }).take(max)
}

fun removeRecentSearch(recents: List<String>, query: String): List<String> {
    val normalized = normalizeSearchQuery(query)
    return recents.filter { it != normalized }
}
