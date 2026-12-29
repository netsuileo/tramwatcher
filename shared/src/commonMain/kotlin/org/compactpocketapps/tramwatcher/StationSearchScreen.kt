package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationSearchScreen(
    searchText: TextFieldState,
    searchBarState: SearchBarState,
    searchState: LoadState<StationCatalog>,
    listState: LazyListState,
    favorites: Map<String, Station>,
    favoriteListState: LazyListState,
    onSearch: () -> Unit,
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
            onSearch = { onSearch() },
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
            FavoriteStations(favorites.values.toList(), favoriteListState, onStationSelected, modifier)
        }
    }

    ExpandedFullScreenSearchBar(state = searchBarState, inputField = inputField) {
        when (searchState) {
            LoadState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            is LoadState.Error -> ListItem(
                headlineContent = { Text(searchState.message, color = MaterialTheme.colorScheme.error) },
                trailingContent = { TextButton(onClick = onSearch) { Text("Retry") } },
            )

            is LoadState.Ready -> {
                val query = searchText.text.toString().trim()
                if (query.isNotEmpty()) {
                    val matches = remember(searchState, query) { searchState.data.search(query) }
                    StationList(matches, listState, onStationSelected) { station ->
                        FavoriteButton(station.id in favorites) { onFavoriteChange(station, it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteStations(
    stations: List<Station>,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        SectionHeader("Favorite stops", Icons.Filled.Star)
        if (stations.isEmpty()) {
            ListItem(
                headlineContent = { Text("No favorites yet") },
                supportingContent = { Text("Search for a stop and tap its star to add it here.") },
            )
        } else {
            val trams = stations.filter { it.isTramStop }
            val buses = stations.filterNot { it.isTramStop }
            LazyColumn(state = listState) {
                if (trams.isNotEmpty()) {
                    item(key = "tram-favorites-header") {
                        SectionHeader("Trams", Icons.Filled.Tram)
                    }
                    items(trams, key = { "tram-favorite-${it.id}" }) { station ->
                        StationListItem(station, onStationSelected)
                    }
                }
                if (buses.isNotEmpty()) {
                    item(key = "bus-favorites-header") {
                        SectionHeader("Buses", Icons.Filled.DirectionsBus)
                    }
                    items(buses, key = { "bus-favorite-${it.id}" }) { station ->
                        StationListItem(station, onStationSelected)
                    }
                }
            }
        }
    }
}

@Composable
private fun StationList(
    stations: List<Station>,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    trailingContent: (@Composable (Station) -> Unit)? = null,
) {
    if (stations.isEmpty()) {
        ListItem(headlineContent = { Text("No stops found.") })
        return
    }
    LazyColumn(state = listState) {
        items(stations, key = { it.id }) { station ->
            StationListItem(station, onStationSelected, trailingContent)
        }
    }
}

@Composable
private fun StationListItem(
    station: Station,
    onStationSelected: (Station) -> Unit,
    trailingContent: (@Composable (Station) -> Unit)? = null,
) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button) { onStationSelected(station) },
        leadingContent = {
            if (station.isTramStop) {
                Icon(Icons.Filled.Tram, contentDescription = "Tram stop")
            } else {
                Icon(Icons.Filled.DirectionsBus, contentDescription = "Bus stop")
            }
        },
        headlineContent = { Text(station.name) },
        supportingContent = { StationSubtitle(station) },
        trailingContent = trailingContent?.let { action -> { action(station) } },
    )
}
