package org.compactpocketapps.tramwatcher.service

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
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.api.PortalApi
import org.compactpocketapps.tramwatcher.api.PortalApiException
import org.compactpocketapps.tramwatcher.api.StationScheduleResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.ScheduleKey
import org.compactpocketapps.tramwatcher.model.ScheduledDeparture
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val MAX_CONCURRENT_SCHEDULE_REQUESTS = 4

internal suspend fun loadTimetable(
    api: PortalApi,
    store: TransitStore,
    stationId: Int,
    routes: List<StationRoute>,
    now: Instant,
): Timetable {
    val window = now..(now + 24.hours)
    val today = now.toLocalDateTime(cityTimeZone).date
    val schedules = fetchSchedules(api, store, stationId, routes, now)

    // Always apply the rolling window to the complete service days, even on a cache hit.
    val departures =
        schedules.flatMap { [route, departures] ->
            val label = route.label
            departures.filter { it.time in window }.map { [time, destination] ->
                val tomorrow = time.toLocalDateTime(cityTimeZone).date > today
                time to Departure(label, destination, time.cityTime(), tomorrow = tomorrow)
            }
        }
    val orderedDepartures =
        departures
            .sortedBy { [time, _] -> time }
            .map { [_, departure] -> departure }
            .distinct()
    return Timetable(orderedDepartures, incomplete = schedules.any { it.incomplete })
}

private suspend fun fetchSchedules(
    api: PortalApi,
    store: TransitStore,
    stationId: Int,
    routes: List<StationRoute>,
    now: Instant,
): List<ProcessedSchedule> =
    coroutineScope {
        val dates = serviceDates(now)
        store.removeTimetablesBefore(dates.first())
        val semaphore = Semaphore(MAX_CONCURRENT_SCHEDULE_REQUESTS)
        // The schedule endpoint identifies routes by type and number, not portal ID.
        val scheduleRoutes = routes.distinctBy { it.type to it.number }
        val requests =
            scheduleRoutes.flatMap { route ->
                dates.map { date ->
                    val key = ScheduleKey(stationId, route, date)
                    async { loadSchedule(api, store, key, now, semaphore) }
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

private suspend fun loadSchedule(
    api: PortalApi,
    store: TransitStore,
    key: ScheduleKey,
    now: Instant,
    semaphore: Semaphore,
): ProcessedSchedule {
    val type = key.route.type ?: return ProcessedSchedule(key.route, emptyList(), incomplete = true)
    val cached = store.readTimetable(key, now)
    if (cached != null) return ProcessedSchedule(key.route, cached, incomplete = false)

    val response = semaphore.withPermit { fetchSchedule(api, key, type) }
    val schedule = processSchedule(key, response)
    if (!schedule.incomplete) store.saveTimetable(key, schedule.departures, now)
    return schedule
}

private suspend fun fetchSchedule(
    api: PortalApi,
    key: ScheduleKey,
    type: Transport,
): StationScheduleResponse? =
    try {
        val [stationId, route, date] = key
        api.getStationSchedulesFull(stationId, route.number, date, type.code)
    } catch (_: PortalApiException) {
        null
    } catch (_: IOException) {
        null
    }

private data class ProcessedSchedule(
    val route: StationRoute,
    val departures: List<ScheduledDeparture>,
    val incomplete: Boolean,
)

private fun processSchedule(
    key: ScheduleKey,
    schedule: StationScheduleResponse?,
): ProcessedSchedule {
    val [_, route, date] = key
    val points = schedule?.points ?: return ProcessedSchedule(route, emptyList(), incomplete = true)
    val departures = mutableListOf<ScheduledDeparture>()
    var incomplete = false
    for ([rawTime, subroute] in points) {
        val time = serviceTime(date, rawTime)
        if (time == null) {
            incomplete = true
        } else {
            val destination =
                subroute
                    ?.lastStation
                    ?.name
                    ?.trim()
                    ?.ifEmpty { null }
            departures += ScheduledDeparture(time, destination)
        }
    }
    return ProcessedSchedule(route, departures, incomplete)
}

// The portal can encode the next day's 00:15 as either 1.00:15:00 or 24:15.
private val portalTime = Regex("""(?:(\d)\.)?(\d{1,2}):([0-5]\d)(?::([0-5]\d)(?:\.\d+)?)?""")

private fun serviceTime(
    date: LocalDate,
    value: String,
): Instant? {
    val match = portalTime.matchEntire(value.trim()) ?: return null
    val [days, hours, minutes, seconds] = match.destructured
    val startOfServiceDay = date.atStartOfDayIn(cityTimeZone)
    val dayOffset = (days.toIntOrNull() ?: 0).days
    val timeOfDay = hours.toInt().hours + minutes.toInt().minutes + (seconds.toIntOrNull() ?: 0).seconds
    return startOfServiceDay + dayOffset + timeOfDay
}
