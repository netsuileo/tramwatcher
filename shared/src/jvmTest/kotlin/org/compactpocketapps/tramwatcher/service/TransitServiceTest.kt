package org.compactpocketapps.tramwatcher.service

import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.jsonPrimitive
import org.compactpocketapps.tramwatcher.api.StationRouteResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.model.Transport
import org.compactpocketapps.tramwatcher.storage.StationStore
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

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
    fun searchesOneCatalogByNameOrIdAndKeepsDistinctBoardingPoints() =
        runBlocking {
            var requests = 0
            val directory = createTempDirectory().toFile()
            val service =
                TransitService(
                    StationStore(directory.path, directory.path),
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
    fun reopensCachedServiceDaysWithANewWindowButAlwaysRequestsPredictions() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val routeRequests = AtomicInteger()
            val scheduleRequests = AtomicInteger()
            val predictionRequests = AtomicInteger()

            suspend fun visit(hour: Int): Timetable {
                val store = StationStore(directory.path, directory.path)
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

                assertEquals(listOf(Departure("Bus 42", null, "14:00")), visit(15).departures)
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
            val store = StationStore(directory.path, blockedCache.path)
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
                val [departures, incomplete] = assertIs<LoadState.Ready<Timetable>>(service.schedule(station, routes)).data
                assertFalse(incomplete)
                assertEquals(listOf(Departure("Bus 42", null, "15:00")), departures)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }
}
