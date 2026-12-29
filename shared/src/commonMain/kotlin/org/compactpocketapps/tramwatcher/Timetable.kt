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
    // Early morning trips can belong to the previous service day.
    val first = if (local.hour < 4) local.date.minus(1, DateTimeUnit.DAY) else local.date
    val until = now + 1.hours
    val last = until.toLocalDateTime(cityTimeZone).date
    val departures = mutableListOf<Pair<Instant, Departure>>()
    var incomplete = false
    val lines = routes.map { transport(it.routeTypeId) to it.number }.distinct()
    for ((type, number) in lines) {
        if (type == null) {
            incomplete = true
            continue
        }
        val route = "${type.label} $number"
        var date = first
        while (date <= last) {
            val schedule = try {
                api.getStationSchedulesFull(stationId, number, date, type.code)
            } catch (_: PortalApiException) {
                null
            } catch (_: IOException) {
                null
            }
            if (schedule?.points == null && schedule?.intervals == null) incomplete = true
            for (point in schedule?.points.orEmpty()) {
                val time = serviceTime(date, point.time)
                if (time == null) {
                    incomplete = true
                } else if (time in now..until) {
                    val destination = point.subroute?.lastStation?.name?.trim()?.ifEmpty { null }
                    departures += time to Departure(route, destination, time.cityTime())
                }
            }
            for (interval in schedule?.intervals.orEmpty()) {
                val start = serviceTime(date, interval.startTime)
                val end = serviceTime(date, interval.endTime)
                if (start == null || end == null || interval.intervalInMin <= 0) {
                    incomplete = true
                    continue
                }
                val finish = if (end < start) end + 1.days else end
                if (finish < now || start > until) continue
                val range = "${start.cityTime()}–${finish.cityTime()}"
                departures += start to Departure(route, "Every ${interval.intervalInMin} min", range)
            }
            date = date.plus(1, DateTimeUnit.DAY)
        }
    }
    return Timetable(departures.sortedBy { it.first }.map { it.second }.distinct(), incomplete)
}

// The portal can encode the next day's 00:15 as either 1.00:15:00 or 24:15.
private val portalTime = Regex("""(?:(\d)\.)?(\d{1,2}):([0-5]\d)(?::([0-5]\d)(?:\.\d+)?)?""")

private fun serviceTime(date: LocalDate, value: String): Instant? {
    val match = portalTime.matchEntire(value.trim()) ?: return null
    val (days, hours, minutes, seconds) = match.destructured
    return date.atStartOfDayIn(cityTimeZone) + (days.toIntOrNull() ?: 0).days +
        hours.toInt().hours + minutes.toInt().minutes + (seconds.toIntOrNull() ?: 0).seconds
}
