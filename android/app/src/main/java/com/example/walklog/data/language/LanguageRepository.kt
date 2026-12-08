package com.example.walklog.data.language

/** 앱 화면에 쓸 언어. SYSTEM 은 휴대폰 언어를 따른다. */
enum class AppLanguage(val languageTag: String) {
    SYSTEM(""),
    KOREAN("ko"),
    ENGLISH("en"),
    ;

    companion object {
        /** "en-US,ko" 처럼 저장된 언어 목록에서 첫 언어만 본다. 모르는 언어거나 비어 있으면 SYSTEM. */
        fun fromLanguageTags(tags: String): AppLanguage {
            val first = tags.substringBefore(',').substringBefore('-')
            return entries.firstOrNull { it != SYSTEM && it.languageTag == first } ?: SYSTEM
        }
    }

    // 휴대폰 설정에서 앱이 모르는 언어("ja")를 고르면 화면엔 SYSTEM 으로 보이지만 목록은 비어 있지 않아서, SYSTEM 은 비었는지로 따진다
    fun isAppliedIn(tags: String): Boolean = if (this == SYSTEM) tags.isEmpty() else fromLanguageTags(tags) == this
}

/** 이 휴대폰에만 저장하는 앱 언어. 계정(서버)에는 저장하지 않는다. */
interface LanguageRepository {
    fun current(): AppLanguage

    /** 언어가 바뀌면 액티비티가 다시 만들어지며 화면이 그 언어로 바뀐다. */
    fun set(language: AppLanguage)
}
