package com.example.walklog.feature.mypage

import com.example.walklog.data.model.User
import com.example.walklog.domain.GeoPoint

// Preview · 화면 캡처에서만 쓰는 예시 값 (가짜 데이터의 석두 · 망원 고양이와 같은 이름)

internal val PreviewRoute = listOf(
    GeoPoint(37.5560, 126.9010), GeoPoint(37.5556, 126.9022), GeoPoint(37.5549, 126.9031),
    GeoPoint(37.5541, 126.9036), GeoPoint(37.5536, 126.9049), GeoPoint(37.5530, 126.9061),
    GeoPoint(37.5524, 126.9072), GeoPoint(37.5522, 126.9080),
)

private val PreviewRoute2 = listOf(
    GeoPoint(37.5745, 126.9921), GeoPoint(37.5739, 126.9930), GeoPoint(37.5731, 126.9934),
    GeoPoint(37.5722, 126.9931), GeoPoint(37.5716, 126.9940), GeoPoint(37.5712, 126.9953),
)

internal val PreviewLogs = listOf(
    LogItem("seed-l-1118", "me", "망원 한강공원 저녁 산책", 1_763_456_400_000, 47, null, listOf(PreviewRoute), isPrivate = false, distanceText = "2.3", likeCount = 12, isMine = true),
    LogItem("seed-l-1112", "me", "서순라길 돌담 따라", 1_762_938_000_000, 75, null, listOf(PreviewRoute2), isPrivate = true, distanceText = "3.8", likeCount = 0, isMine = true),
    LogItem("seed-l-1105", "me", "연남동 골목 한 바퀴", 1_762_333_200_000, 32, null, listOf(PreviewRoute.reversed()), isPrivate = false, distanceText = "1.6", likeCount = 4, isMine = true),
)

internal val PreviewMe = User(
    uid = "me",
    name = "석두",
    handle = "seokdu.walks",
    bio = "퇴근하고 걷는 사람. 망원동 골목 위주로 다녀요.",
    area = "망원동",
    joinedAt = 1_758_000_000_000,
)
