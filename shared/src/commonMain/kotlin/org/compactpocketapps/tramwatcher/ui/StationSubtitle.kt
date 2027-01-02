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
import org.compactpocketapps.tramwatcher.model.Station

@Composable
internal fun StationSubtitle(station: Station) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StationDirectionIcon(station)
        Text(station.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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
