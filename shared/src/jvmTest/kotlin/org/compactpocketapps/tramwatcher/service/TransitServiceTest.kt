package org.compactpocketapps.tramwatcher.service

import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.api.StationRouteResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.model.Transport
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Clock

class TransitServiceTest {
    @Test
    fun mapsPortalRoutesToDisplayRoutesAndDropsDuplicates() {
        val routes =
            listOf(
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
    fun retriesEmptySubroutesThenCachesAllVariantsInPortalOrder() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            var requests = 0
            val api =
                portal { command, data ->
                    requests++
                    assertEquals("getRouteById.php", command)
                    assertEquals(JsonPrimitive(81), data["id"])
                    if (requests == 1) return@portal """{"r":"ok","data":{"subroutes":[]}}"""
                    """{"r":"ok","data":{"subroutes":[
                        {"id":9,"name":"Short","isMain":false,"forwardDirection":false,"points":[{}],
                         "stations":[{"id":702,"name":"B","direction":-1},{"id":701,"name":"A","direction":null}]},
                        {"id":8,"name":"Full","isMain":true,"stations":[{"id":701,"name":"A","direction":370}]}
                    ]}}"""
                }
            val service = TransitService(store, api)
            val expected =
                listOf(
                    Subroute(9, "Short", false, listOf(Station("702", "B", 359), Station("701", "A"))),
                    Subroute(8, "Full", true, listOf(Station("701", "A", 10))),
                )
            try {
                assertEquals(LoadState.Ready(emptyList<Subroute>()), service.subroutes(81))
                assertEquals(LoadState.Ready(expected), service.subroutes(81))
                assertEquals(LoadState.Ready(expected), service.subroutes(81))
                assertEquals(2, requests)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }

    @Test
    fun refreshesLegacyRoutesAndKeepsForecastIdentifiers() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val store = TransitStore(directory.path, directory.path)
            val station = Station("701", "A")
            val api =
                portal { command, _ ->
                    when (command) {
                        "getStationRoutes.php" -> {
                            """{"r":"ok","data":[{"number":42,"routeTypeId":1,"id":81,"name":"Full"}]}"""
                        }

                        "getStationForecasts.php" -> {
                            """{"r":"ok","data":[{"routeTypeId":1,"routeNumber":42,"arrivalTimeInSec":60,
                                "routeId":81,"subrouteId":9,"tracking":{}}]}"""
                        }

                        else -> {
                            error("Unexpected command: $command")
                        }
                    }
                }
            val service = TransitService(store, api)
            try {
                val routesDirectory = directory.resolve("routes")
                routesDirectory.mkdir()
                routesDirectory.resolve("701.json").writeText(
                    """{"fetchedAt":"${Clock.System.now()}","items":[{"type":"BUS","number":"42"}]}""",
                )
                val expected = listOf(StationRoute(Transport.BUS, "42", 81, "Full"))
                assertEquals(LoadState.Ready(expected), service.routes(station))
                assertEquals(expected, store.readRoutes(701))
                val predictions = assertIs<LoadState.Ready<Predictions>>(service.predictions(station)).data.departures
                assertEquals(81, predictions.single().routeId)
                assertEquals(9, predictions.single().subrouteId)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }

    @Test
    fun searchesOneCatalogByNameOnlyAndKeepsDistinctBoardingPoints() =
        runBlocking {
            var requests = 0
            val directory = createTempDirectory().toFile()
            val service =
                TransitService(
                    TransitStore(directory.path, directory.path),
                    portal { _, data ->
                        requests++
                        assertEquals("", data.getValue("q").jsonPrimitive.content)
                        """{"r":"ok","data":[
                {"id":701,"name":"Вонсовского","direction":-151},
                {"id":702,"name":"Вонсовского","direction":null}
            ]}"""
                    },
                )
            try {
                val catalog = assertIs<LoadState.Ready<StationCatalog>>(service.loadCatalog()).data
                val matches = catalog.search(" ВОНС ")
                assertEquals(listOf("701", "702"), matches.map { it.id })
                assertEquals(emptyList(), catalog.search("701"))
                assertEquals(209, matches.first().direction)
                assertEquals("Southwest · #701", matches.first().subtitle)
                assertEquals("#702", matches.last().subtitle)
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
    fun reopensCachedServiceDaysWithANewWindowButAlwaysRequestsPredictions() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val routeRequests = AtomicInteger()
            val scheduleRequests = AtomicInteger()
            val predictionRequests = AtomicInteger()

            suspend fun visit(hour: Int): Timetable {
                val store = TransitStore(directory.path, directory.path)
                val api =
                    portal { command, data ->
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

                            else -> {
                                error("Unexpected command: $command")
                            }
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

                assertEquals(listOf(Departure("Bus 42", null, "14:00", tomorrow = true)), visit(15).departures)
                assertEquals(1, routeRequests.get())
                assertEquals(4, scheduleRequests.get())
                assertEquals(2, predictionRequests.get())
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun returnsDownloadedRoutesAndDeparturesWhenCacheIsUnwritable() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val blockedCache = directory.resolve("cache")
            blockedCache.writeText("A file prevents the cache directory from being created.")
            val store = TransitStore(directory.path, blockedCache.path)
            val api =
                portal { command, _ ->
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
                val [departures, incomplete] =
                    assertIs<LoadState.Ready<Timetable>>(
                        service.schedule(
                            station,
                            routes,
                        ),
                    ).data
                assertFalse(incomplete)
                assertEquals(listOf(Departure("Bus 42", null, "15:00")), departures)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }
}
