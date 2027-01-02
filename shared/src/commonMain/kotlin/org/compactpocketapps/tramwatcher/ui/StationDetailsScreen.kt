package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.compactpocketapps.tramwatcher.model.Departure
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.Predictions
import org.compactpocketapps.tramwatcher.service.TransitService
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.back
import tramwatcher.shared.generated.resources.live_predictions
import tramwatcher.shared.generated.resources.next_24_hours
import tramwatcher.shared.generated.resources.no_predictions
import tramwatcher.shared.generated.resources.no_scheduled_departures
import tramwatcher.shared.generated.resources.refresh
import tramwatcher.shared.generated.resources.refresh_failed_updated_at
import tramwatcher.shared.generated.resources.schedule_incomplete
import tramwatcher.shared.generated.resources.scheduled_departures
import tramwatcher.shared.generated.resources.tomorrow
import tramwatcher.shared.generated.resources.updated_at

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
    var predictionsExpanded by rememberSaveable { mutableStateOf(true) }
    var scheduleExpanded by rememberSaveable { mutableStateOf(true) }
    // Measuring a partial list would clamp a restored position to the loading rows.
    val restoringScroll =
        remember(state) {
            listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0
        }

    ScreenScaffold(
        topBar = {
            Box {
                StationDetailsHeader(
                    station = station,
                    favorites = favorites,
                    onBack = onBack,
                    refreshEnabled = state.refreshEnabled,
                    onRefresh = state::refresh,
                )
                if (state.refreshing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.BottomCenter))
                }
            }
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
            livePredictions(state.predictions, state.predictionRefreshFailed, onRouteSelected, predictionsExpanded) {
                predictionsExpanded = !predictionsExpanded
            }
            scheduledDepartures(state.schedule, scheduleExpanded) { scheduleExpanded = !scheduleExpanded }
        }
    }
}

private fun LazyListScope.livePredictions(
    predictions: LoadState<Predictions>,
    refreshFailed: Boolean,
    onRouteSelected: (RouteSelection) -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    item(key = "predictions") {
        val updatedAt = (predictions as? LoadState.Ready)?.data?.updatedAt
        ExpandableSectionHeader(
            title = stringResource(Res.string.live_predictions),
            icon = Icons.Filled.Sensors,
            expanded = expanded,
            onToggle = onToggle,
            supportingContent =
                updatedAt?.let { time ->
                    {
                        if (refreshFailed) {
                            Text(
                                stringResource(Res.string.refresh_failed_updated_at).format(time),
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            Text(stringResource(Res.string.updated_at).format(time))
                        }
                    }
                },
        )
    }
    if (!expanded) return
    sectionContent(predictions) { snapshot ->
        val departures = snapshot.departures
        if (departures.isEmpty()) item { MessageItem(stringResource(Res.string.no_predictions)) }
        items(departures.size, key = { "prediction:$it" }) { index ->
            val departure = departures[index]
            val id = departure.routeId
            val modifier =
                if (id == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button) {
                        onRouteSelected(
                            RouteSelection(id, departure.type, departure.number, departure.subrouteId),
                        )
                    }
                }
            DepartureItem(departure, modifier)
        }
    }
}

private fun LazyListScope.scheduledDepartures(
    schedule: LoadState<Timetable>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    item(key = "schedule") {
        ExpandableSectionHeader(
            title = stringResource(Res.string.scheduled_departures),
            icon = Icons.Filled.Schedule,
            expanded = expanded,
            onToggle = onToggle,
            supportingContent = { Text(stringResource(Res.string.next_24_hours)) },
        )
    }
    if (!expanded) return
    sectionContent(schedule) { [departures, incomplete] ->
        if (incomplete) {
            item { MessageItem(stringResource(Res.string.schedule_incomplete)) }
        } else if (departures.isEmpty()) {
            item { MessageItem(stringResource(Res.string.no_scheduled_departures)) }
        }
        val tomorrow = departures.indexOfFirst { it.tomorrow }
        items(departures.size, key = { "scheduled:$it" }) { index ->
            if (index == tomorrow) SectionHeader(stringResource(Res.string.tomorrow), Icons.Filled.Schedule)
            DepartureItem(departures[index])
        }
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
    val destination = departure.destination
    val time = departure.time
    ListItem(
        modifier = modifier,
        headlineContent = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    routeLabel(departure.type, departure.number),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val timeStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                    departure.remaining?.let { Text(it, style = timeStyle) }
                    Text(time, style = timeStyle)
                }
            }
        },
        supportingContent = destination?.let { { Text(it) } },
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
        },
        actions = {
            IconButton(onClick = onRefresh, enabled = refreshEnabled) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(Res.string.refresh))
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
