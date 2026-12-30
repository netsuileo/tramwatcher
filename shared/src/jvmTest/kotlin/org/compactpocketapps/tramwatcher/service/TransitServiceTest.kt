package org.compactpocketapps.tramwatcher.service

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.compactpocketapps.tramwatcher.api.PortalApi
import org.compactpocketapps.tramwatcher.api.PortalHttpClient
import org.compactpocketapps.tramwatcher.api.PortalTokenCache
import org.compactpocketapps.tramwatcher.api.StationRouteResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.model.Transport
import org.compactpocketapps.tramwatcher.storage.StationStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class TransitServiceTest {
    private fun withStore(test: suspend (StationStore) -> Unit) = runBlocking {
        val directory = createTempDirectory().toFile()
        try {
            test(StationStore(directory.path, directory.path))
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun portal(response: suspend (String, JsonObject) -> String): PortalApi {
        val client = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    if (request.method == HttpMethod.Get) return@addHandler respond("test-token")
                    val body = (request.body as TextContent).text
                    val envelope = Json.parseToJsonElement(body).jsonObject
                    val command = envelope.getValue("cd").jsonPrimitive.content
                    respond(response(command, envelope.getValue("data").jsonObject))
                }
            }
        }
        return PortalApi(PortalHttpClient(client, PortalTokenCache()))
    }

    @Test
    fun mapsPortalRoutesToDisplayRoutesAndDropsDuplicates() {
        val routes = listOf(
            StationRouteResponse("7", 0),
            StationRouteResponse("7", 4),
            StationRouteResponse("35", 2),
            StationRouteResponse("35", 2),
            StationRouteResponse("99", 9),
            StationRouteResponse("100", 9),
        )

        assertEquals(
            listOf(
                StationRoute(Transport.TRAM, "7"),
                StationRoute(Transport.TROLLEYBUS, "35"),
                StationRoute(Transport.BUS, "99"),
                StationRoute(null, "100"),
            ),
            stationRoutesFrom(routes),
        )
    }

    @Test
    fun searchesOneCatalogByNameOrIdAndKeepsDistinctBoardingPoints() = runBlocking {
        var requests = 0
        val directory = createTempDirectory().toFile()
        val service = TransitService(
            StationStore(directory.path, directory.path),
            portal { _, data ->
                requests++
                assertEquals("", data.getValue("q").jsonPrimitive.content)
                """{"r":"ok","data":[
                {"id":701,"name":"Вонсовского","direction":-151},
                {"id":701,"name":"Вонсовского","direction":-151},
                {"id":702,"name":"Вонсовского","direction":null}
            ]}"""
            },
        )
        try {
            val catalog = assertIs<LoadState.Ready<StationCatalog>>(service.loadCatalog()).data
            assertEquals(listOf("701", "702"), catalog.search(" ВОНС ").map { it.id })
            val station = catalog.search("701").single()
            assertEquals(209, station.direction)
            assertEquals("#701 SW", station.subtitle)
            assertEquals("#702", catalog.search("702").single().subtitle)
            assertIs<LoadState.Ready<StationCatalog>>(service.loadCatalog())
            assertEquals(1, requests)
            directory.resolve("catalog.json").writeText("invalid json")
            assertIs<LoadState.Ready<StationCatalog>>(service.loadCatalog())
            assertEquals(2, requests)
        } finally {
            service.close()
            directory.deleteRecursively()
        }
    }

    @Test
    fun reopensCachedServiceDaysWithANewWindowButAlwaysRequestsPredictions() = runBlocking {
        val directory = createTempDirectory().toFile()
        val routeRequests = AtomicInteger()
        val scheduleRequests = AtomicInteger()
        val predictionRequests = AtomicInteger()

        suspend fun visit(hour: Int): Timetable {
            val store = StationStore(directory.path, directory.path)
            val api = portal { command, data ->
                when (command) {
                    "getStationRoutes.php" -> {
                        routeRequests.incrementAndGet()
                        """{"r":"ok","data":[{"number":42,"routeTypeId":1},{"number":39,"routeTypeId":2}]}"""
                    }

                    "getStationForecasts.php" -> {
                        predictionRequests.incrementAndGet()
                        """{"r":"ok","data":[]}"""
                    }

                    "getStationSchedulesFull.php" -> {
                        scheduleRequests.incrementAndGet()
                        val number = data.getValue("rnum").jsonPrimitive.content
                        val date = data.getValue("date").jsonPrimitive.content
                        when {
                            number == "39" -> """{"r":"ok","data":{"points":[]}}"""
                            date == "2026-12-30" -> """{"r":"ok","data":{"points":[{"time":"11:00"}]}}"""
                            else -> """{"r":"ok","data":{"points":[{"time":"14:00"}]}}"""
                        }
                    }

                    else -> error("Unexpected command: $command")
                }
            }
            val service = TransitService(store, api)
            val station = Station("701", "Вонсовского")
            try {
                assertIs<LoadState.Ready<*>>(service.predictions(station))
                val routes = assertIs<LoadState.Ready<List<StationRoute>>>(service.routes(station)).data
                val now = LocalDateTime(2026, 12, 30, hour, 0).toInstant(cityTimeZone)
                return loadTimetable(api, store, 701, routes, now)
            } finally {
                service.close()
            }
        }

        try {
            assertEquals(listOf(Departure("Bus 42", null, "11:00")), visit(10).departures)
            assertEquals(1, routeRequests.get())
            assertEquals(4, scheduleRequests.get())
            assertEquals(1, predictionRequests.get())

            assertEquals(listOf(Departure("Bus 42", null, "14:00")), visit(15).departures)
            assertEquals(1, routeRequests.get())
            assertEquals(4, scheduleRequests.get())
            assertEquals(2, predictionRequests.get())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun returnsDownloadedRoutesAndDeparturesWhenCacheIsUnwritable() = runBlocking {
        val directory = createTempDirectory().toFile()
        val blockedCache = directory.resolve("cache")
        blockedCache.writeText("A file prevents the cache directory from being created.")
        val store = StationStore(directory.path, blockedCache.path)
        val api = portal { command, _ ->
            when (command) {
                "getStationRoutes.php" -> """{"r":"ok","data":[{"number":42,"routeTypeId":1}]}"""
                "getStationSchedulesFull.php" -> """{"r":"ok","data":{"points":[{"time":"15:00"}]}}"""
                else -> error("Unexpected command: $command")
            }
        }
        val service = TransitService(store, api)
        val station = Station("701", "Вонсовского")
        try {
            val routes = assertIs<LoadState.Ready<List<StationRoute>>>(service.routes(station)).data
            val timetable = assertIs<LoadState.Ready<Timetable>>(service.schedule(station, routes)).data
            assertFalse(timetable.incomplete)
            assertEquals(listOf(Departure("Bus 42", null, "15:00")), timetable.departures)
        } finally {
            service.close()
            directory.deleteRecursively()
        }
    }

    @Test
    fun retriesIncompleteDaysWithoutRefetchingSuccessfulDays() = withStore { store ->
        val todayRequests = AtomicInteger()
        val tomorrowRequests = AtomicInteger()
        val api = portal { _, data ->
            if (data.getValue("date").jsonPrimitive.content == "2026-12-30") {
                todayRequests.incrementAndGet()
                """{"r":"ok","data":{"points":[]}}"""
            } else {
                when (tomorrowRequests.incrementAndGet()) {
                    1 -> """{"r":"error"}"""
                    2 -> """{"r":"ok","data":{"points":[{"time":"08:00"},{"time":"bad"}]}}"""
                    else -> """{"r":"ok","data":{"points":[{"time":"09:00"}]}}"""
                }
            }
        }
        val routes = listOf(StationRoute(Transport.BUS, "42"))
        val now = LocalDateTime(2026, 12, 30, 12, 0).toInstant(cityTimeZone)
        try {
            assertTrue(loadTimetable(api, store, 701, routes, now).incomplete)
            val partial = loadTimetable(api, store, 701, routes, now)
            assertTrue(partial.incomplete)
            assertEquals("08:00", partial.departures.single().time)
            val recovered = loadTimetable(api, store, 701, routes, now)
            assertFalse(recovered.incomplete)
            assertEquals("09:00", recovered.departures.single().time)
            assertEquals(1, todayRequests.get())
            assertEquals(3, tomorrowRequests.get())
        } finally {
            api.close()
        }
    }

    @Test
    fun limitsConcurrentScheduleRequestsToFour() = withStore { store ->
        val active = AtomicInteger()
        val total = AtomicInteger()
        val firstBatchReady = CompletableDeferred<Unit>()
        val api = portal { _, _ ->
            total.incrementAndGet()
            val inFlight = active.incrementAndGet()
            try {
                assertTrue(inFlight <= 4, "Observed $inFlight simultaneous requests")
                // Hold the first batch until all four permits are in use.
                if (inFlight == 4) firstBatchReady.complete(Unit)
                firstBatchReady.await()
                """{"r":"ok","data":{"points":[]}}"""
            } finally {
                active.decrementAndGet()
            }
        }
        val routes = (40..43).map { StationRoute(Transport.BUS, it.toString()) }
        val now = LocalDateTime(2026, 12, 30, 12, 0).toInstant(cityTimeZone)
        try {
            withTimeout(5_000) { loadTimetable(api, store, 701, routes, now) }
            assertEquals(8, total.get())
        } finally {
            api.close()
        }
    }

    @Test
    fun mergesOvernightAndEarlyMorningDeparturesAfterMidnight() = withStore { store ->
        val api = portal { _, data ->
            val times = when (val date = data.getValue("date").jsonPrimitive.content) {
                "2026-12-29" -> listOf("23:59", "24:09", "24:15", "1.00:20:00")
                "2026-12-30" -> listOf("00:12", "00:15", "06:00")
                "2026-12-31" -> listOf("00:05", "00:10", "00:11")
                else -> error("Unexpected service date: $date")
            }
            val points = times.joinToString { time -> """{"time":"$time"}""" }
            """{"r":"ok","data":{"points":[$points]}}"""
        }
        val now = LocalDateTime(2026, 12, 30, 0, 10).toInstant(cityTimeZone)
        val routes = listOf(StationRoute(Transport.TRAM, "7"))
        try {
            val timetable = loadTimetable(api, store, 15816, routes, now)

            assertFalse(timetable.incomplete)
            // Yesterday's 24:15 and today's 00:15 are the same trip. The last two are tomorrow.
            assertEquals(
                listOf("00:12", "00:15", "00:20", "06:00", "00:05", "00:10"),
                timetable.departures.map { it.time },
            )
        } finally {
            api.close()
        }
    }

    @Test
    fun includesYesterdayOnlyBeforeFourInTheMorning() = withStore { store ->
        val requestedDates = ConcurrentHashMap.newKeySet<String>()
        val api = portal { _, data ->
            requestedDates += data.getValue("date").jsonPrimitive.content
            """{"r":"ok","data":{"points":[]}}"""
        }
        val routes = listOf(StationRoute(Transport.BUS, "42"))
        try {
            val beforeCutoff = LocalDateTime(2026, 12, 30, 3, 59).toInstant(cityTimeZone)
            loadTimetable(api, store, 701, routes, beforeCutoff)
            assertEquals(setOf("2026-12-29", "2026-12-30", "2026-12-31"), requestedDates)

            requestedDates.clear()
            val atCutoff = LocalDateTime(2026, 12, 30, 4, 0).toInstant(cityTimeZone)
            // Use another stop so the first lookup cannot satisfy this one from disk.
            loadTimetable(api, store, 702, routes, atCutoff)
            assertEquals(setOf("2026-12-30", "2026-12-31"), requestedDates)
        } finally {
            api.close()
        }
    }

    @Test
    fun combinesServiceDaysAndKeepsAvailableRoutesWhenOneFails() = withStore { store ->
        val api = portal { _, data ->
            when {
                data.getValue("rtype").jsonPrimitive.content == "Т" -> """{"r":"error"}"""
                data.getValue("date").jsonPrimitive.content == "2026-12-29" -> {
                    assertEquals("А", data.getValue("rtype").jsonPrimitive.content)
                    """{"r":"ok","data":{
                        "points":[{"time":"23:20"},{"time":"1.00:15:00"},{"time":"24:15"}],
                        "intervals":[{"startTime":"23:00","endTime":"00:30","intervalInMin":10}]
                    }}"""
                }

                else -> """{"r":"ok","data":{"points":[{"time":"00:05"},{"time":"00:40"}]}}"""
            }
        }
        try {
            val routes = stationRoutesFrom(listOf(StationRouteResponse("42", 9), StationRouteResponse("39", 9)))
            val timetable = loadTimetable(api, store, 701, routes, Instant.parse("2026-12-29T18:30:00Z"))
            assertTrue(timetable.incomplete)
            assertEquals(
                listOf(
                    Departure("Bus 42", null, "00:05"),
                    Departure("Bus 42", null, "00:15"),
                    Departure("Bus 42", null, "00:40"),
                ),
                timetable.departures,
            )
        } finally {
            api.close()
        }
    }
}
