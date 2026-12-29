package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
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
        if (schedule != LoadState.Loading) return@LaunchedEffect
        schedule = when (val currentRoutes = routes) {
            LoadState.Loading -> LoadState.Loading
            is LoadState.Error -> currentRoutes
            is LoadState.Ready -> service.schedule(station, currentRoutes.data)
        }
    }

    ScreenScaffold(
        topBar = {
            StationDetailsHeader(
                station = station,
                isFavorite = isFavorite,
                onFavoriteChange = onFavoriteChange,
                onBack = onBack,
                loading = predictions == LoadState.Loading || routes == LoadState.Loading,
                onRefresh = {
                    routes = LoadState.Loading
                    predictions = LoadState.Loading
                    schedule = LoadState.Loading
                },
            )
        },
    ) { contentModifier ->
        LazyColumn(contentModifier) {
            sectionContent(routes) { stationRoutes ->
                if (stationRoutes.isNotEmpty()) {
                    item {
                        val icon = if (station.isTramStop) Icons.Filled.Tram else Icons.Filled.DirectionsBus
                        SectionHeader(routeNumbers(stationRoutes).joinToString(", "), icon)
                    }
                }
            }

            item { SectionHeader("Live predictions", Icons.Filled.Sensors) }
            sectionContent(predictions) { departures ->
                if (departures.isEmpty()) item { MessageItem("No live predictions available right now.") }
                items(departures) { DepartureItem(it) }
            }

            item { SectionHeader("Scheduled departures · Next 24 hours", Icons.Filled.Schedule) }
            sectionContent(schedule) { timetable ->
                if (timetable.incomplete) {
                    item { MessageItem("Some timetable data is unavailable.") }
                } else if (timetable.departures.isEmpty()) {
                    item { MessageItem("No scheduled departures in the next 24 hours.") }
                }
                items(timetable.departures) { DepartureItem(it) }
            }
        }
    }
}

private fun <T> LazyListScope.sectionContent(state: LoadState<T>, content: LazyListScope.(T) -> Unit) {
    when (state) {
        LoadState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        is LoadState.Error -> item { ErrorItem(state.message) }
        is LoadState.Ready -> content(state.data)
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
