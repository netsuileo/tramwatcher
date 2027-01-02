package org.compactpocketapps.tramwatcher.ui

import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RouteSelectionTest {
    private val start = Station("1", "Start")
    private val stop = Station("2", "Stop")
    private val end = Station("3", "End")
    private val branch = Station("4", "Branch")
    private val short = Subroute(10, "End", false, listOf(branch, stop, end))
    private val main = Subroute(11, "End", true, listOf(start, stop, end))
    private val reverse = Subroute(12, "Start", true, listOf(end, start))
    private val routes = listOf(short, main, reverse)
    private val selection = RouteSelection(443, Transport.BUS, "65")

    @Test
    fun predictionUsesExactVariantEvenWhenTheDestinationMatchesAnother() {
        assertEquals(short, selection.copy(subrouteId = 10).resolve(routes, stop.id))
        assertNull(selection.copy(subrouteId = 99).resolve(routes, stop.id))
    }

    @Test
    fun routeListPrefersMainServiceAndRespectsBranchOnlyStops() {
        assertEquals(main, selection.resolve(routes, stop.id))
        assertEquals(short, selection.resolve(routes, branch.id))
        assertNull(selection.resolve(routes, "5"))
    }

    @Test
    fun splitsAtTheSelectedStopWithOrWithoutAVariantId() {
        val prediction = selection.copy(subrouteId = main.id)
        assertEquals(1, prediction.splitIndex(main.stations, stop.id))
        assertEquals(0, prediction.splitIndex(main.stations, start.id))
        assertEquals(2, prediction.splitIndex(main.stations, end.id))
        assertEquals(-1, prediction.splitIndex(main.stations, branch.id))
        assertEquals(1, selection.splitIndex(main.stations, stop.id))
    }

    @Test
    fun sharedTerminusOpensTheDepartingDirection() {
        assertEquals(reverse, selection.resolve(routes, end.id))
    }
}
