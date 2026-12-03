package com.example.walklog.data.onboarding

/** 이 기기에서 계정별로 온보딩을 끝냈는지(⑦ 시작하기, 또는 프로필 · 정확한 위치가 다 있어 로그인하자마자 끝남). */
interface OnboardingRepository {
    suspend fun isFinished(uid: String): Boolean

    /** 바로 돌아오고, 파일에는 뒤에서 쓴다. */
    fun markFinished(uid: String)
}
