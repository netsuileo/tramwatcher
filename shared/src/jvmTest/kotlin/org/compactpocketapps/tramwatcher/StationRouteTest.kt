package org.compactpocketapps.tramwatcher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StationRouteTest {
    @Test
    fun classifiesNumericRoutesAtTheBoundaries() {
        val unknownType = 9
        assertNull(Transport.forRoute("0", unknownType))
        assertEquals(Transport.TRAM, Transport.forRoute("1", unknownType))
        assertEquals(Transport.TRAM, Transport.forRoute("24", unknownType))
        assertEquals(Transport.TROLLEYBUS, Transport.forRoute("25", unknownType))
        assertEquals(Transport.TROLLEYBUS, Transport.forRoute("39", unknownType))
        assertEquals(Transport.BUS, Transport.forRoute("40", unknownType))
        assertEquals(Transport.BUS, Transport.forRoute("99", unknownType))
        assertNull(Transport.forRoute("100", unknownType))
    }

    @Test
    fun numericRouteTakesPrecedenceOverConflictingPortalType() {
        val portalBusType = 1
        assertEquals(Transport.TRAM, Transport.forRoute("16", portalBusType))
        assertEquals(Transport.TROLLEYBUS, Transport.forRoute("35", portalBusType))
    }

    @Test
    fun usesPortalTypeOutsideTheNumericRanges() {
        assertEquals(Transport.ROUTE_TAXI, Transport.forRoute("100", 3))
        assertEquals(Transport.BUS, Transport.forRoute("42А", 1))
        assertEquals(Transport.TRAM, Transport.forRoute("7А", 4))
        assertEquals(Transport.TROLLEYBUS, Transport.forRoute(null, 2))
    }

    @Test
    fun mapsPortalRoutesToDisplayRoutesAndDropsDuplicates() {
        val routes = listOf(
            StationRouteResponse("7", 0),
            StationRouteResponse("7", 4),
            StationRouteResponse("35", 2),
            StationRouteResponse("35", 2),
            StationRouteResponse("99", 9),
            StationRouteResponse("100", 9),
        )

        assertEquals(
            listOf(
                StationRoute(Transport.TRAM, "7"),
                StationRoute(Transport.TROLLEYBUS, "35"),
                StationRoute(Transport.BUS, "99"),
                StationRoute(null, "100"),
            ),
            StationRoute.from(routes),
        )
    }

    @Test
    fun groupsTrolleybusesWithBusesAndSortsEachHeaderNumerically() {
        val routes = listOf(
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
        val route = StationRoute.from(listOf(StationRouteResponse("39", 2))).single()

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
