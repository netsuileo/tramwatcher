package org.compactpocketapps.tramwatcher

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Applies the saved language selection on Android.
 *
 * Android resolves resources from the app's configured locales, not the JVM default locale, so the
 * saved choice is handed to [AppCompatDelegate.setApplicationLocales]. That call recreates the
 * activity, which applies the new locale to Compose automatically — no manual restart is needed.
 * [AppLanguage.SYSTEM] clears the override so the system locale is used.
 */
actual fun applyLanguage(language: AppLanguage) {
    val locales =
        when (language) {
            AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
            AppLanguage.EN -> LocaleListCompat.forLanguageTags("en")
            AppLanguage.RU -> LocaleListCompat.forLanguageTags("ru")
        }
    AppCompatDelegate.setApplicationLocales(locales)
}

/**
 * No-op on Android.
 *
 * [applyLanguage] recreates the activity through [AppCompatDelegate.setApplicationLocales], so the
 * new locale is already applied by the time a language change completes.
 */
actual fun restartApplication() {
    // The activity is recreated by applyLanguage; nothing else to do.
}
