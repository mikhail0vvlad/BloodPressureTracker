package app.bpdiary.core.ui

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

fun Context.withRussianLocale(): Context = createConfigurationContext(
    Configuration().apply { setLocale(Locale.forLanguageTag("ru-RU")) },
)
