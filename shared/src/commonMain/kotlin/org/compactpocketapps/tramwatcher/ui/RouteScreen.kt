package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.serialization.Serializable
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.model.Transport
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.back
import tramwatcher.shared.generated.resources.route_next_stops
import tramwatcher.shared.generated.resources.route_no_stops
import tramwatcher.shared.generated.resources.route_previous_stops

@Serializable
internal data class RouteSelection(
    val routeId: Int,
    val type: Transport?,
    val number: String?,
    val subrouteId: Int? = null,
) {
    fun splitIndex(
        stations: List<Station>,
        stationId: String,
    ): Int = stations.indexOfFirst { it.id == stationId }

    fun resolve(
        subroutes: List<Subroute>,
        stationId: String,
    ): Subroute? {
        if (subrouteId != null) return subroutes.firstOrNull { it.id == subrouteId }

        val serving = subroutes.filter { route -> route.stations.any { it.id == stationId } }
        // Both directions can share a terminus. Prefer the one departing from it.
        val departing = serving.filter { it.stations.last().id != stationId }
        val candidates = departing.ifEmpty { serving }
        return candidates.firstOrNull { it.isMain } ?: candidates.firstOrNull()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RouteScreen(
    service: TransitService,
    station: Station,
    selection: RouteSelection,
    onStationSelected: (Station) -> Unit,
    onBack: () -> Unit,
) {
    val state = rememberRouteState(service, selection.routeId)
    val listState = rememberLazyListState()
    val stops = state.stops(selection, station.id)
    ScreenScaffold(
        topBar = {
            TopAppBar(
                colors = tramwatcherTopAppBarColors(station.isTramStop),
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${routeLabel(selection.type, selection.number)} · ${station.name}",
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            station.compassPoint?.let { Text(" ${it.name}") }
                            StationDirectionIcon(station)
                        }

                        if (stops.isNotEmpty()) {
                            Text(
                                "${stops.first().name} → ${stops.last().name}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { modifier ->
        Column(modifier) {
            when (val result = state.result) {
                LoadState.Loading -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                is LoadState.Error -> {
                    ListItem(headlineContent = { Text(result.message) })
                }

                is LoadState.Ready -> {
                    if (stops.isEmpty()) {
                        ListItem(headlineContent = { Text(stringResource(Res.string.route_no_stops)) })
                        return@Column
                    }
                    val previousTitle = stringResource(Res.string.route_previous_stops)
                    val nextTitle = stringResource(Res.string.route_next_stops)
                    LazyColumn(state = listState) {
                        val index = selection.splitIndex(stops, station.id)
                        if (index < 0) {
                            items(stops) { StationListItem(it, onStationSelected) }
                        } else {
                            stopSection(
                                previousTitle,
                                stops.take(index),
                                state.previousExpanded,
                                onStationSelected,
                                state::togglePrevious,
                            )
                            item { StationListItem(stops[index], onStationSelected, selected = true) }
                            stopSection(
                                nextTitle,
                                stops.drop(index + 1),
                                state.nextExpanded,
                                onStationSelected,
                                state::toggleNext,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.stopSection(
    title: String,
    stops: List<Station>,
    expanded: Boolean,
    onStationSelected: (Station) -> Unit,
    onToggle: () -> Unit,
) {
    if (stops.isEmpty()) return
    item {
        SectionHeader(
            title = title,
            icon = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            modifier =
                Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "Collapse" else "Expand",
                    onClick = onToggle,
                ),
        )
    }
    if (expanded) items(stops) { StationListItem(it, onStationSelected) }
}
