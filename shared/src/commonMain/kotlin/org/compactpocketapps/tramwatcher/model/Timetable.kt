package org.compactpocketapps.tramwatcher.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Instant

internal data class Timetable(
    val departures: List<Departure>,
    val incomplete: Boolean,
)

internal data class ScheduleKey(
    val stationId: Int,
    val route: StationRoute,
    val date: LocalDate,
)

@Serializable
internal data class ScheduledDeparture(
    val time: Instant,
    val destination: String?,
)
