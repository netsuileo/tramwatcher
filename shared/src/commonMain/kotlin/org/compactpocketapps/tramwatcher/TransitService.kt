package org.compactpocketapps.tramwatcher

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlinx.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val compassPoints = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

@Serializable
internal data class Station(val id: String, val name: String, val direction: Int? = null) {
    // The portal uses this ID threshold for its icons, not a guaranteed stop type.
    @Transient
    val isTramStop = id.toInt() >= 10_000

    @Transient
    val subtitle = if (direction == null) {
        "#$id"
    } else {
        val sector = (direction / 45.0).roundToInt().mod(compassPoints.size)
        "#$id ${compassPoints[sector]}"
    }
}

internal fun roundedCompassDegrees(degrees: Int): Int = (degrees / 45.0).roundToInt().mod(8) * 45

internal class StationCatalog(stations: List<Station>) {
    private val stops = stations.distinctBy { it.id }

    fun search(query: String): List<Station> {
        val text = query.trim()
        return stops.filter { it.name.contains(text, ignoreCase = true) || it.id.contains(text) }
    }
}

internal data class StationRoute(val type: Transport?, val number: String) {
    val label = "${type?.label ?: "Route"} $number"

    companion object {
        fun from(response: List<StationRouteResponse>): List<StationRoute> = response.map { StationRoute(transport(it.routeTypeId), it.number) }.distinct()
    }
}

internal data class Departure(val route: String, val destination: String?, val time: String)

internal sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

internal class TransitService(private val store: StationStore, private val api: PortalApi = PortalApi()) {
    suspend fun loadCatalog(): LoadState<StationCatalog> = load {
        store.readCatalog()?.let { return@load StationCatalog(it) }
        val stations = api.getStations("")
        if (stations.isEmpty()) throw PortalApiException("The portal returned an empty stop list.")
        try {
            store.saveCatalog(stations)
        } catch (_: IOException) {
            // A cache write failure should not prevent searching a successful download.
        }
        StationCatalog(stations)
    }

    suspend fun predictions(station: Station): LoadState<List<Departure>> = load {
        val forecasts = api.getStationForecasts(station.id.toInt())
        predictedDepartures(forecasts, Clock.System.now())
    }

    suspend fun routes(station: Station): LoadState<List<StationRoute>> = load {
        StationRoute.from(api.getStationRoutes(station.id.toInt()))
    }

    suspend fun schedule(station: Station, routes: List<StationRoute>): LoadState<Timetable> = load {
        val id = station.id.toInt()
        loadTimetable(api, id, routes, Clock.System.now())
    }

    private suspend fun <T> load(request: suspend () -> T): LoadState<T> = try {
        LoadState.Ready(request())
    } catch (error: PortalApiException) {
        LoadState.Error(error.message ?: "Could not load portal data.")
    } catch (_: IOException) {
        LoadState.Error("Could not reach the portal. Try again.")
    }

    fun close() = api.close()
}

internal val cityTimeZone = TimeZone.of("Asia/Yekaterinburg")
private val departureTimeFormat = LocalTime.Format {
    hour()
    char(':')
    minute()
}

internal fun Instant.cityTime(): String = departureTimeFormat.format(toLocalDateTime(cityTimeZone).time)

internal enum class Transport(val label: String, val code: String) {
    TRAM("Tram", "Тр"),
    BUS("Bus", "А"),
    TROLLEYBUS("Trolleybus", "Т"),
    ROUTE_TAXI("Route taxi", "М"),
}

internal fun transport(type: Int): Transport? = when (type) {
    0, 4 -> Transport.TRAM
    1 -> Transport.BUS
    2 -> Transport.TROLLEYBUS
    3 -> Transport.ROUTE_TAXI
    else -> null
}

internal fun routeNumbers(routes: List<StationRoute>): List<String> = routes.map { it.number }.distinct().sortedBy { it.lowercase() }

private fun remainingTime(seconds: Int): String = if (seconds < 60) "<1 min" else "${(seconds / 60.0).roundToInt()} min"

internal fun predictedDepartures(forecasts: List<StationForecastResponse>, receivedAt: Instant): List<Departure> = forecasts.sortedBy { it.arrivalTimeInSec }.mapNotNull { forecast ->
    val delay = forecast.arrivalTimeInSec ?: return@mapNotNull null
    if (delay < 0) return@mapNotNull null
    val type = transport(forecast.routeTypeId)?.label ?: "Route"
    val route = forecast.routeNumber?.let { "$type $it" } ?: type
    val clock = (receivedAt + delay.seconds).cityTime()
    Departure(route, forecast.whereGo, "${remainingTime(delay)} · $clock")
}
