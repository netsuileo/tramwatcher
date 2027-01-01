package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Tram
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Transport

internal fun LazyListScope.routeHeaders(routes: List<StationRoute>) {
    for ([transport, numbers] in routeNumbersByHeader(routes)) {
        item { SectionHeader(numbers.joinToString(", "), routeIcon(transport)) }
    }
}

// Trolleybuses share the bus header but keep their own labels and timetable codes.
private val StationRoute.headerType: Transport?
    get() = if (type == Transport.TROLLEYBUS) Transport.BUS else type

private val routeNumberOrder =
    compareBy<StationRoute> { route ->
        route.number.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE
    }.thenBy { it.number.lowercase() }

internal fun routeNumbersByHeader(routes: List<StationRoute>): Map<Transport?, List<String>> =
    routes
        .sortedWith(routeNumberOrder)
        .groupBy(StationRoute::headerType, StationRoute::number)
        .mapValues { [_, numbers] -> numbers.distinct() }

private fun routeIcon(transport: Transport?) =
    when (transport) {
        Transport.TRAM -> Icons.Filled.Tram
        Transport.BUS, Transport.TROLLEYBUS -> Icons.Filled.DirectionsBus
        Transport.ROUTE_TAXI -> Icons.Filled.AirportShuttle
        null -> Icons.Filled.Route
    }
