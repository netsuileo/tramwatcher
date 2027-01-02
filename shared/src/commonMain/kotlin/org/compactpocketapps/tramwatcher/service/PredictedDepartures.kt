package org.compactpocketapps.tramwatcher.service

import org.compactpocketapps.tramwatcher.api.StationForecastResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Transport
import org.compactpocketapps.tramwatcher.model.routeLabel
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal data class Predictions(
    val departures: List<Departure>,
    val updatedAt: String,
)

internal fun predictedDepartures(
    forecasts: List<StationForecastResponse>,
    receivedAt: Instant,
): List<Departure> =
    forecasts
        .sortedBy { it.arrivalTimeInSec }
        .mapNotNull { it.toDeparture(receivedAt) }

private fun StationForecastResponse.toDeparture(receivedAt: Instant): Departure? {
    val [routeTypeId, routeNumber, secondsUntilArrival, destination] = this
    if (secondsUntilArrival == null || secondsUntilArrival < 0) return null

    val arrival = receivedAt + secondsUntilArrival.seconds
    val transport = Transport.forRoute(routeNumber, routeTypeId)
    return Departure(
        route = routeLabel(transport, routeNumber),
        destination = destination,
        routeId = routeId,
        subrouteId = subrouteId,
        time = arrival.cityTime(),
        remaining = remainingTime(secondsUntilArrival),
    )
}

private fun remainingTime(seconds: Int): String {
    if (seconds < 60) return "<1 min"
    val minutes = (seconds / 60.0).roundToInt()
    return "$minutes min"
}
