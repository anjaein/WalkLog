package com.example.walklog.data.language

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class AppCompatLanguageRepository : LanguageRepository {
    override fun current(): AppLanguage =
        AppLanguage.fromLanguageTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    override fun set(language: AppLanguage) {
        if (language.isAppliedIn(AppCompatDelegate.getApplicationLocales().toLanguageTags())) return
        val locales = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
