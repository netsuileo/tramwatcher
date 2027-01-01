package org.compactpocketapps.tramwatcher.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.compactpocketapps.tramwatcher.model.Station
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PortalApiTest {
    @Test
    fun sendsPortalEnvelopeAndReturnsOnlyData() =
        runBlocking {
            val clientIds = mutableListOf<Long>()
            var tokenFetches = 0
            val client =
                HttpClient(MockEngine) {
                    engine {
                        addHandler { request ->
                            if (request.method == HttpMethod.Get) {
                                assertEquals(
                                    "https://s3.spb.sprinthost.ru/s3-918546/its.time.to.take.that.tram.txt",
                                    request.url.toString(),
                                )
                                tokenFetches++
                                return@addHandler respond(" test-token\n")
                            }
                            val body = request.body as TextContent
                            val envelope = Json.parseToJsonElement(body.text).jsonObject
                            val data = envelope.getValue("data").jsonObject
                            val command = envelope.getValue("cd").jsonPrimitive.content

                            assertEquals(HttpMethod.Post, request.method)
                            assertEquals("xn--80axnakf7a.xn--80acgfbsl1azdqr.xn--p1ai", request.url.host)
                            assertEquals(
                                "/php/apiRequest.php?$command",
                                request.url.toString().substringAfter(request.url.host),
                            )
                            assertEquals("text", body.contentType.contentType)
                            assertEquals("plain", body.contentType.contentSubtype)
                            assertEquals("UTF-8", body.contentType.parameter("charset"))
                            assertEquals(JsonPrimitive("test-token"), envelope["t"])
                            assertEquals(JsonPrimitive(26), envelope["ct"])
                            assertEquals(JsonPrimitive(66002), envelope["reg"])
                            assertEquals(JsonPrimitive(-1), envelope["w"])
                            clientIds += data.getValue("wuid").jsonPrimitive.long

                            when (command) {
                                "getStations.php" -> {
                                    assertEquals(JsonPrimitive("Площадь"), data["q"])
                                    respond("""{"r":"ok","data":[{"id":"12345","name":"Площадь","direction":90}],"extra":true}""")
                                }

                                "getStationRoutes.php" -> {
                                    assertEquals(JsonPrimitive(12345), data["sid"])
                                    respond("""{"r":"ok","data":[{"number":7,"routeTypeId":0},{"number":"7А","routeTypeId":4}]}""")
                                }

                                "getStationForecasts.php" -> {
                                    assertEquals(JsonPrimitive(12345), data["sid"])
                                    respond(
                                        """{"r":"ok","data":[
                                    {"routeTypeId":4,"routeNumber":7,"arrivalTimeInSec":120,"whereGo":"Центр"},
                                    {"routeTypeId":1}
                                ]}""",
                                    )
                                }

                                "getStationSchedulesFull.php" -> {
                                    assertEquals(JsonPrimitive(12345), data["sid"])
                                    assertEquals(JsonPrimitive("7"), data["rnum"])
                                    assertEquals(JsonPrimitive("Тр"), data["rtype"])
                                    assertEquals(JsonPrimitive("2026-12-29"), data["date"])
                                    respond(
                                        """{"r":"ok","data":{
                                    "points":[{"time":"1.00:14:00","subroute":{"lastStation":{"name":"Центр"}}}],
                                    "intervals":[{"startTime":"23:00:00","endTime":"1.00:30:00","intervalInMin":10}]
                                }}""",
                                    )
                                }

                                else -> {
                                    error("Unexpected command: $command")
                                }
                            }
                        }
                    }
                }
            val api = PortalApi(PortalHttpClient(client, PortalTokenCache()))
            try {
                assertEquals(listOf(Station("12345", "Площадь", 90)), api.getStations(" Площадь "))
                assertEquals(
                    listOf(StationRouteResponse("7", 0), StationRouteResponse("7А", 4)),
                    api.getStationRoutes(12345),
                )
                assertEquals(
                    listOf(StationForecastResponse(4, "7", 120, "Центр"), StationForecastResponse(1)),
                    api.getStationForecasts(12345),
                )
                val schedule = api.getStationSchedulesFull(12345, "7", LocalDate(2026, 12, 29), "Тр")
                val destination = ScheduleSubrouteResponse(ScheduleDestinationResponse("Центр"))
                assertEquals(listOf(SchedulePointResponse("1.00:14:00", destination)), schedule.points)
                assertEquals(1, tokenFetches)
                assertEquals(4, clientIds.size)
                assertEquals(1, clientIds.toSet().size)
                assertTrue(clientIds.first().toString().length == 12)
            } finally {
                api.close()
            }
        }

    @Test
    fun rejectsHttpErrorsAndUnsuccessfulOrMalformedResponses() =
        runBlocking {
            val responses =
                listOf(
                    Triple(HttpStatusCode.ServiceUnavailable, "", "Portal returned HTTP 503."),
                    Triple(HttpStatusCode.OK, """{"r":"error"}""", "Request rejected. Check your portal session."),
                    Triple(HttpStatusCode.OK, "not JSON", "Unexpected portal response: expected a JSON object."),
                    Triple(HttpStatusCode.OK, "[]", "Unexpected portal response: expected a JSON object."),
                    Triple(HttpStatusCode.OK, """{"r":"ok"}""", "Unexpected portal response: missing data."),
                    Triple(HttpStatusCode.OK, """{"r":"ok","data":null}""", "Unexpected portal response: missing data."),
                )
            for ([status, body, expectedMessage] in responses) {
                val client =
                    HttpClient(MockEngine) {
                        engine {
                            addHandler { respond("test-token") }
                            addHandler { respond(body, status) }
                        }
                    }
                val api = PortalApi(PortalHttpClient(client, PortalTokenCache()))
                try {
                    val error = assertFailsWith<PortalApiException> { api.getStationForecasts(12345) }
                    assertEquals(expectedMessage, error.message)
                } finally {
                    api.close()
                }
            }
        }

    @Test
    fun checksPortalStatusBeforeDecodingStationData() =
        runBlocking {
            val client =
                HttpClient(MockEngine) {
                    engine {
                        addHandler { respond("test-token") }
                        addHandler { respond("""{"r":"error","data":{"reason":"invalid token"}}""") }
                        addHandler { respond("""{"r":"ok","data":[{"id":12345}]}""") }
                    }
                }
            val api = PortalApi(PortalHttpClient(client, PortalTokenCache()))
            try {
                val rejection = assertFailsWith<PortalApiException> { api.getStations("Площадь") }
                assertEquals("Request rejected. Check your portal session.", rejection.message)
                val malformed = assertFailsWith<PortalApiException> { api.getStations("Площадь") }
                assertEquals("Unexpected portal response: expected a station list.", malformed.message)
            } finally {
                api.close()
            }
        }

    @Test
    fun retriesFailedTokenFetchesAndReusesTheTokenAcrossClients() =
        runBlocking {
            val cache = PortalTokenCache()
            val client =
                HttpClient(MockEngine) {
                    engine {
                        addHandler { request ->
                            assertEquals(HttpMethod.Get, request.method)
                            respond("", HttpStatusCode.ServiceUnavailable)
                        }
                        addHandler { request ->
                            assertEquals(HttpMethod.Get, request.method)
                            respond(" \n")
                        }
                        addHandler { request ->
                            assertEquals(HttpMethod.Get, request.method)
                            respond("test-token")
                        }
                        addHandler { request ->
                            assertEquals(HttpMethod.Post, request.method)
                            respond("""{"r":"ok","data":[]}""")
                        }
                    }
                }
            val api = PortalApi(PortalHttpClient(client, cache))
            try {
                val unavailable = assertFailsWith<PortalApiException> { api.getStations("Площадь") }
                assertEquals("Token server returned HTTP 503.", unavailable.message)
                val empty = assertFailsWith<PortalApiException> { api.getStations("Площадь") }
                assertEquals("Token server returned an empty token.", empty.message)
                assertTrue(api.getStations("Площадь").isEmpty())
            } finally {
                api.close()
            }

            val nextClient =
                HttpClient(MockEngine) {
                    engine {
                        addHandler { request ->
                            assertEquals(HttpMethod.Post, request.method)
                            val body = request.body as TextContent
                            val envelope = Json.parseToJsonElement(body.text).jsonObject
                            assertEquals(JsonPrimitive("test-token"), envelope["t"])
                            respond("""{"r":"ok","data":[]}""")
                        }
                    }
                }
            val nextApi = PortalApi(PortalHttpClient(nextClient, cache))
            try {
                assertTrue(nextApi.getStations("Площадь").isEmpty())
            } finally {
                nextApi.close()
            }
        }
}
