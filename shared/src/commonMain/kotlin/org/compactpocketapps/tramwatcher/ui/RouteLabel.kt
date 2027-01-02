package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import org.compactpocketapps.tramwatcher.model.Transport
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.transport_bus
import tramwatcher.shared.generated.resources.transport_route
import tramwatcher.shared.generated.resources.transport_route_taxi
import tramwatcher.shared.generated.resources.transport_tram
import tramwatcher.shared.generated.resources.transport_trolleybus

/** Builds a route label like "Tram 7" or "Bus" from structured transport data. */
@Composable
internal fun routeLabel(
    type: Transport?,
    number: String?,
): String {
    val label =
        when (type) {
            Transport.TRAM -> stringResource(Res.string.transport_tram)
            Transport.BUS -> stringResource(Res.string.transport_bus)
            Transport.TROLLEYBUS -> stringResource(Res.string.transport_trolleybus)
            Transport.ROUTE_TAXI -> stringResource(Res.string.transport_route_taxi)
            null -> stringResource(Res.string.transport_route)
        }
    return if (number == null) label else "$label $number"
}
