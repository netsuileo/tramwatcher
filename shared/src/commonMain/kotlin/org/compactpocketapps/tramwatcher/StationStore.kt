package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// Serialize access across rapid taps and overlapping activity instances.
private val favoritesLock = Mutex()

@Serializable
private data class CachedCatalog(val fetchedAt: Instant, val stations: List<Station>)

internal class StationStore(dataDirectory: String, cacheDirectory: String) {
    private val favoritesFile = Path(dataDirectory, "favorites.json")
    private val catalogFile = Path(cacheDirectory, "catalog.json")

    suspend fun readCatalog(now: Instant = Clock.System.now()): List<Station>? = withContext(Dispatchers.IO) {
        val cached = read<CachedCatalog>(catalogFile) ?: return@withContext null
        val age = now - cached.fetchedAt
        cached.stations.takeIf { it.isNotEmpty() && !age.isNegative() && age < 24.hours }
    }

    suspend fun saveCatalog(stations: List<Station>, fetchedAt: Instant = Clock.System.now()) = withContext(Dispatchers.IO) {
        write(catalogFile, CachedCatalog(fetchedAt, stations))
    }

    suspend fun readFavorites(): Map<String, Station> = favoritesLock.withLock {
        withContext(Dispatchers.IO) {
            read<List<Station>>(favoritesFile).orEmpty().associateBy { it.id }
        }
    }

    suspend fun saveFavorites(stations: Collection<Station>) = withContext(NonCancellable) {
        favoritesLock.withLock {
            withContext(Dispatchers.IO) { write(favoritesFile, stations.toList()) }
        }
    }

    private inline fun <reified T> read(file: Path): T? = try {
        val text = SystemFileSystem.source(file).buffered().use { it.readString() }
        Json.decodeFromString<T>(text)
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private inline fun <reified T> write(file: Path, data: T) {
        val directory = requireNotNull(file.parent)
        SystemFileSystem.createDirectories(directory)
        val temporary = Path(directory, "${file.name}.tmp")
        val text = Json.encodeToString(data)
        SystemFileSystem.sink(temporary).buffered().use { it.writeString(text) }
        try {
            SystemFileSystem.atomicMove(temporary, file)
        } catch (_: UnsupportedOperationException) {
            // Android 7 lacks the java.nio.file API used by kotlinx-io for atomic moves.
            SystemFileSystem.sink(file).buffered().use { it.writeString(text) }
            SystemFileSystem.delete(temporary)
        }
    }
}
