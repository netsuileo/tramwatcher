package org.compactpocketapps.tramwatcher.service

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.compactpocketapps.tramwatcher.api.StationForecastResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class PredictionsTest {
    @Test
    fun usesRouteNumberForUnknownTypeAndPortalTypeForMissingNumber() {
        val forecasts =
            listOf(
                StationForecastResponse(9, "42", 60),
                StationForecastResponse(1, arrivalTimeInSec = 90),
                StationForecastResponse(9, "39", 120),
                StationForecastResponse(9, "100", 180),
            )
        val receivedAt = Instant.parse("2026-12-29T05:00:00Z")

        assertEquals(
            listOf(
                Departure(Transport.BUS, "42", null, "10:01", remaining = "1 min"),
                Departure(Transport.BUS, null, null, "10:01", remaining = "2 min"),
                Departure(Transport.TROLLEYBUS, "39", null, "10:02", remaining = "2 min"),
                Departure(null, "100", null, "10:03", remaining = "3 min"),
            ),
            predictedDepartures(forecasts, receivedAt),
        )
    }

    @Test
    fun ordersBusAndTramPredictionsReceivedAfterMidnight() {
        val receivedAt = LocalDateTime(2026, 12, 30, 0, 2).toInstant(cityTimeZone)
        val forecasts =
            listOf(
                StationForecastResponse(1, "42", 600),
                StationForecastResponse(0, "7", 60),
            )

        assertEquals(
            listOf(
                Departure(Transport.TRAM, "7", null, "00:03", remaining = "1 min"),
                Departure(Transport.BUS, "42", null, "00:12", remaining = "10 min"),
            ),
            predictedDepartures(forecasts, receivedAt),
        )
    }

    @Test
    fun showsRemainingMinutesAcrossMidnight() {
        val forecasts =
            listOf(
                StationForecastResponse(4, "7", 120, "Центр"),
                StationForecastResponse(1, "42А", 0),
                StationForecastResponse(2, "35", 120),
                StationForecastResponse(1, "48", -1),
                StationForecastResponse(1),
            )
        val receivedAt = Instant.parse("2026-12-29T18:59:00Z")

        assertEquals(
            listOf(
                Departure(Transport.BUS, "42А", null, "23:59", remaining = "<1 min"),
                Departure(Transport.TRAM, "7", "Центр", "00:01", remaining = "2 min"),
                Departure(Transport.TROLLEYBUS, "35", null, "00:01", remaining = "2 min"),
            ),
            predictedDepartures(forecasts, receivedAt),
        )
    }
}
