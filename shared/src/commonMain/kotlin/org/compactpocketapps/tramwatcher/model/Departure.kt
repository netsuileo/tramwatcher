package org.compactpocketapps.tramwatcher.model

internal data class Departure(
    val type: Transport?,
    val number: String?,
    val destination: String?,
    val time: String,
    val remaining: String? = null,
    val tomorrow: Boolean = false,
    val routeId: Int? = null,
    val subrouteId: Int? = null,
)
