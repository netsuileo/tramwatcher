package org.compactpocketapps.tramwatcher.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import org.compactpocketapps.tramwatcher.model.Station
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.favorites_add
import tramwatcher.shared.generated.resources.favorites_remove

@Composable
internal fun FavoriteButton(
    station: Station,
    favorites: FavoritesState,
) {
    val isFavorite = station.id in favorites.stations
    val tint = LocalContentColor.current
    IconToggleButton(
        checked = isFavorite,
        enabled = favorites.loaded,
        onCheckedChange = { favorites.setFavorite(station, it) },
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            tint = if (favorites.loaded) tint else LocalContentColor.current,
            contentDescription = stringResource(if (isFavorite) Res.string.favorites_remove else Res.string.favorites_add),
        )
    }
}
