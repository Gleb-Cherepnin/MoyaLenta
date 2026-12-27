package app.moyalenta.core.ui

import android.content.Context
import android.content.res.Configuration

/** Тексты только русские. Без этого на телефоне с английским языком множественные числа выбирались бы неверно. */
fun Context.withAppLocale(): Context =
    createConfigurationContext(Configuration(resources.configuration).apply { setLocale(AppLocale) })
