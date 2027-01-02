package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService

private val BusGreen = Color(0xFF21663C)

@Composable
internal fun StationDetailsScreen(
    service: TransitService,
    station: Station,
    favorites: FavoritesState,
    onRouteSelected: (RouteSelection) -> Unit,
    onBack: () -> Unit,
) {
    val state = rememberStationDetailsState(service, station)
    val listState = rememberLazyListState()
    // Measuring a partial list would clamp a restored position to the loading rows.
    val restoringScroll =
        remember(state) {
            listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0
        }

    ScreenScaffold(
        topBar = {
            StationDetailsHeader(
                station = station,
                favorites = favorites,
                onBack = onBack,
                refreshEnabled = state.refreshEnabled,
                onRefresh = state::refresh,
            )
        },
    ) { contentModifier ->
        if (restoringScroll && !state.sectionsLoaded) {
            Column(contentModifier) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@ScreenScaffold
        }
        LazyColumn(contentModifier, state = listState) {
            sectionContent(state.routes) { list ->
                routeHeaders(list, state.expandedHeader, onRouteSelected, state::expandHeader)
            }
            livePredictions(state.predictions, onRouteSelected)
            scheduledDepartures(state.schedule)
        }
    }
}

private fun LazyListScope.livePredictions(
    predictions: LoadState<List<Departure>>,
    onRouteSelected: (RouteSelection) -> Unit,
) {
    item(key = "predictions") { SectionHeader("Live predictions", Icons.Filled.Sensors) }
    sectionContent(predictions) { departures ->
        if (departures.isEmpty()) item { MessageItem("No live predictions available right now.") }
        items(departures.size, key = { "prediction:$it" }) { index ->
            val departure = departures[index]
            val id = departure.routeId
            val modifier =
                if (id == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button) {
                        onRouteSelected(
                            RouteSelection(
                                id,
                                departure.route,
                                departure.subrouteId,
                                fromPrediction = true,
                            ),
                        )
                    }
                }
            DepartureItem(departure, modifier)
        }
    }
}

private fun LazyListScope.scheduledDepartures(schedule: LoadState<Timetable>) {
    item(key = "schedule") { SectionHeader("Scheduled departures · Next 24 hours", Icons.Filled.Schedule) }
    sectionContent(schedule) { [departures, incomplete] ->
        if (incomplete) {
            item { MessageItem("Some timetable data is unavailable.") }
        } else if (departures.isEmpty()) {
            item { MessageItem("No scheduled departures in the next 24 hours.") }
        }
        items(departures.size, key = { "scheduled:$it" }) { DepartureItem(departures[it]) }
    }
}

private fun <T> LazyListScope.sectionContent(
    state: LoadState<T>,
    content: LazyListScope.(T) -> Unit,
) {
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
private fun DepartureItem(
    departure: Departure,
    modifier: Modifier = Modifier,
) {
    val [route, destination, time] = departure
    ListItem(
        modifier = modifier,
        headlineContent = { Text(route) },
        supportingContent = destination?.let { { Text(it) } },
        trailingContent = { Text(time, style = MaterialTheme.typography.bodyLarge) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationDetailsHeader(
    station: Station,
    favorites: FavoritesState,
    onBack: () -> Unit,
    refreshEnabled: Boolean,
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            IconButton(onClick = onRefresh, enabled = refreshEnabled) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh departures")
            }
            FavoriteButton(station, favorites)
        },
    )
}

@Composable
internal fun tramwatcherTopAppBarColors(isTramStop: Boolean): TopAppBarColors {
    val background = if (isTramStop) MaterialTheme.colorScheme.primary else BusGreen
    return TopAppBarDefaults.topAppBarColors(
        containerColor = background,
        scrolledContainerColor = background,
        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
        titleContentColor = MaterialTheme.colorScheme.onPrimary,
        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
    )
}
