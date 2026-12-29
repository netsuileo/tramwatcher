package org.compactpocketapps.tramwatcher

import kotlinx.serialization.Serializable

@Serializable
internal enum class Transport(val label: String, val code: String) {
    TRAM("Tram", "Тр"),
    BUS("Bus", "А"),
    TROLLEYBUS("Trolleybus", "Т"),
    ROUTE_TAXI("Route taxi", "М"),
    ;

    companion object {
        fun forRoute(number: String?, portalTypeId: Int): Transport? {
            val routeNumber = number?.toIntOrNull() ?: return fromPortalId(portalTypeId)
            return when (routeNumber) {
                in 1..24 -> TRAM
                in 25..39 -> TROLLEYBUS
                in 40..99 -> BUS
                else -> fromPortalId(portalTypeId)
            }
        }

        private fun fromPortalId(id: Int): Transport? = when (id) {
            0, 4 -> TRAM
            1 -> BUS
            2 -> TROLLEYBUS
            3 -> ROUTE_TAXI
            else -> null
        }
    }
}

@Serializable
internal data class StationRoute(val type: Transport?, val number: String) {
    val label: String get() = routeLabel(type, number)

    companion object {
        fun from(routes: List<StationRouteResponse>): List<StationRoute> = routes.map { route ->
            StationRoute(Transport.forRoute(route.number, route.routeTypeId), route.number)
        }.distinct()
    }
}

internal fun routeLabel(type: Transport?, number: String?): String {
    val label = type?.label ?: "Route"
    return if (number == null) label else "$label $number"
}

// Trolleybuses share the bus header but keep their own labels and timetable codes.
private val StationRoute.headerType: Transport?
    get() = if (type == Transport.TROLLEYBUS) Transport.BUS else type

private val routeNumberOrder = compareBy<StationRoute> { route ->
    route.number.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE
}.thenBy { it.number.lowercase() }

internal fun routeNumbersByHeader(routes: List<StationRoute>): Map<Transport?, List<String>> = routes
    .sortedWith(routeNumberOrder)
    .groupBy(StationRoute::headerType, StationRoute::number)
    .mapValues { (_, numbers) -> numbers.distinct() }
