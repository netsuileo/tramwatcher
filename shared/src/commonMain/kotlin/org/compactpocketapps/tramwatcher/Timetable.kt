package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

private const val MAX_CONCURRENT_SCHEDULE_REQUESTS = 4

internal data class Timetable(val departures: List<Departure>, val incomplete: Boolean)

internal suspend fun loadTimetable(
    api: PortalApi,
    stationId: Int,
    routes: List<StationRoute>,
    now: Instant,
): Timetable {
    val window = now..(now + 24.hours)
    val results = fetchSchedules(api, stationId, routes, window)
    val departures = results.flatMap { it.departures }
    val incomplete = results.any { it.incomplete }

    // Sort by absolute time before removing duplicate display rows across service days.
    val orderedDepartures = departures.sortedBy { (time, _) -> time }
        .map { (_, departure) -> departure }
        .distinct()
    return Timetable(orderedDepartures, incomplete)
}

private suspend fun fetchSchedules(
    api: PortalApi,
    stationId: Int,
    routes: List<StationRoute>,
    window: ClosedRange<Instant>,
): List<ProcessedSchedule> = coroutineScope {
    val dates = serviceDates(window.start)
    val semaphore = Semaphore(MAX_CONCURRENT_SCHEDULE_REQUESTS)
    val requests = routes.flatMap { route ->
        dates.map { date ->
            async {
                val type = route.type ?: return@async ProcessedSchedule(emptyList(), incomplete = true)
                val schedule = semaphore.withPermit {
                    fetchSchedule(api, stationId, route.number, date, type)
                }
                processSchedule(schedule, route.label, date, window)
            }
        }
    }
    requests.awaitAll()
}

private fun serviceDates(now: Instant): List<LocalDate> {
    val local = now.toLocalDateTime(cityTimeZone)
    return buildList {
        // Before 04:00, overnight departures may still belong to yesterday's service.
        if (local.hour < 4) add(local.date.minus(1, DateTimeUnit.DAY))
        add(local.date)
        add(local.date.plus(1, DateTimeUnit.DAY))
    }
}

private suspend fun fetchSchedule(
    api: PortalApi,
    stationId: Int,
    routeNumber: String,
    date: LocalDate,
    type: Transport,
): StationScheduleResponse? = try {
    api.getStationSchedulesFull(stationId, routeNumber, date, type.code)
} catch (_: PortalApiException) {
    null
} catch (_: IOException) {
    null
}

private data class ProcessedSchedule(val departures: List<Pair<Instant, Departure>>, val incomplete: Boolean)

private fun processSchedule(
    schedule: StationScheduleResponse?,
    route: String,
    date: LocalDate,
    window: ClosedRange<Instant>,
): ProcessedSchedule {
    val points = schedule?.points ?: return ProcessedSchedule(emptyList(), incomplete = true)
    val departures = mutableListOf<Pair<Instant, Departure>>()
    var incomplete = false
    for (point in points) {
        val time = serviceTime(date, point.time)
        if (time == null) {
            incomplete = true
        } else if (time in window) {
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
    val startOfServiceDay = date.atStartOfDayIn(cityTimeZone)
    val dayOffset = (days.toIntOrNull() ?: 0).days
    val timeOfDay = hours.toInt().hours + minutes.toInt().minutes + (seconds.toIntOrNull() ?: 0).seconds
    return startOfServiceDay + dayOffset + timeOfDay
}
