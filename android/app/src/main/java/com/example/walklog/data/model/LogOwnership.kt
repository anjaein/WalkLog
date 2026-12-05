package com.example.walklog.data.model

/** 로그인한 사용자가 쓴 로그면 내 로그. 경로(log · post)가 아니라 작성자로 가려서 어느 주소로 열어도 같은 화면이 된다. */
fun isMyLog(authorId: String, currentUid: String?): Boolean =
    currentUid != null && currentUid.isNotBlank() && authorId == currentUid
