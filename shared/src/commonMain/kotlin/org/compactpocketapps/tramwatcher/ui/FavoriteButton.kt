package org.compactpocketapps.tramwatcher.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable

@Composable
internal fun FavoriteButton(
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
) {
    val tint = LocalContentColor.current
    IconToggleButton(checked = isFavorite, onCheckedChange = onFavoriteChange) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            tint = tint,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
        )
    }
}
