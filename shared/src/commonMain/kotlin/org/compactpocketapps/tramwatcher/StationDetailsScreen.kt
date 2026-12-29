package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tram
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
    var routes by remember(station.id) { mutableStateOf<LoadState<List<StationRoute>>>(LoadState.Loading) }
    var predictions by remember(station.id) { mutableStateOf<LoadState<List<Departure>>>(LoadState.Loading) }
    var schedule by remember(station.id) { mutableStateOf<LoadState<Timetable>>(LoadState.Loading) }
    LaunchedEffect(station.id, routes) {
        if (routes == LoadState.Loading) routes = service.routes(station)
    }
    LaunchedEffect(station.id, predictions) {
        if (predictions == LoadState.Loading) predictions = service.predictions(station)
    }
    LaunchedEffect(station.id, routes, schedule) {
        if (schedule == LoadState.Loading) {
            when (val currentRoutes = routes) {
                is LoadState.Ready -> schedule = service.schedule(station, currentRoutes.data)
                is LoadState.Error -> schedule = LoadState.Error(currentRoutes.message)
                LoadState.Loading -> Unit
            }
        }
    }

    ScreenScaffold(
        topBar = {
            StationDetailsHeader(
                station,
                routes,
                isFavorite,
                onFavoriteChange,
                onBack,
                predictions == LoadState.Loading || routes == LoadState.Loading,
            ) {
                routes = LoadState.Loading
                predictions = LoadState.Loading
                schedule = LoadState.Loading
            }
        },
    ) { contentModifier ->
        LazyColumn(contentModifier) {
            when (val state = routes) {
                LoadState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                is LoadState.Error -> item { ErrorItem(state.message) }
                is LoadState.Ready -> {
                    if (state.data.isNotEmpty()) {
                        item {
                            val icon = if (station.isTramStop) Icons.Filled.Tram else Icons.Filled.DirectionsBus
                            SectionHeader(routeNumbers(state.data).joinToString(", "), icon)
                        }
                    }
                }
            }
            item { SectionHeader("Live predictions", Icons.Filled.Sensors) }
            when (val state = predictions) {
                LoadState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                is LoadState.Error -> item { ErrorItem(state.message) }
                is LoadState.Ready -> {
                    if (state.data.isEmpty()) item { MessageItem("No live predictions available right now.") }
                    items(state.data) { DepartureItem(it) }
                }
            }
            item { SectionHeader("Scheduled departures · Next 24 hours", Icons.Filled.Schedule) }
            when (val state = schedule) {
                LoadState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                is LoadState.Error -> item { ErrorItem(state.message) }
                is LoadState.Ready -> {
                    if (state.data.incomplete) item { MessageItem("Some timetable data is unavailable.") }
                    if (state.data.departures.isEmpty() && !state.data.incomplete) {
                        item { MessageItem("No scheduled departures in the next 24 hours.") }
                    }
                    items(state.data.departures) { DepartureItem(it) }
                }
            }
        }
    }
}

@Composable
private fun ErrorItem(message: String) {
    ListItem(headlineContent = { Text(message, color = MaterialTheme.colorScheme.error) })
}

@Composable
private fun MessageItem(message: String) {
    ListItem(headlineContent = { Text(message) })
}

@Composable
private fun DepartureItem(departure: Departure) {
    ListItem(
        headlineContent = { Text(departure.route) },
        supportingContent = departure.destination?.let { destination -> { Text(destination) } },
        trailingContent = { Text(departure.time, style = MaterialTheme.typography.bodyLarge) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationDetailsHeader(
    station: Station,
    routes: LoadState<List<StationRoute>>,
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
                    StationSubtitle(station)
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
