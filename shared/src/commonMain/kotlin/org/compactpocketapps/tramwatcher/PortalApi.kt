package org.compactpocketapps.tramwatcher

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.random.Random

private const val TRAM_ROUTE_TYPE = "Тр"
private const val PORTAL_CLIENT_TYPE = 26
private const val YEKATERINBURG_REGION_ID = 66002

// The portal frontend sends this fixed `w` value for station and route commands.
private const val PORTAL_W_VALUE = -1

private const val MIN_CLIENT_ID = 100_000_000_000L
private const val CLIENT_ID_UPPER_BOUND_EXCLUSIVE = 1_000_000_000_000L

private val portalJson = Json { ignoreUnknownKeys = true }

// The portal expects the same 12-digit client ID for every request in one app run.
private val clientId = Random.nextLong(MIN_CLIENT_ID, CLIENT_ID_UPPER_BOUND_EXCLUSIVE)

internal class PortalApi(private val httpClient: PortalHttpClient = PortalHttpClient()) {
    suspend fun getStations(query: String): List<Station> {
        val stations = request<List<StationResponse>>("getStations.php", "a station list") {
            put("q", query.trim())
        }
        return stations.map { Station(id = it.id.toString(), name = it.name) }
    }

    suspend fun getStationRoutes(stationId: Int): List<StationRouteResponse> =
        request("getStationRoutes.php", "a route list") { put("sid", stationId) }

    suspend fun getStationForecasts(stationId: Int): List<StationForecastResponse> =
        request("getStationForecasts.php", "a forecast list") { put("sid", stationId) }

    suspend fun getStationSchedulesFull(
        stationId: Int,
        routeNumber: String,
        date: LocalDate,
    ): StationScheduleResponse = request("getStationSchedulesFull.php", "a timetable") {
        put("sid", stationId)
        put("rnum", routeNumber)
        put("rtype", TRAM_ROUTE_TYPE)
        put("date", date.toString())
    }

    fun close() = httpClient.close()

    private suspend inline fun <reified T> request(
        command: String,
        expectedData: String,
        noinline fields: JsonObjectBuilder.() -> Unit,
    ): T {
        val token = httpClient.getToken()
        val envelope = buildJsonObject {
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

    private inline fun <reified T> parsePayload(body: String, expectedData: String): T {
        val payload = try {
            portalJson.decodeFromString<PortalResponse>(body)
        } catch (_: SerializationException) {
            throw PortalApiException("Unexpected portal response: expected a JSON object.")
        }

        if (payload.r != "ok") {
            throw PortalApiException("Request rejected. Check your portal session.")
        }
        val data = payload.data ?: throw PortalApiException("Unexpected portal response: missing data.")
        return try {
            portalJson.decodeFromJsonElement<T>(data)
        } catch (_: SerializationException) {
            throw PortalApiException("Unexpected portal response: expected $expectedData.")
        }
    }
}

@Serializable
private data class PortalResponse(val r: String? = null, val data: JsonElement? = null)

@Serializable
private data class StationResponse(val id: Int, val name: String)

@Serializable
internal data class StationRouteResponse(
    @Serializable(with = RouteNumberSerializer::class) val number: String,
    val routeTypeId: Int,
)

@Serializable
internal data class StationForecastResponse(
    val routeTypeId: Int,
    @Serializable(with = RouteNumberSerializer::class) val routeNumber: String? = null,
    val arrivalTimeInSec: Int? = null,
    val whereGo: String? = null,
)

@Serializable
internal data class StationScheduleResponse(
    val points: List<SchedulePointResponse>? = null,
    val intervals: List<ScheduleIntervalResponse>? = null,
)

@Serializable
internal data class SchedulePointResponse(val time: String, val subroute: ScheduleSubrouteResponse? = null)

@Serializable
internal data class ScheduleSubrouteResponse(val lastStation: ScheduleDestinationResponse? = null)

@Serializable
internal data class ScheduleDestinationResponse(val name: String? = null)

@Serializable
internal data class ScheduleIntervalResponse(val startTime: String, val endTime: String, val intervalInMin: Int)

// The portal sends route numbers as either JSON integers or strings.
private object RouteNumberSerializer : JsonTransformingSerializer<String>(String.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonPrimitive && !element.isString && element.intOrNull != null) {
            JsonPrimitive(element.content)
        } else {
            element
        }
}

internal class PortalApiException(message: String) : Exception(message)
