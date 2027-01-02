package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopSearchBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.service.LoadState
import org.jetbrains.compose.resources.stringResource
import tramwatcher.shared.generated.resources.Res
import tramwatcher.shared.generated.resources.favorites_buses
import tramwatcher.shared.generated.resources.favorites_trams
import tramwatcher.shared.generated.resources.search_clear
import tramwatcher.shared.generated.resources.search_close
import tramwatcher.shared.generated.resources.search_no_favorites
import tramwatcher.shared.generated.resources.search_no_favorites_hint
import tramwatcher.shared.generated.resources.search_no_results
import tramwatcher.shared.generated.resources.search_placeholder
import tramwatcher.shared.generated.resources.search_retry
import tramwatcher.shared.generated.resources.search_selected_stop
import tramwatcher.shared.generated.resources.stop_bus
import tramwatcher.shared.generated.resources.stop_tram

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationSearchScreen(
    search: SearchState,
    favorites: FavoritesState,
    onStationSelected: (Station) -> Unit,
) {
    val expanded = search.expanded

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = search.input,
            searchBarState = search.bar,
            onSearch = { search.retryCatalog() },
            placeholder = { Text(stringResource(Res.string.search_placeholder)) },
            leadingIcon = {
                if (expanded) {
                    IconButton(onClick = search::collapse) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.search_close))
                    }
                } else {
                    Icon(Icons.Filled.Search, contentDescription = null)
                }
            },
            trailingIcon = {
                if (search.query.isNotEmpty()) {
                    IconButton(onClick = search::clear) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.search_clear))
                    }
                }
            },
        )
    }

    ScreenScaffold(topBar = { TopSearchBar(state = search.bar, inputField = inputField) }) { modifier ->
        if (!expanded && favorites.loaded) {
            FavoriteStations(favorites.stations.values, search.favoritesList, onStationSelected, modifier)
        }
    }

    ExpandedFullScreenSearchBar(state = search.bar, inputField = inputField) {
        when (val catalog = search.catalog) {
            LoadState.Loading -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            is LoadState.Error -> {
                ListItem(
                    headlineContent = { Text(catalog.message, color = MaterialTheme.colorScheme.error) },
                    trailingContent = { TextButton(onClick = search::retryCatalog) { Text(stringResource(Res.string.search_retry)) } },
                )
            }

            is LoadState.Ready -> {
                SearchResults(
                    catalog = catalog.data,
                    query = search.query.trim(),
                    listState = search.resultsList,
                    onStationSelected = onStationSelected,
                ) { station ->
                    FavoriteButton(station, favorites)
                }
            }
        }
    }
}

@Composable
private fun FavoriteStations(
    stations: Collection<Station>,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        if (stations.isEmpty()) {
            ListItem(
                headlineContent = { Text(stringResource(Res.string.search_no_favorites)) },
                supportingContent = { Text(stringResource(Res.string.search_no_favorites_hint)) },
            )
            return@Column
        }

        val [trams, buses] = stations.partition { it.isTramStop }
        val tramsTitle = stringResource(Res.string.favorites_trams)
        val busesTitle = stringResource(Res.string.favorites_buses)
        LazyColumn(state = listState) {
            favoriteSection(tramsTitle, Icons.Filled.Tram, trams, onStationSelected)
            favoriteSection(busesTitle, Icons.Filled.DirectionsBus, buses, onStationSelected)
        }
    }
}

private fun LazyListScope.favoriteSection(
    title: String,
    icon: ImageVector,
    stations: List<Station>,
    onStationSelected: (Station) -> Unit,
) {
    if (stations.isEmpty()) return

    item(key = title) { SectionHeader(title, icon) }
    items(stations, key = { it.id }) { station -> StationListItem(station, onStationSelected) }
}

@Composable
private fun SearchResults(
    catalog: StationCatalog,
    query: String,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    favoriteButton: @Composable (Station) -> Unit,
) {
    if (query.isEmpty()) return

    val matches = remember(catalog, query) { catalog.search(query) }
    if (matches.isEmpty()) {
        ListItem(headlineContent = { Text(stringResource(Res.string.search_no_results)) })
        return
    }
    LazyColumn(state = listState) {
        items(matches, key = { it.id }) { station ->
            StationListItem(
                station,
                onStationSelected,
                leadingContent = {
                    if (station.isTramStop) {
                        Icon(Icons.Filled.Tram, contentDescription = stringResource(Res.string.stop_tram))
                    } else {
                        Icon(Icons.Filled.DirectionsBus, contentDescription = stringResource(Res.string.stop_bus))
                    }
                },
                trailingContent = { favoriteButton(station) },
            )
        }
    }
}

@Composable
internal fun StationListItem(
    station: Station,
    onStationSelected: (Station) -> Unit,
    selected: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button) { onStationSelected(station) },
        leadingContent = leadingContent,
        overlineContent =
            if (selected) {
                { Text(stringResource(Res.string.search_selected_stop)) }
            } else {
                null
            },
        headlineContent = { Text(station.name) },
        supportingContent = { StationSubtitle(station) },
        trailingContent = trailingContent,
    )
}
