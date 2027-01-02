package org.compactpocketapps.tramwatcher.ui

import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.test.Test
import kotlin.test.assertEquals

class RouteHeadersTest {
    private fun routeNumbersByHeader(routes: List<StationRoute>) = routesByHeader(routes).mapValues { it.value.map(StationRoute::number) }

    @Test
    fun keepsSeparateRoutesWithTheSameNumberSelectable() {
        val routes = listOf(StationRoute(Transport.BUS, "65", 443), StationRoute(Transport.BUS, "65", 444))
        assertEquals(routes, routesByHeader(routes)[Transport.BUS])
    }

    @Test
    fun groupsTrolleybusesWithBusesAndSortsEachHeaderNumerically() {
        val routes =
            listOf(
                StationRoute(Transport.BUS, "74"),
                StationRoute(Transport.TRAM, "16"),
                StationRoute(Transport.TROLLEYBUS, "39"),
                StationRoute(Transport.TRAM, "2"),
                StationRoute(Transport.BUS, "42"),
                StationRoute(Transport.TRAM, "1"),
                StationRoute(Transport.TROLLEYBUS, "25"),
                StationRoute(Transport.TRAM, "16"),
            )

        val groups = routeNumbersByHeader(routes)
        assertEquals(listOf(Transport.TRAM, Transport.BUS), groups.keys.toList())
        assertEquals(listOf("1", "2", "16"), groups[Transport.TRAM])
        assertEquals(listOf("25", "39", "42", "74"), groups[Transport.BUS])
    }

    @Test
    fun trolleybusOnlyStopUsesBusHeaderWithoutChangingTheRoute() {
        val route = StationRoute(Transport.TROLLEYBUS, "39")

        val groups = routeNumbersByHeader(listOf(route))
        assertEquals(listOf(Transport.BUS), groups.keys.toList())
        assertEquals(listOf("39"), groups[Transport.BUS])
        assertEquals("Trolleybus 39", route.label)
        assertEquals("Т", route.type?.code)
    }

    @Test
    fun sortsLetterSuffixesAfterTheirBaseNumber() {
        val routes = listOf("16", "7Б", "7А", "2", "7").map { StationRoute(Transport.TRAM, it) }

        assertEquals(listOf("2", "7", "7А", "7Б", "16"), routeNumbersByHeader(routes)[Transport.TRAM])
    }
}
