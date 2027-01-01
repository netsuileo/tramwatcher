package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Serializable

@Serializable
internal data class StationRoute(
    val type: Transport?,
    val number: String,
) {
    val label: String get() = routeLabel(type, number)
}

internal fun routeLabel(
    type: Transport?,
    number: String?,
): String {
    val label = type?.label ?: "Route"
    return if (number == null) label else "$label $number"
}
