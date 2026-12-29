package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

import androidx.compose.ui.text.style.TextOverflow


@Composable
internal fun StationDetailsScreen(
    station: Station,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    ScreenScaffold(
        topBar = { StationDetailsHeader(station, isFavorite, onFavoriteChange, onBack) },
    ) { contentModifier ->
        Column(contentModifier.verticalScroll(rememberScrollState())) {
            TramList(header = "Live predictions", departures = samplePredictions)
            TramList(header = "Scheduled departures", departures = sampleSchedule)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationDetailsHeader(
    station: Station,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    TopAppBar(
        colors = tramwatcherTopAppBarColors(),
        title = {
            Column {
                Text(station.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "Stop #${station.id} · Sample data, not live",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to stops")
            }
        },
        actions = {
            FavoriteButton(isFavorite, onFavoriteChange)
        },
    )
}

@Composable
internal fun FavoriteButton(isFavorite: Boolean, onFavoriteChange: (Boolean) -> Unit) {
    val tint = LocalContentColor.current
    IconToggleButton(checked = isFavorite, onCheckedChange = onFavoriteChange) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            tint = tint,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
        )
    }
}

@Composable
private fun TramList(header: String, departures: List<SampleDeparture>) {
    ListItem(headlineContent = { Text(header) })
    for (departure in departures) {
        ListItem(
            headlineContent = { Text("Tram ${departure.route}") },
            supportingContent = { Text(departure.destination) },
            trailingContent = { Text(departure.time) },
        )
    }
}

private data class SampleDeparture(val route: String, val destination: String, val time: String)

private val samplePredictions = listOf(
    SampleDeparture("3", "North Loop", "In 3 min"),
    SampleDeparture("7", "South Terminal", "In 8 min"),
    SampleDeparture("12", "Hilltop", "In 12 min"),
)

private val sampleSchedule = listOf(
    SampleDeparture("3", "North Loop", "14:04"),
    SampleDeparture("7", "South Terminal", "14:10"),
    SampleDeparture("12", "Hilltop", "14:15"),
    SampleDeparture("3", "North Loop", "14:24"),
    SampleDeparture("7", "South Terminal", "14:30"),
    SampleDeparture("12", "Hilltop", "14:35"),
)
