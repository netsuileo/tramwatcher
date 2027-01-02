package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.compactpocketapps.tramwatcher.model.ScheduleKey
import org.compactpocketapps.tramwatcher.model.ScheduledDeparture
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Subroute
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// Serialize access across rapid taps and overlapping activity instances.
private val favoritesLock = Mutex()

@Serializable
private data class CachedCatalog(
    val fetchedAt: Instant,
    val stations: List<Station>,
)

@Serializable
private data class CachedList<T>(
    val fetchedAt: Instant,
    val items: List<T>,
)

// Startup cleanup needs only the timestamp, not the station or departure lists.
@Serializable
private data class CacheMetadata(
    val fetchedAt: Instant,
)

private val metadataJson = Json { ignoreUnknownKeys = true }
private val cacheLifetime = 24.hours

private fun Instant.isFreshAt(now: Instant): Boolean = this <= now && now - this < cacheLifetime

internal class TransitStore(
    dataDirectory: String,
    cacheDirectory: String,
) {
    private val favoritesFile = Path(dataDirectory, "favorites.json")
    private val catalogFile = Path(cacheDirectory, "catalog.json")
    private val routesDirectory = Path(cacheDirectory, "routes")
    private val subroutesDirectory = Path(cacheDirectory, "subroutes")
    private val timetablesDirectory = Path(cacheDirectory, "timetables")
    private val cleanupLock = Mutex()
    private var cleanedBefore: LocalDate? = null

    suspend fun removeExpiredCaches(now: Instant = Clock.System.now()) =
        withContext(Dispatchers.IO) {
            val cutoff = now - cacheLifetime
            deleteIfExpired(catalogFile, cutoff)
            for (file in cacheFiles(routesDirectory) + cacheFiles(subroutesDirectory)) {
                if (file.name.removeSuffix(".json").toIntOrNull() != null) deleteIfExpired(file, cutoff)
            }
            for (file in cacheFiles(timetablesDirectory)) {
                if (serviceDate(file) != null) deleteIfExpired(file, cutoff)
            }
        }

    private fun cacheFiles(directory: Path): List<Path> =
        try {
            SystemFileSystem.list(directory).filter { it.name.endsWith(".json") }
        } catch (_: IOException) {
            emptyList()
        }

    private fun deleteIfExpired(
        file: Path,
        cutoff: Instant,
    ) {
        val metadata = read<CacheMetadata>(file, metadataJson) ?: return
        if (metadata.fetchedAt > cutoff) return
        try {
            SystemFileSystem.delete(file, mustExist = false)
        } catch (_: IOException) {
            // Expired entries are still ignored on read if deletion fails.
        }
    }

    suspend fun readCatalog(now: Instant = Clock.System.now()): List<Station>? =
        withContext(Dispatchers.IO) {
            val [fetchedAt, stations] = read<CachedCatalog>(catalogFile) ?: return@withContext null
            stations.takeIf { it.isNotEmpty() && fetchedAt.isFreshAt(now) }
        }

    suspend fun saveCatalog(
        stations: List<Station>,
        fetchedAt: Instant = Clock.System.now(),
    ) {
        writeCache(catalogFile, CachedCatalog(fetchedAt, stations))
    }

    suspend fun readRoutes(
        stationId: Int,
        now: Instant = Clock.System.now(),
    ): List<StationRoute>? = readCachedList(Path(routesDirectory, "$stationId.json"), now)

    suspend fun saveRoutes(
        stationId: Int,
        routes: List<StationRoute>,
        fetchedAt: Instant = Clock.System.now(),
    ) {
        writeCache(Path(routesDirectory, "$stationId.json"), CachedList(fetchedAt, routes))
    }

    suspend fun readSubroutes(
        routeId: Int,
        now: Instant = Clock.System.now(),
    ): List<Subroute>? = readCachedList<Subroute>(Path(subroutesDirectory, "$routeId.json"), now)?.ifEmpty { null }

    suspend fun saveSubroutes(
        routeId: Int,
        subroutes: List<Subroute>,
        fetchedAt: Instant = Clock.System.now(),
    ) {
        if (subroutes.isEmpty()) return
        writeCache(Path(subroutesDirectory, "$routeId.json"), CachedList(fetchedAt, subroutes))
    }

    suspend fun readTimetable(
        key: ScheduleKey,
        now: Instant,
    ): List<ScheduledDeparture>? = readCachedList(timetableFile(key), now)

    suspend fun saveTimetable(
        key: ScheduleKey,
        departures: List<ScheduledDeparture>,
        fetchedAt: Instant,
    ) {
        writeCache(timetableFile(key), CachedList(fetchedAt, departures))
    }

    private fun timetableFile(key: ScheduleKey): Path {
        val [stationId, route, date] = key
        val [type, number] = route
        // Portal route numbers may contain letters or path separators.
        val encodedNumber = Base64.UrlSafe.encode(number.encodeToByteArray())
        return Path(timetablesDirectory, "${date}_${stationId}_${type}_$encodedNumber.json")
    }

    suspend fun removeTimetablesBefore(firstServiceDate: LocalDate) =
        cleanupLock.withLock {
            if (cleanedBefore == firstServiceDate) return@withLock
            try {
                withContext(Dispatchers.IO) { deleteOldTimetables(firstServiceDate) }
                cleanedBefore = firstServiceDate
            } catch (_: IOException) {
                // A failed cleanup can be retried on the next visit.
            }
        }

    private fun serviceDate(file: Path): LocalDate? = LocalDate.Formats.ISO.parseOrNull(file.name.substringBefore('_'))

    private fun deleteOldTimetables(firstServiceDate: LocalDate) {
        if (!SystemFileSystem.exists(timetablesDirectory)) return
        for (file in SystemFileSystem.list(timetablesDirectory)) {
            if (!file.name.endsWith(".json") && !file.name.endsWith(".tmp")) continue
            val date = serviceDate(file) ?: continue
            if (date < firstServiceDate) SystemFileSystem.delete(file, mustExist = false)
        }
    }

    private suspend inline fun <reified T> readCachedList(
        file: Path,
        now: Instant,
    ): List<T>? =
        withContext(Dispatchers.IO) {
            val [fetchedAt, items] = read<CachedList<T>>(file) ?: return@withContext null
            items.takeIf { fetchedAt.isFreshAt(now) }
        }

    private suspend inline fun <reified T> writeCache(
        file: Path,
        data: T,
    ) = withContext(Dispatchers.IO) {
        try {
            write(file, data)
        } catch (_: IOException) {
            // A failed cache write must not hide a successful download.
        }
    }

    suspend fun readFavorites(): Map<String, Station> =
        favoritesLock.withLock {
            withContext(Dispatchers.IO) {
                read<List<Station>>(favoritesFile).orEmpty().associateBy { it.id }
            }
        }

    suspend fun saveFavorites(stations: Collection<Station>) =
        withContext(NonCancellable) {
            favoritesLock.withLock {
                withContext(Dispatchers.IO) { write(favoritesFile, stations.toList()) }
            }
        }

    private inline fun <reified T> read(
        file: Path,
        json: Json = Json,
    ): T? =
        try {
            val text = SystemFileSystem.source(file).buffered().use { it.readString() }
            json.decodeFromString<T>(text)
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private inline fun <reified T> write(
        file: Path,
        data: T,
    ) {
        val directory = requireNotNull(file.parent)
        SystemFileSystem.createDirectories(directory)
        // Two overlapping loads can finish writing the same cache entry.
        val temporary = Path(directory, "${file.name}.${Random.nextLong()}.tmp")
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
