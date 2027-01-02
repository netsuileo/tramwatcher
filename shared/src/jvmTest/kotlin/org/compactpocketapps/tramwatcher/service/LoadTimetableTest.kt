package org.compactpocketapps.tramwatcher.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.jsonPrimitive
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.api.StationRouteResponse
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Transport
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class LoadTimetableTest {
    private fun withStore(test: suspend (TransitStore) -> Unit) =
        runBlocking {
            val directory = createTempDirectory().toFile()
            try {
                test(TransitStore(directory.path, directory.path))
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun requestsOneSchedulePerDayForRoutesSharingTypeAndNumber() =
        withStore { store ->
            val requests = AtomicInteger()
            val api =
                portal { _, _ ->
                    requests.incrementAndGet()
                    """{"r":"ok","data":{"points":[{"time":"15:00"}]}}"""
                }
            val routes = stationRoutesFrom(listOf(StationRouteResponse("42", 1, 81), StationRouteResponse("42", 1, 82)))
            val now = LocalDateTime(2026, 12, 30, 12, 0).toInstant(cityTimeZone)
            try {
                assertEquals(listOf(81, 82), routes.map { it.id })
                val timetable = loadTimetable(api, store, 701, routes, now)
                assertEquals(2, requests.get())
                assertEquals("15:00", timetable.departures.single().time)
            } finally {
                api.close()
            }
        }

    @Test
    fun retriesIncompleteDaysWithoutRefetchingSuccessfulDays() =
        withStore { store ->
            val todayRequests = AtomicInteger()
            val tomorrowRequests = AtomicInteger()
            val api =
                portal { _, data ->
                    if (data.getValue("date").jsonPrimitive.content == "2026-12-30") {
                        todayRequests.incrementAndGet()
                        """{"r":"ok","data":{"points":[]}}"""
                    } else {
                        when (tomorrowRequests.incrementAndGet()) {
                            1 -> """{"r":"error"}"""
                            2 -> """{"r":"ok","data":{"points":[{"time":"08:00"},{"time":"bad"}]}}"""
                            else -> """{"r":"ok","data":{"points":[{"time":"09:00"}]}}"""
                        }
                    }
                }
            val routes = listOf(StationRoute(Transport.BUS, "42"))
            val now = LocalDateTime(2026, 12, 30, 12, 0).toInstant(cityTimeZone)
            try {
                assertTrue(loadTimetable(api, store, 701, routes, now).incomplete)
                val [partialDepartures, partialIncomplete] = loadTimetable(api, store, 701, routes, now)
                assertTrue(partialIncomplete)
                assertEquals("08:00", partialDepartures.single().time)
                val [recoveredDepartures, recoveredIncomplete] = loadTimetable(api, store, 701, routes, now)
                assertFalse(recoveredIncomplete)
                assertEquals("09:00", recoveredDepartures.single().time)
                assertEquals(1, todayRequests.get())
                assertEquals(3, tomorrowRequests.get())
            } finally {
                api.close()
            }
        }

    @Test
    fun limitsConcurrentScheduleRequestsToEight() =
        withStore { store ->
            val active = AtomicInteger()
            val total = AtomicInteger()
            val firstBatchReady = CompletableDeferred<Unit>()
            val api =
                portal { _, _ ->
                    total.incrementAndGet()
                    val inFlight = active.incrementAndGet()
                    try {
                        assertTrue(inFlight <= 8, "Observed $inFlight simultaneous requests")
                        // Hold the first batch until all permits are in use.
                        if (inFlight == 8) firstBatchReady.complete(Unit)
                        firstBatchReady.await()
                        """{"r":"ok","data":{"points":[]}}"""
                    } finally {
                        active.decrementAndGet()
                    }
                }
            val routes = (40..47).map { StationRoute(Transport.BUS, it.toString()) }
            val now = LocalDateTime(2026, 12, 30, 12, 0).toInstant(cityTimeZone)
            try {
                withTimeout(5_000) { loadTimetable(api, store, 701, routes, now) }
                assertEquals(16, total.get())
            } finally {
                api.close()
            }
        }

    @Test
    fun mergesOvernightAndEarlyMorningDeparturesAfterMidnight() =
        withStore { store ->
            val api =
                portal { _, data ->
                    val times =
                        when (val date = data.getValue("date").jsonPrimitive.content) {
                            "2026-12-29" -> listOf("23:59", "24:09", "24:15", "1.00:20:00")
                            "2026-12-30" -> listOf("00:00", "00:12", "00:15", "06:00")
                            "2026-12-31" -> listOf("00:05", "00:10", "00:11")
                            else -> error("Unexpected service date: $date")
                        }
                    val points = times.joinToString { time -> """{"time":"$time"}""" }
                    """{"r":"ok","data":{"points":[$points]}}"""
                }
            val now = LocalDateTime(2026, 12, 30, 0, 10).toInstant(cityTimeZone)
            val routes = listOf(StationRoute(Transport.TRAM, "7"))
            try {
                val beforeMidnight = LocalDateTime(2026, 12, 29, 23, 59).toInstant(cityTimeZone)
                val overnight = loadTimetable(api, store, 15816, routes, beforeMidnight).departures
                assertEquals(listOf("23:59", "00:00"), overnight.take(2).map { it.time })
                assertFalse(overnight.first().tomorrow)
                assertTrue(overnight.drop(1).all { it.tomorrow })

                val [departures, incomplete] = loadTimetable(api, store, 15816, routes, now)
                assertEquals(listOf(false, false, false, false, true, true), departures.map { it.tomorrow })

                assertFalse(incomplete)
                // Yesterday's 24:15 and today's 00:15 are the same trip. The last two are tomorrow.
                assertEquals(
                    listOf("00:12", "00:15", "00:20", "06:00", "00:05", "00:10"),
                    departures.map { it.time },
                )
            } finally {
                api.close()
            }
        }

    @Test
    fun includesYesterdayOnlyBeforeFourInTheMorning() =
        withStore { store ->
            val requestedDates = ConcurrentHashMap.newKeySet<String>()
            val api =
                portal { _, data ->
                    requestedDates += data.getValue("date").jsonPrimitive.content
                    """{"r":"ok","data":{"points":[]}}"""
                }
            val routes = listOf(StationRoute(Transport.BUS, "42"))
            try {
                val beforeCutoff = LocalDateTime(2026, 12, 30, 3, 59).toInstant(cityTimeZone)
                loadTimetable(api, store, 701, routes, beforeCutoff)
                assertEquals(setOf("2026-12-29", "2026-12-30", "2026-12-31"), requestedDates)

                requestedDates.clear()
                val atCutoff = LocalDateTime(2026, 12, 30, 4, 0).toInstant(cityTimeZone)
                // Use another stop so the first lookup cannot satisfy this one from disk.
                loadTimetable(api, store, 702, routes, atCutoff)
                assertEquals(setOf("2026-12-30", "2026-12-31"), requestedDates)
            } finally {
                api.close()
            }
        }

    @Test
    fun combinesServiceDaysAndKeepsAvailableRoutesWhenOneFails() =
        withStore { store ->
            val api =
                portal { _, data ->
                    when {
                        data.getValue("rtype").jsonPrimitive.content == "Т" -> {
                            """{"r":"error"}"""
                        }

                        data.getValue("date").jsonPrimitive.content == "2026-12-29" -> {
                            assertEquals("А", data.getValue("rtype").jsonPrimitive.content)
                            """{"r":"ok","data":{
                        "points":[{"time":"23:20"},{"time":"1.00:15:00"},{"time":"24:15"}],
                        "intervals":[{"startTime":"23:00","endTime":"00:30","intervalInMin":10}]
                    }}"""
                        }

                        else -> {
                            """{"r":"ok","data":{"points":[{"time":"00:05"},{"time":"00:40"}]}}"""
                        }
                    }
                }
            try {
                val routes = stationRoutesFrom(listOf(StationRouteResponse("42", 9), StationRouteResponse("39", 9)))
                val [departures, incomplete] =
                    loadTimetable(
                        api,
                        store,
                        701,
                        routes,
                        Instant.parse("2026-12-29T18:30:00Z"),
                    )
                assertTrue(incomplete)
                assertEquals(
                    listOf(
                        Departure(Transport.BUS, "42", null, "00:05", tomorrow = true),
                        Departure(Transport.BUS, "42", null, "00:15", tomorrow = true),
                        Departure(Transport.BUS, "42", null, "00:40", tomorrow = true),
                    ),
                    departures,
                )
            } finally {
                api.close()
            }
        }
}
