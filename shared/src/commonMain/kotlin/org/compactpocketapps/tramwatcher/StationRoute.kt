package org.compactpocketapps.tramwatcher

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

internal data class StationRoute(val type: Transport?, val number: String) {
    val label = routeLabel(type, number)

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

internal fun routeNumbers(routes: List<StationRoute>): List<String> = routes.map { it.number }
    .distinct()
    .sortedBy { it.lowercase() }
