package com.barra.app

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.barra.core.model.AppLocaleOption

object AppLocaleController {
    fun apply(locale: AppLocaleOption) {
        val list = when (locale) {
            AppLocaleOption.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
            AppLocaleOption.ENGLISH -> LocaleListCompat.forLanguageTags("en")
            AppLocaleOption.RUSSIAN -> LocaleListCompat.forLanguageTags("ru")
            AppLocaleOption.FRENCH -> LocaleListCompat.forLanguageTags("fr")
            AppLocaleOption.SPANISH -> LocaleListCompat.forLanguageTags("es")
        }
        AppCompatDelegate.setApplicationLocales(list)
    }
}
