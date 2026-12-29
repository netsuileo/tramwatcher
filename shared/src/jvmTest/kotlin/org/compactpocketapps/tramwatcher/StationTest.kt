package org.compactpocketapps.tramwatcher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun sortsRouteNumbersAlphabetically() {
        assertEquals(
            listOf("1", "16", "74"),
            routeNumbers(
                listOf(
                    StationRoute(Transport.BUS, "74"),
                    StationRoute(Transport.TRAM, "16"),
                    StationRoute(Transport.BUS, "1"),
                    StationRoute(Transport.TRAM, "16"),
                ),
            ),
        )
    }

    @Test
    fun usesPortalTramIconThreshold() {
        assertFalse(Station("9999", "Central").isTramStop)
        assertTrue(Station("10000", "Central").isTramStop)
    }
}
