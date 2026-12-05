package com.example.walklog.data.auth

// Firebase 는 마지막 로그인이 5분보다 오래되면 계정 삭제를 거절하는데, 그때는 데이터를 이미 지운 뒤라서 1분 여유를 두고 먼저 거른다
internal const val RECENT_SIGN_IN_WINDOW_SECONDS = 4 * 60L

/**
 * 계정을 지워도 될 만큼 최근에 로그인했는지. 둘 다 방금 새로 받은 ID 토큰의 서버 시각(epoch 초)이라 기기 시계와 상관없다.
 * [authTimeSeconds]는 마지막으로 로그인한 시각, [issuedAtSeconds]는 토큰을 만든 시각(지금)이다. 로그인 시각을 모르면(0 이하) 오래된 것으로 본다.
 */
internal fun isRecentSignIn(authTimeSeconds: Long, issuedAtSeconds: Long): Boolean {
    if (authTimeSeconds <= 0L) return false
    return issuedAtSeconds - authTimeSeconds <= RECENT_SIGN_IN_WINDOW_SECONDS
}
