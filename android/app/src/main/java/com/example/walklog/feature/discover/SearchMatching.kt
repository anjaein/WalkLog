package com.example.walklog.feature.discover

import com.example.walklog.data.model.WalkLog
import com.example.walklog.data.search.normalizeSearchQuery
import java.text.Normalizer
import java.util.Locale

/**
 * 검색할 공개 로그 수. Firestore 는 글자 일부로 찾는 검색이 없어서, 최근 공개 로그를 이만큼 받아 기기에서 거른다.
 * 그래서 이보다 오래된 로그는 검색에 안 나온다.
 */
const val SEARCH_FEED_LIMIT = 200L

/**
 * 로그 제목과 장소에서 검색어를 찾는다. 대소문자는 가리지 않고, 띄어 쓴 낱말은 모두 들어 있어야 한다
 * (낱말마다 제목이나 장소 어느 쪽에 있어도 된다). 최근에 쓴 로그부터.
 * 거리순은 내 위치가 아직 없어서 쓰지 않는다.
 */
fun searchLogs(logs: List<WalkLog>, query: String): List<WalkLog> {
    val words = normalizeSearchQuery(query).lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return logs
        .filter { log ->
            val title = foldForSearch(log.title)
            val place = foldForSearch(log.place)
            words.all { title.contains(it) || place.contains(it) }
        }
        .sortedByDescending { it.createdAt }
}

private fun foldForSearch(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(Locale.ROOT)

/** 검색을 눌렀을 때 찾을 말. 입력창이 비었거나 공백뿐이면 null 이라 검색하지 않는다. */
fun searchQueryToSubmit(text: String): String? = normalizeSearchQuery(text).ifEmpty { null }

/**
 * 검색한 뒤 입력창 글자가 바뀌었을 때 남길 검색어. 다시 검색할 때까지는 이전 결과를 그대로 두고,
 * 입력창을 비우면(공백뿐이어도) 검색을 끝내 최근 검색어로 돌아간다.
 */
fun submittedQueryAfterEdit(submitted: String, text: String): String =
    if (normalizeSearchQuery(text).isEmpty()) "" else submitted
