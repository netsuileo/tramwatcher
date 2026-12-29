package org.compactpocketapps.tramwatcher

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class TransitServiceTest {
    private fun portal(response: (JsonObject) -> String): PortalApi {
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
    fun mapsPortalRoutesToDisplayRoutesAndDropsDuplicates() {
        assertEquals(
            listOf(
                StationRoute(Transport.TRAM, "7"),
                StationRoute(Transport.TROLLEYBUS, "5"),
                StationRoute(null, "99"),
            ),
            StationRoute.from(
                listOf(
                    StationRouteResponse("7", 0),
                    StationRouteResponse("7", 4),
                    StationRouteResponse("5", 2),
                    StationRouteResponse("5", 2),
                    StationRouteResponse("99", 9),
                ),
            ),
        )
    }

    @Test
    fun combinesServiceDaysAndKeepsAvailableRoutesWhenOneFails() = runBlocking {
        val api = portal { data ->
            when {
                data.getValue("rtype").jsonPrimitive.content == "Тр" -> """{"r":"error"}"""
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
            val routes = listOf(StationRoute(Transport.BUS, "7"), StationRoute(Transport.TRAM, "3"))
            val timetable = loadTimetable(api, 701, routes, Instant.parse("2026-12-29T18:30:00Z"))
            assertTrue(timetable.incomplete)
            assertEquals(
                listOf(
                    Departure("Bus 7", null, "00:05"),
                    Departure("Bus 7", null, "00:15"),
                    Departure("Bus 7", null, "00:40"),
                ),
                timetable.departures,
            )
        } finally {
            api.close()
        }
    }
}
