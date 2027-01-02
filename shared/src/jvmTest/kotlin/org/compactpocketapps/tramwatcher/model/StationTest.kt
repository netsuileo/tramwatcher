package org.compactpocketapps.tramwatcher.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StationTest {
    @Test
    fun roundsToNearestCompassPointAndWrapsAtNorth() {
        assertEquals("North · #1", Station("1", "Central", 22).subtitle)
        assertEquals("Northeast · #1", Station("1", "Central", 23).subtitle)
        assertEquals("Northwest · #1", Station("1", "Central", 337).subtitle)
        assertEquals("North · #1", Station("1", "Central", 338).subtitle)
    }

    @Test
    fun roundsCompassBearingTo45DegreeSectors() {
        assertEquals(0, Station("1", "Central", 22).compassDegrees)
        assertEquals(45, Station("1", "Central", 23).compassDegrees)
        assertEquals(315, Station("1", "Central", 337).compassDegrees)
        assertEquals(0, Station("1", "Central", 338).compassDegrees)
        assertEquals(225, Station("1", "Central", 209).compassDegrees)
    }

    @Test
    fun usesPortalTramIconThreshold() {
        assertFalse(Station("9999", "Central").isTramStop)
        assertTrue(Station("10000", "Central").isTramStop)
    }

    @Test
    fun searchListsTramsFirstAndSortsEachGroupByNameIgnoringCase() {
        val catalog =
            StationCatalog(
                listOf(
                    Station("701", "Cedar Street"),
                    Station("10000", "Delta Street"),
                    Station("702", "ash Street"),
                    Station("10001", "birch Street"),
                ),
            )

        assertEquals(listOf("10001", "10000", "702", "701"), catalog.search("street").map { it.id })
    }
}
