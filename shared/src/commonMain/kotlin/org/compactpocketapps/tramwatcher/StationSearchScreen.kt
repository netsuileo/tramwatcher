package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopSearchBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationSearchScreen(
    searchText: TextFieldState,
    searchBarState: SearchBarState,
    searchState: StationSearchState,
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
            StationSearchState.Idle, StationSearchState.Waiting -> Unit
            StationSearchState.Loading -> ListItem(headlineContent = { Text("Searching…") })
            is StationSearchState.Error -> ListItem(
                headlineContent = { Text(searchState.message, color = MaterialTheme.colorScheme.error) },
            )

            is StationSearchState.Results -> StationList(
                searchState.stations,
                listState,
                onStationSelected
            ) { station ->
                FavoriteButton(station.id in favorites) { onFavoriteChange(station, it) }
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
        ListItem(headlineContent = { Text("Favorite stops") })
        if (stations.isEmpty()) {
            ListItem(headlineContent = { Text("No favorites yet. Tap the star next to a search result to add it.") })
        } else {
            StationList(stations, listState, onStationSelected)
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
            ListItem(
                modifier = Modifier.clickable(role = Role.Button) { onStationSelected(station) },
                headlineContent = { Text(station.name) },
                supportingContent = { Text("Stop #${station.id}") },
                trailingContent = trailingContent?.let { action -> { action(station) } },
            )
        }
    }
}

internal data class Station(val id: String, val name: String)

internal sealed interface StationSearchState {
    data object Idle : StationSearchState
    data object Waiting : StationSearchState
    data object Loading : StationSearchState
    data class Results(val stations: List<Station>) : StationSearchState
    data class Error(val message: String) : StationSearchState
}
