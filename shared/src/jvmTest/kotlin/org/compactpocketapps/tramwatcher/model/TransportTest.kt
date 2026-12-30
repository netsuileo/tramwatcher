package org.compactpocketapps.tramwatcher.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TransportTest {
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
}
