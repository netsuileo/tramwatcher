package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Serializable

@Serializable
internal enum class Transport(
    val code: String,
) {
    TRAM("Тр"),
    BUS("А"),
    TROLLEYBUS("Т"),
    ROUTE_TAXI("М"),
    ;

    companion object {
        fun forRoute(
            number: String?,
            portalTypeId: Int,
        ): Transport? {
            val routeNumber = number?.toIntOrNull() ?: return fromPortalId(portalTypeId)
            return when (routeNumber) {
                in 1..24 -> TRAM
                in 25..39 -> TROLLEYBUS
                in 40..99 -> BUS
                else -> fromPortalId(portalTypeId)
            }
        }

        private fun fromPortalId(id: Int): Transport? =
            when (id) {
                0, 4 -> TRAM
                1 -> BUS
                2 -> TROLLEYBUS
                3 -> ROUTE_TAXI
                else -> null
            }
    }
}
