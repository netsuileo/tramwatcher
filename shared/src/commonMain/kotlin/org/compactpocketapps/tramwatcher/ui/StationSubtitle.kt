package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.East
import androidx.compose.material.icons.filled.North
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.SouthEast
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.West
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import org.compactpocketapps.tramwatcher.model.CompassPoint
import org.compactpocketapps.tramwatcher.model.Station
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.compass_east
import tramwatcher.shared.generated.resources.compass_north
import tramwatcher.shared.generated.resources.compass_northeast
import tramwatcher.shared.generated.resources.compass_northwest
import tramwatcher.shared.generated.resources.compass_south
import tramwatcher.shared.generated.resources.compass_southeast
import tramwatcher.shared.generated.resources.compass_southwest
import tramwatcher.shared.generated.resources.compass_west

@Composable
internal fun StationSubtitle(station: Station) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StationDirectionIcon(station)
        val point = station.compassPoint
        val text =
            if (point != null) {
                "${compassLabel(point)} · #${station.id}"
            } else {
                "#${station.id}"
            }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun compassLabel(point: CompassPoint): String =
    when (point) {
        CompassPoint.N -> stringResource(Res.string.compass_north)
        CompassPoint.NE -> stringResource(Res.string.compass_northeast)
        CompassPoint.E -> stringResource(Res.string.compass_east)
        CompassPoint.SE -> stringResource(Res.string.compass_southeast)
        CompassPoint.S -> stringResource(Res.string.compass_south)
        CompassPoint.SW -> stringResource(Res.string.compass_southwest)
        CompassPoint.W -> stringResource(Res.string.compass_west)
        CompassPoint.NW -> stringResource(Res.string.compass_northwest)
    }

@Composable
internal fun StationDirectionIcon(station: Station) {
    station.compassDegrees?.let { bearing ->
        val icon =
            when (bearing) {
                45 -> Icons.Filled.NorthEast
                90 -> Icons.Filled.East
                135 -> Icons.Filled.SouthEast
                180 -> Icons.Filled.South
                225 -> Icons.Filled.SouthWest
                270 -> Icons.Filled.West
                315 -> Icons.Filled.NorthWest
                else -> Icons.Filled.North
            }
        Icon(icon, contentDescription = "$bearing°")
    }
}
