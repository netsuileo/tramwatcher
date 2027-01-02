package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Transport

internal fun LazyListScope.routeHeaders(
    routes: List<StationRoute>,
    expandedHeader: String?,
    onRouteSelected: (RouteSelection) -> Unit,
    onExpand: (String?) -> Unit,
) {
    for ([transport, group] in routesByHeader(routes)) {
        val key = transport?.name ?: "Other"
        val expanded = expandedHeader == key
        item(key = key) {
            SectionHeader(
                title = group.map { it.number }.distinct().joinToString(", "),
                icon = routeIcon(transport),
                modifier = Modifier.clickable(role = Role.Button) { onExpand(if (expanded) null else key) },
                trailingContent = {
                    if (expanded) {
                        Icon(Icons.Filled.ExpandLess, contentDescription = "Collapse routes")
                    } else {
                        Icon(Icons.Filled.ExpandMore, contentDescription = "Expand routes")
                    }
                },
            )
        }
        if (expanded) {
            items(group) { route ->
                ListItem(
                    modifier =
                        Modifier.clickable(enabled = route.id != null, role = Role.Button) {
                            route.id?.let { onRouteSelected(RouteSelection(it, route.label)) }
                        },
                    headlineContent = { Text(route.label) },
                    supportingContent = route.name?.let { { Text(it) } },
                )
            }
        }
    }
}

// Trolleybuses share the bus header but keep their own labels and timetable codes.
private val StationRoute.headerType: Transport?
    get() = if (type == Transport.TROLLEYBUS) Transport.BUS else type

private val routeNumberOrder =
    compareBy<StationRoute> { route ->
        route.number.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE
    }.thenBy { it.number.lowercase() }

internal fun routesByHeader(routes: List<StationRoute>): Map<Transport?, List<StationRoute>> =
    routes.distinct().sortedWith(routeNumberOrder).groupBy(StationRoute::headerType)

private fun routeIcon(transport: Transport?) =
    when (transport) {
        Transport.TRAM -> Icons.Filled.Tram
        Transport.BUS, Transport.TROLLEYBUS -> Icons.Filled.DirectionsBus
        Transport.ROUTE_TAXI -> Icons.Filled.AirportShuttle
        null -> Icons.Filled.Route
    }
