package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopSearchBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.service.LoadState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationSearchScreen(
    searchText: TextFieldState,
    searchBarState: SearchBarState,
    catalog: LoadState<StationCatalog>,
    searchListState: LazyListState,
    favorites: Map<String, Station>,
    favoriteListState: LazyListState,
    onRetryCatalog: () -> Unit,
    onFavoriteChange: (Station, Boolean) -> Unit,
    onStationSelected: (Station) -> Unit,
) {
    val expanded = searchBarState.currentValue == SearchBarValue.Expanded
    val scope = rememberCoroutineScope()
    LaunchedEffect(expanded) {
        if (!expanded) searchText.clearText()
    }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = searchText,
            searchBarState = searchBarState,
            onSearch = { onRetryCatalog() },
            placeholder = { Text("Search stops") },
            leadingIcon = {
                if (expanded) {
                    IconButton(onClick = { scope.launch { searchBarState.animateToCollapsed() } }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
                    }
                } else {
                    Icon(Icons.Filled.Search, contentDescription = null)
                }
            },
            trailingIcon = {
                if (searchText.text.isNotEmpty()) {
                    IconButton(onClick = { searchText.clearText() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
        )
    }

    ScreenScaffold(topBar = { TopSearchBar(state = searchBarState, inputField = inputField) }) { modifier ->
        if (!expanded) {
            FavoriteStations(favorites.values, favoriteListState, onStationSelected, modifier)
        }
    }

    ExpandedFullScreenSearchBar(state = searchBarState, inputField = inputField) {
        when (catalog) {
            LoadState.Loading -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            is LoadState.Error -> {
                ListItem(
                    headlineContent = { Text(catalog.message, color = MaterialTheme.colorScheme.error) },
                    trailingContent = { TextButton(onClick = onRetryCatalog) { Text("Retry") } },
                )
            }

            is LoadState.Ready -> {
                SearchResults(
                    catalog = catalog.data,
                    query = searchText.text.toString().trim(),
                    listState = searchListState,
                    onStationSelected = onStationSelected,
                ) { station ->
                    FavoriteButton(station.id in favorites) { onFavoriteChange(station, it) }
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
                headlineContent = { Text("No favorites yet") },
                supportingContent = { Text("Search for a stop and tap its star to add it here.") },
            )
            return@Column
        }

        val [trams, buses] = stations.partition { it.isTramStop }
        LazyColumn(state = listState) {
            favoriteSection("Trams", Icons.Filled.Tram, trams, onStationSelected)
            favoriteSection("Buses", Icons.Filled.DirectionsBus, buses, onStationSelected)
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
        ListItem(headlineContent = { Text("No stops found.") })
        return
    }
    LazyColumn(state = listState) {
        items(matches, key = { it.id }) { station ->
            StationListItem(
                station,
                onStationSelected,
                leadingContent = {
                    if (station.isTramStop) {
                        Icon(Icons.Filled.Tram, contentDescription = "Tram stop")
                    } else {
                        Icon(Icons.Filled.DirectionsBus, contentDescription = "Bus stop")
                    }
                },
                trailingContent = { favoriteButton(station) },
            )
        }
    }
}

@Composable
private fun StationListItem(
    station: Station,
    onStationSelected: (Station) -> Unit,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button) { onStationSelected(station) },
        leadingContent = leadingContent,
        headlineContent = { Text(station.name) },
        supportingContent = { StationSubtitle(station) },
        trailingContent = trailingContent,
    )
}
