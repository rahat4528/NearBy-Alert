package com.destinationalarm.app.ui.i18n

import android.content.Context
import android.content.res.Configuration
import com.destinationalarm.app.domain.model.AppLanguage
import java.util.Locale

fun Context.localizedFor(language: AppLanguage): Context {
    val locale =
        when (language) {
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.BANGLA -> Locale("bn")
        }
    val config =
        Configuration(resources.configuration).apply {
            setLocale(locale)
        }
    return createConfigurationContext(config)
}
