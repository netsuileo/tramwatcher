package org.compactpocketapps.tramwatcher.model

internal data class Departure(
    val route: String,
    val destination: String?,
    val time: String,
    val routeId: Int? = null,
    val subrouteId: Int? = null,
)
