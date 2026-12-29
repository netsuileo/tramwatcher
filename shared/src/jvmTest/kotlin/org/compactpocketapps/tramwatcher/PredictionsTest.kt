package org.compactpocketapps.tramwatcher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class PredictionsTest {
    @Test
    fun showsRemainingMinutesForLivePredictions() {
        val forecasts = listOf(
            StationForecastResponse(4, "7", 120, "Центр"),
            StationForecastResponse(1, "42А", 0),
            StationForecastResponse(2, "5", 120),
            StationForecastResponse(1, "8", -1),
            StationForecastResponse(1),
        )
        val receivedAt = Instant.parse("2026-12-29T18:59:00Z")

        assertEquals(
            listOf(
                Departure("Bus 42А", null, "<1 min · 23:59"),
                Departure("Tram 7", "Центр", "2 min · 00:01"),
                Departure("Trolleybus 5", null, "2 min · 00:01"),
            ),
            predictedDepartures(forecasts, receivedAt),
        )
    }
}
