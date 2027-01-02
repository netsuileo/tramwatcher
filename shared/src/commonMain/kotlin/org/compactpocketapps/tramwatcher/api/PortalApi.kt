package org.compactpocketapps.tramwatcher.api

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Subroute
import kotlin.random.Random

private const val PORTAL_CLIENT_TYPE = 26
private const val YEKATERINBURG_REGION_ID = 66002

// The portal frontend sends this fixed `w` value for station and route commands.
private const val PORTAL_W_VALUE = -1

private const val MIN_CLIENT_ID = 100_000_000_000L
private const val CLIENT_ID_UPPER_BOUND_EXCLUSIVE = 1_000_000_000_000L

private val portalJson = Json { ignoreUnknownKeys = true }

// The portal expects the same 12-digit client ID for every request in one app run.
private val clientId = Random.nextLong(MIN_CLIENT_ID, CLIENT_ID_UPPER_BOUND_EXCLUSIVE)

internal class PortalApi(
    private val httpClient: PortalHttpClient = PortalHttpClient(),
) {
    suspend fun getStations(query: String): List<Station> {
        val stations =
            request<List<StationResponse>>("getStations.php", "a station list") {
                put("q", query.trim())
            }
        return stations.map { it.toStation() }
    }

    suspend fun getRouteById(routeId: Int): List<Subroute> {
        val route =
            request<RouteResponse>("getRouteById.php", "a route with subroutes") {
                put("id", routeId)
            }
        return route.subroutes.map { [id, name, isMain, stations] ->
            Subroute(id, name, isMain, stations.map { it.toStation() })
        }
    }

    suspend fun getStationRoutes(stationId: Int): List<StationRouteResponse> =
        request("getStationRoutes.php", "a route list") {
            put("sid", stationId)
        }

    suspend fun getStationForecasts(stationId: Int): List<StationForecastResponse> =
        request("getStationForecasts.php", "a forecast list") {
            put("sid", stationId)
        }

    suspend fun getStationSchedulesFull(
        stationId: Int,
        routeNumber: String,
        date: LocalDate,
        routeType: String,
    ): StationScheduleResponse =
        request("getStationSchedulesFull.php", "a timetable") {
            put("sid", stationId)
            put("rnum", routeNumber)
            put("rtype", routeType)
            put("date", date.toString())
        }

    fun close() = httpClient.close()

    private suspend inline fun <reified T> request(
        command: String,
        expectedData: String,
        noinline fields: JsonObjectBuilder.() -> Unit,
    ): T {
        val token = httpClient.getToken()
        val envelope =
            buildJsonObject {
                put("t", token)
                put("ct", PORTAL_CLIENT_TYPE)
                put("reg", YEKATERINBURG_REGION_ID)
                put("cd", command)
                put("w", PORTAL_W_VALUE)
                putJsonObject("data") {
                    put("wuid", clientId)
                    fields()
                }
            }
        val response = httpClient.postCommand(command, envelope.toString())
        return parsePayload(response, expectedData)
    }

    private inline fun <reified T> parsePayload(
        body: String,
        expectedData: String,
    ): T {
        val [status, data] =
            try {
                portalJson.decodeFromString<PortalResponse>(body)
            } catch (_: SerializationException) {
                throw PortalApiException("Unexpected portal response: expected a JSON object.")
            }

        if (status != "ok") {
            throw PortalApiException("Request rejected. Check your portal session.")
        }
        if (data == null) throw PortalApiException("Unexpected portal response: missing data.")
        return try {
            portalJson.decodeFromJsonElement<T>(data)
        } catch (_: SerializationException) {
            throw PortalApiException("Unexpected portal response: expected $expectedData.")
        }
    }
}

@Serializable
private data class PortalResponse(
    val r: String? = null,
    val data: JsonElement? = null,
)

@Serializable
private data class StationResponse(
    val id: Int,
    val name: String,
    val direction: Int? = null,
) {
    fun toStation(): Station = Station(id.toString(), name, direction?.mod(360))
}

@Serializable
private data class RouteResponse(
    val subroutes: List<SubrouteResponse>,
)

@Serializable
private data class SubrouteResponse(
    val id: Int,
    val name: String,
    val isMain: Boolean,
    val stations: List<StationResponse>,
)

internal class PortalApiException(
    message: String,
) : Exception(message)
