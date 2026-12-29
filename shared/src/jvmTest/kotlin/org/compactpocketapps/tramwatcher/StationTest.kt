package org.compactpocketapps.tramwatcher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StationTest {
    @Test
    fun roundsToNearestCompassPointAndWrapsAtNorth() {
        assertEquals("#1 N", Station("1", "Central", 22).subtitle)
        assertEquals("#1 NE", Station("1", "Central", 23).subtitle)
        assertEquals("#1 NW", Station("1", "Central", 337).subtitle)
        assertEquals("#1 N", Station("1", "Central", 338).subtitle)
    }

    @Test
    fun roundsArrowRotationTo45DegreeSectors() {
        assertEquals(0, roundedCompassDegrees(22))
        assertEquals(45, roundedCompassDegrees(23))
        assertEquals(315, roundedCompassDegrees(337))
        assertEquals(0, roundedCompassDegrees(338))
        assertEquals(225, roundedCompassDegrees(209))
    }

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
    fun sortsRouteNumbersAlphabetically() {
        val routes = listOf(
            StationRoute(Transport.BUS, "74"),
            StationRoute(Transport.TRAM, "16"),
            StationRoute(Transport.TRAM, "2"),
            StationRoute(Transport.TRAM, "1"),
            StationRoute(Transport.TRAM, "16"),
        )

        assertEquals(listOf("1", "16", "2", "74"), routeNumbers(routes))
    }

    @Test
    fun usesPortalTramIconThreshold() {
        assertFalse(Station("9999", "Central").isTramStop)
        assertTrue(Station("10000", "Central").isTramStop)
    }
}
