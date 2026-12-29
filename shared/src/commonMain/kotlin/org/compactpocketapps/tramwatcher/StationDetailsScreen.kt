package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun StationDetailsScreen(
    service: TransitService,
    station: Station,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var predictions by remember(station.id) { mutableStateOf<LoadState<List<Departure>>>(LoadState.Loading) }
    var schedule by remember(station.id) { mutableStateOf<LoadState<Timetable>>(LoadState.Loading) }
    LaunchedEffect(station.id, predictions) {
        if (predictions == LoadState.Loading) predictions = service.predictions(station)
    }
    LaunchedEffect(station.id, schedule) {
        if (schedule == LoadState.Loading) schedule = service.schedule(station)
    }

    ScreenScaffold(
        topBar = {
            StationDetailsHeader(station, isFavorite, onFavoriteChange, onBack, predictions == LoadState.Loading) {
                predictions = LoadState.Loading
                schedule = LoadState.Loading
            }
        },
    ) { contentModifier ->
        Column(contentModifier.verticalScroll(rememberScrollState())) {
            SectionHeader("Live predictions", Icons.Filled.Sensors)
            DepartureSection(predictions) { departures ->
                if (departures.isEmpty()) {
                    ListItem(headlineContent = { Text("No live predictions available right now.") })
                }
                DepartureList(departures)
            }
            SectionHeader("Scheduled departures · Next hour", Icons.Filled.Schedule)
            DepartureSection(schedule) { timetable ->
                DepartureList(timetable.departures)
                if (timetable.incomplete) {
                    ListItem(headlineContent = { Text("Some timetable data is unavailable.") })
                } else if (timetable.departures.isEmpty()) {
                    ListItem(headlineContent = { Text("No scheduled departures in the next hour.") })
                }
            }
        }
    }
}

@Composable
private fun <T> DepartureSection(state: LoadState<T>, content: @Composable (T) -> Unit) {
    when (state) {
        LoadState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is LoadState.Error -> ListItem(
            headlineContent = { Text(state.message, color = MaterialTheme.colorScheme.error) },
        )

        is LoadState.Ready -> content(state.data)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationDetailsHeader(
    station: Station,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    TopAppBar(
        colors = tramwatcherTopAppBarColors(station.isTramStop),
        title = {
            Column {
                Text(station.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ProvideTextStyle(MaterialTheme.typography.bodySmall) {
                    StationSubtitle(station, suffix = " · Yekaterinburg time")
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to stops")
            }
        },
        actions = {
            IconButton(onClick = onRefresh, enabled = !loading) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh departures")
            }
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
private fun DepartureList(departures: List<Departure>) {
    for (departure in departures) {
        ListItem(
            headlineContent = { Text(departure.route) },
            supportingContent = departure.destination?.let { destination -> { Text(destination) } },
            trailingContent = { Text(departure.time) },
        )
    }
}
