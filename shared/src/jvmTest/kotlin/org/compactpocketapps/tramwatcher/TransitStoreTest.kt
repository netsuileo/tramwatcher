package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.compactpocketapps.tramwatcher.model.ScheduleKey
import org.compactpocketapps.tramwatcher.model.ScheduledDeparture
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.model.Transport
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class TransitStoreTest {
    private val stops = listOf(Station("701", "Вонсовского", 209), Station("702", "Вонсовского"))

    @Test
    fun startupDeletesExpiredFilesButKeepsFreshCachesAndFavorites() =
        runBlocking {
            val directory = createTempDirectory().toFile()

            fun reopen() = TransitStore(directory.path, directory.path)
            val now = Instant.parse("2026-12-29T19:30:00Z")
            val expired = now - 24.hours
            val fresh = expired + 1.seconds
            val route = StationRoute(Transport.BUS, "42")
            val key = ScheduleKey(701, route, LocalDate(2026, 12, 29))
            val overnight = key.copy(stationId = 702)
            try {
                val store = reopen()
                store.removeExpiredCaches(now)
                store.saveFavorites(stops)
                store.saveCatalog(stops, expired)
                store.saveRoutes(701, listOf(route), expired)
                store.saveTimetable(key, emptyList(), expired)
                val oldTimetable = directory.resolve("timetables").listFiles()!!.single()
                store.saveRoutes(702, listOf(route), fresh)
                store.saveTimetable(overnight, emptyList(), fresh)
                val unrelated = directory.resolve("routes/notes.json")
                unrelated.writeText("""{"fetchedAt":"$expired"}""")

                val restarted = reopen()
                restarted.removeExpiredCaches(now)

                assertFalse(directory.resolve("catalog.json").exists())
                assertFalse(directory.resolve("routes/701.json").exists())
                assertFalse(oldTimetable.exists())
                assertTrue(unrelated.exists())
                assertEquals(listOf(route), restarted.readRoutes(702, now))
                assertEquals(emptyList(), restarted.readTimetable(overnight, now))
                assertEquals(stops, restarted.readFavorites().values.toList())

                restarted.saveCatalog(stops, fresh)
                restarted.removeExpiredCaches(now)
                assertEquals(stops, restarted.readCatalog(now))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun expiresRoutesAndTimetablesAt24HoursAndIgnoresCorruption() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            val now = Instant.parse("2026-12-29T04:00:00Z")
            val route = StationRoute(Transport.BUS, "42А/1")
            val key = ScheduleKey(701, route, LocalDate(2026, 12, 29))
            val departures = listOf(ScheduledDeparture(now + 2.hours, "Центр"))
            try {
                store.saveRoutes(701, listOf(route), now)
                store.saveTimetable(key, departures, now)
                assertEquals(listOf(route), store.readRoutes(701, now + 23.hours))
                assertEquals(departures, store.readTimetable(key, now + 23.hours))
                assertNull(store.readRoutes(701, now + 24.hours))
                assertNull(store.readTimetable(key, now + 24.hours))
                assertNull(store.readTimetable(key, now - 1.seconds))
                assertNull(store.readTimetable(key.copy(stationId = 702), now))
                assertNull(store.readTimetable(key.copy(route = route.copy(type = Transport.ROUTE_TAXI)), now))

                directory.resolve("routes/701.json").writeText("invalid")
                directory
                    .resolve("timetables")
                    .listFiles()!!
                    .single()
                    .writeText("invalid")
                assertNull(store.readRoutes(701, now))
                assertNull(store.readTimetable(key, now))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun expiresAndCleansSubroutesByRouteIdAt24Hours() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            val fetchedAt = Instant.parse("2026-12-29T04:00:00Z")
            val expiresAt = fetchedAt + 24.hours
            val variants = listOf(Subroute(9, "Short", false, stops))
            try {
                store.saveSubroutes(81, variants, fetchedAt)
                store.saveSubroutes(82, variants, fetchedAt + 1.seconds)
                val restarted = TransitStore(directory.path, directory.path)
                assertEquals(variants, restarted.readSubroutes(81, expiresAt - 1.seconds))
                assertNull(restarted.readSubroutes(81, expiresAt))
                restarted.removeExpiredCaches(expiresAt)
                assertFalse(directory.resolve("subroutes/81.json").exists())
                assertEquals(variants, restarted.readSubroutes(82, expiresAt))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun skipsEmptySubroutesAndIgnoresLegacyEmptyEntries() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            val now = Instant.parse("2026-12-29T04:00:00Z")
            val file = directory.resolve("subroutes/81.json")
            try {
                store.saveSubroutes(81, emptyList(), now)
                assertFalse(file.exists())
                file.parentFile.mkdirs()
                file.writeText("""{"fetchedAt":"$now","items":[]}""")
                assertNull(store.readSubroutes(81, now))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun removesOnlyServiceDaysBeforeTheCutoff() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            val now = Instant.parse("2026-12-29T19:00:00Z")
            val route = StationRoute(Transport.TRAM, "7")
            val yesterday = ScheduleKey(15816, route, LocalDate(2026, 12, 29))
            val today = yesterday.copy(date = LocalDate(2026, 12, 30))
            try {
                store.saveTimetable(yesterday, emptyList(), now)
                store.saveTimetable(today, emptyList(), now)
                store.removeTimetablesBefore(yesterday.date)
                assertEquals(emptyList(), store.readTimetable(yesterday, now))
                store.removeTimetablesBefore(today.date)
                assertNull(store.readTimetable(yesterday, now))
                assertEquals(emptyList(), store.readTimetable(today, now))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun expiresCatalogButKeepsFavoritesAcrossRestarts() =
        runBlocking {
            val directory = createTempDirectory().toFile()

            fun reopen() = TransitStore(File(directory, "data").path, File(directory, "cache").path)
            try {
                val now = Instant.parse("2026-12-29T18:00:00Z")
                val store = reopen()
                assertNull(store.readCatalog(now))
                store.saveCatalog(stops, now)
                store.saveFavorites(stops)

                val restored = reopen()
                assertEquals(stops, restored.readCatalog(now + 24.hours - 1.seconds))
                assertNull(restored.readCatalog(now + 24.hours))
                assertNull(restored.readCatalog(now - 1.seconds))
                assertEquals(stops, restored.readFavorites().values.toList())
                restored.saveFavorites(stops.drop(1))
                assertEquals(mapOf("702" to stops.last()), reopen().readFavorites())
                restored.saveFavorites(emptyList())
                assertEquals(emptyMap(), reopen().readFavorites())
            } finally {
                directory.deleteRecursively()
            }
            Unit
        }
}
