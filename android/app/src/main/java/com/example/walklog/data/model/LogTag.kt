package com.example.walklog.data.model

import androidx.annotation.StringRes
import com.example.walklog.R

/**
 * 로그에 붙이는 태그. value 는 Firestore tags 에 그대로 저장되고 탐색 피드가 이 값으로 거른다.
 * 기록 화면의 태그 칩과 탐색 칩이 같은 목록을 쓰도록 여기 한 곳에 둔다.
 */
enum class LogTag(val value: String, @param:StringRes val labelRes: Int) {
    AUTUMN("단풍", R.string.explore_chip_autumn),
    NIGHT("야경", R.string.explore_chip_night),
    HANGANG("한강", R.string.explore_chip_hangang),
    ALLEY("골목", R.string.explore_chip_alley),
    CAFE("카페", R.string.explore_chip_cafe),
}
