package org.compactpocketapps.tramwatcher

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.io.IOException
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal data class Timetable(val departures: List<Departure>, val incomplete: Boolean)

internal suspend fun loadTimetable(
    api: PortalApi,
    stationId: Int,
    routes: List<StationRouteResponse>,
    now: Instant,
): Timetable {
    val local = now.toLocalDateTime(cityTimeZone)
    val until = now + 24.hours
    val dates = if (local.hour < 4) {
        arrayOf(local.date.minus(1, DateTimeUnit.DAY), local.date, local.date.plus(1, DateTimeUnit.DAY))
    } else {
        arrayOf(local.date, local.date.plus(1, DateTimeUnit.DAY))
    }
    val departures = mutableListOf<Pair<Instant, Departure>>()
    var incomplete = false
    val lines = routes.map { transport(it.routeTypeId) to it.number }.distinct()
    for ((type, number) in lines) {
        if (type == null) {
            incomplete = true
            continue
        }
        val route = "${type.label} $number"
        for (date in dates) {
            val schedule = try {
                api.getStationSchedulesFull(stationId, number, date, type.code)
            } catch (_: PortalApiException) {
                null
            } catch (_: IOException) {
                null
            }
            val result = processSchedule(schedule, route, date, now, until)
            departures += result.departures
            if (result.incomplete) incomplete = true
        }
    }
    return Timetable(departures.sortedBy { it.first }.map { it.second }.distinct(), incomplete)
}

private data class ProcessedSchedule(val departures: List<Pair<Instant, Departure>>, val incomplete: Boolean)

private fun processSchedule(
    schedule: StationScheduleResponse?,
    route: String,
    date: LocalDate,
    now: Instant,
    until: Instant,
): ProcessedSchedule {
    val departures = mutableListOf<Pair<Instant, Departure>>()
    var incomplete = false
    val points = schedule?.points
    if (points == null) return ProcessedSchedule(departures, incomplete = true)
    for (point in points) {
        val time = serviceTime(date, point.time)
        if (time == null) {
            incomplete = true
        } else if (time in now..until) {
            val destination = point.subroute?.lastStation?.name?.trim()?.ifEmpty { null }
            departures += time to Departure(route, destination, time.cityTime())
        }
    }
    return ProcessedSchedule(departures, incomplete)
}

// The portal can encode the next day's 00:15 as either 1.00:15:00 or 24:15.
private val portalTime = Regex("""(?:(\d)\.)?(\d{1,2}):([0-5]\d)(?::([0-5]\d)(?:\.\d+)?)?""")

private fun serviceTime(date: LocalDate, value: String): Instant? {
    val match = portalTime.matchEntire(value.trim()) ?: return null
    val (days, hours, minutes, seconds) = match.destructured
    return date.atStartOfDayIn(cityTimeZone) + (days.toIntOrNull() ?: 0).days +
        hours.toInt().hours + minutes.toInt().minutes + (seconds.toIntOrNull() ?: 0).seconds
}
