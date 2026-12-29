package org.compactpocketapps.tramwatcher

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal data class Departure(val route: String, val destination: String?, val time: String)

internal val cityTimeZone = TimeZone.of("Asia/Yekaterinburg")
private val departureTimeFormat = LocalTime.Format {
    hour()
    char(':')
    minute()
}

internal fun Instant.cityTime(): String = departureTimeFormat.format(toLocalDateTime(cityTimeZone).time)

internal fun predictedDepartures(
    forecasts: List<StationForecastResponse>,
    receivedAt: Instant,
): List<Departure> = forecasts.sortedBy { it.arrivalTimeInSec }
    .mapNotNull { it.toDeparture(receivedAt) }

private fun StationForecastResponse.toDeparture(receivedAt: Instant): Departure? {
    val secondsUntilArrival = arrivalTimeInSec ?: return null
    if (secondsUntilArrival < 0) return null

    val arrival = receivedAt + secondsUntilArrival.seconds
    val transport = Transport.forRoute(routeNumber, routeTypeId)
    return Departure(
        route = routeLabel(transport, routeNumber),
        destination = whereGo,
        time = "${remainingTime(secondsUntilArrival)} · ${arrival.cityTime()}",
    )
}

private fun remainingTime(seconds: Int): String {
    if (seconds < 60) return "<1 min"
    val minutes = (seconds / 60.0).roundToInt()
    return "$minutes min"
}
