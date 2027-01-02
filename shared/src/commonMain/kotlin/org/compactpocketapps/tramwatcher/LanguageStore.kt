package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A language the user can pick in settings. [SYSTEM] means "follow the system locale". */
@Serializable
enum class AppLanguage {
    SYSTEM,
    EN,
    RU,
}

/** Reads the saved language synchronously for use at startup, before coroutines are available. */
fun readLanguageSync(dataDirectory: String): AppLanguage {
    val file = Path(dataDirectory, "language.json")
    return try {
        val text = SystemFileSystem.source(file).buffered().use { it.readString() }
        Json.decodeFromString<AppLanguage>(text)
    } catch (_: IOException) {
        AppLanguage.SYSTEM
    } catch (_: IllegalArgumentException) {
        AppLanguage.SYSTEM
    }
}

/**
 * Restarts the running application so a new locale takes effect.
 *
 * The Compose resource environment is resolved from the process/system locale and cannot be
 * overridden in-process, so a language change is applied by relaunching. Each platform supplies
 * its own implementation.
 */
expect fun restartApplication()

/**
 * Applies a saved language selection at startup, before any UI is composed.
 *
 * [AppLanguage.SYSTEM] is a no-op and leaves the system locale in place. Each platform supplies
 * its own implementation of the underlying locale override.
 */
expect fun applyLanguage(language: AppLanguage)

/** Persists the chosen language to the data directory and restarts the app to apply it. */
internal class LanguageStore(
    private val dataDirectory: String,
) {
    private val file = Path(dataDirectory, "language.json")

    suspend fun read(): AppLanguage =
        withContext(Dispatchers.IO) {
            try {
                val text = SystemFileSystem.source(file).buffered().use { it.readString() }
                Json.decodeFromString<AppLanguage>(text)
            } catch (_: IOException) {
                AppLanguage.SYSTEM
            } catch (_: IllegalArgumentException) {
                AppLanguage.SYSTEM
            }
        }

    suspend fun write(language: AppLanguage) =
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) {
                SystemFileSystem.createDirectories(Path(dataDirectory))
                SystemFileSystem.sink(file).buffered().use { it.writeString(Json.encodeToString(language)) }
            }
        }
}
