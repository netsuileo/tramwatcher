package org.compactpocketapps.tramwatcher.service

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import org.compactpocketapps.tramwatcher.api.StationForecastResponse
import org.compactpocketapps.tramwatcher.model.Departure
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
                Departure("Bus 42", null, "1 min · 10:01"),
                Departure("Bus", null, "2 min · 10:01"),
                Departure("Trolleybus 39", null, "2 min · 10:02"),
                Departure("Route 100", null, "3 min · 10:03"),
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
                Departure("Tram 7", null, "1 min · 00:03"),
                Departure("Bus 42", null, "10 min · 00:12"),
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
                Departure("Bus 42А", null, "<1 min · 23:59"),
                Departure("Tram 7", "Центр", "2 min · 00:01"),
                Departure("Trolleybus 35", null, "2 min · 00:01"),
            ),
            predictedDepartures(forecasts, receivedAt),
        )
    }
}
