package org.compactpocketapps.tramwatcher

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
    private fun portal(response: suspend (JsonObject) -> String): PortalApi {
        val client = HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    if (request.method == HttpMethod.Get) return@addHandler respond("test-token")
                    val body = (request.body as TextContent).text
                    val data = Json.parseToJsonElement(body).jsonObject.getValue("data").jsonObject
                    respond(response(data))
                }
            }
        }
        return PortalApi(PortalHttpClient(client, PortalTokenCache()))
    }

    @Test
    fun searchesOneCatalogByNameOrIdAndKeepsDistinctBoardingPoints() = runBlocking {
        var requests = 0
        val directory = createTempDirectory().toFile()
        val service = TransitService(
            StationStore(directory.path, directory.path),
            portal { data ->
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
    fun limitsConcurrentScheduleRequestsToFour() = runBlocking {
        val active = AtomicInteger()
        val total = AtomicInteger()
        val firstBatchReady = CompletableDeferred<Unit>()
        val api = portal {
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
            withTimeout(5_000) { loadTimetable(api, 701, routes, now) }
            assertEquals(8, total.get())
        } finally {
            api.close()
        }
    }

    @Test
    fun mergesOvernightAndEarlyMorningDeparturesAfterMidnight() = runBlocking {
        val api = portal { data ->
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
            val timetable = loadTimetable(api, 15816, routes, now)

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
    fun includesYesterdayOnlyBeforeFourInTheMorning() = runBlocking {
        val requestedDates = ConcurrentHashMap.newKeySet<String>()
        val api = portal { data ->
            requestedDates += data.getValue("date").jsonPrimitive.content
            """{"r":"ok","data":{"points":[]}}"""
        }
        val routes = listOf(StationRoute(Transport.BUS, "42"))
        try {
            val beforeCutoff = LocalDateTime(2026, 12, 30, 3, 59).toInstant(cityTimeZone)
            loadTimetable(api, 701, routes, beforeCutoff)
            assertEquals(setOf("2026-12-29", "2026-12-30", "2026-12-31"), requestedDates)

            requestedDates.clear()
            val atCutoff = LocalDateTime(2026, 12, 30, 4, 0).toInstant(cityTimeZone)
            loadTimetable(api, 701, routes, atCutoff)
            assertEquals(setOf("2026-12-30", "2026-12-31"), requestedDates)
        } finally {
            api.close()
        }
    }

    @Test
    fun combinesServiceDaysAndKeepsAvailableRoutesWhenOneFails() = runBlocking {
        val api = portal { data ->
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
            val routes = StationRoute.from(listOf(StationRouteResponse("42", 9), StationRouteResponse("39", 9)))
            val timetable = loadTimetable(api, 701, routes, Instant.parse("2026-12-29T18:30:00Z"))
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
