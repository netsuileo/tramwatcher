package org.compactpocketapps.tramwatcher

import java.util.Locale

/**
 * Applies a saved language selection at startup by setting the JVM default locale.
 *
 * The Compose resource environment is read from the JVM locale, so setting the default locale
 * here makes [AppLanguage] take effect for the whole process. [AppLanguage.SYSTEM] is a no-op and
 * leaves the system locale in place.
 */
actual fun applyLanguage(language: AppLanguage) {
    when (language) {
        AppLanguage.SYSTEM -> Unit
        AppLanguage.EN -> Locale.setDefault(Locale("en"))
        AppLanguage.RU -> Locale.setDefault(Locale("ru"))
    }
}

/**
 * Exits the JVM process so the new locale is picked up on the next launch.
 *
 * The Compose resource environment is read from the JVM locale at startup and cannot be
 * overridden in-process, so a language change is applied by restarting the app.
 */
actual fun restartApplication() {
    System.exit(0)
}
