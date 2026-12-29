package org.compactpocketapps.tramwatcher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StationTest {
    @Test
    fun roundsToNearestCompassPointAndWrapsAtNorth() {
        assertEquals("Stop #1 · N", Station("1", "Central", 22).subtitle)
        assertEquals("Stop #1 · NE", Station("1", "Central", 23).subtitle)
        assertEquals("Stop #1 · NW", Station("1", "Central", 337).subtitle)
        assertEquals("Stop #1 · N", Station("1", "Central", 338).subtitle)
    }

    @Test
    fun usesPortalTramIconThreshold() {
        assertFalse(Station("9999", "Central").isTramStop)
        assertTrue(Station("10000", "Central").isTramStop)
    }
}
