package org.compactpocketapps.tramwatcher.model

internal data class Departure(
    val route: String,
    val destination: String?,
    val time: String,
)
