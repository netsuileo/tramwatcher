package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
internal fun StationSearchScreen(
    searchText: TextFieldState,
    isSearching: Boolean,
    searchState: StationSearchState,
    listState: LazyListState,
    favoriteStations: List<Station>,
    favoriteListState: LazyListState,
    onSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onStationSelected: (Station) -> Unit,
) {
    val canSearch = searchState != StationSearchState.Loading
    val focusManager = LocalFocusManager.current
    val submitSearch = {
        if (canSearch) {
            focusManager.clearFocus()
            onSearch()
        }
    }

    ScreenScaffold(
        topBar = {
            StationSearchAppBar(
                searchText = searchText,
                isSearching = isSearching,
                canClearSearch = searchText.text.isNotEmpty() || searchState != StationSearchState.Idle,
                onSearch = submitSearch,
                onOpenSearch = onOpenSearch,
                onClearSearch = onClearSearch,
                onCloseSearch = onCloseSearch,
            )
        },
    ) { contentModifier ->
        Column(
            modifier = contentModifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSearching) {
                Button(onClick = submitSearch, enabled = canSearch) {
                    Text("Search stops")
                }
            }

            when (searchState) {
                StationSearchState.Idle -> FavoriteStations(
                    stations = favoriteStations,
                    listState = favoriteListState,
                    onStationSelected = onStationSelected,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )

                StationSearchState.Loading -> Text("Searching…")
                is StationSearchState.Error -> Text(searchState.message, color = MaterialTheme.colorScheme.error)
                is StationSearchState.Results -> {
                    val heading = if (searchState.query.isEmpty()) "Stops" else "Stops matching ${searchState.query}"
                    Text(heading, style = MaterialTheme.typography.titleMedium)
                    if (searchState.stations.isEmpty()) {
                        Text("No stops found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        StationList(
                            stations = searchState.stations,
                            listState = listState,
                            onStationSelected = onStationSelected,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StationSearchAppBar(
    searchText: TextFieldState,
    isSearching: Boolean,
    canClearSearch: Boolean,
    onSearch: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    TopAppBar(
        title = {
            if (isSearching) {
                TextField(
                    state = searchText,
                    modifier = Modifier.widthIn(max = AppContentMaxWidth)
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .focusRequester(focusRequester),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    placeholder = { Text("Search stops") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { onSearch() },
                )
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
            } else {
                Text("Tramwatcher")
            }
        },
        navigationIcon = {
            if (isSearching) {
                CloseSearchButton(onClick = onCloseSearch)
            }
        },
        actions = {
            if (!isSearching) {
                SearchStationsButton(onClick = onOpenSearch)
            } else if (canClearSearch) {
                ClearSearchButton(onClick = onClearSearch)
            }
        },
    )
}

@Composable
private fun SearchStationsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Search, contentDescription = "Search stops")
    }
}

@Composable
private fun ClearSearchButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Close, contentDescription = "Clear search")
    }
}

@Composable
private fun CloseSearchButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
    }
}

@Composable
private fun FavoriteStations(
    stations: List<Station>,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    modifier: Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Favorite stops", style = MaterialTheme.typography.titleMedium)
        if (stations.isEmpty()) {
            Text(
                "No favorites yet. Open a stop and tap the star to add it.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            StationList(
                stations = stations,
                listState = listState,
                onStationSelected = onStationSelected,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StationList(
    stations: List<Station>,
    listState: LazyListState,
    onStationSelected: (Station) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(modifier = modifier, state = listState) {
        items(stations, key = { it.id }) { station ->
            ListItem(
                modifier = Modifier.clickable(role = Role.Button) { onStationSelected(station) },
                headlineContent = { Text(station.name) },
                supportingContent = { Text("Stop #${station.id}") },
            )
        }
    }
}

internal data class Station(val id: String, val name: String)

internal sealed interface StationSearchState {
    data object Idle : StationSearchState
    data object Loading : StationSearchState
    data class Results(val query: String, val stations: List<Station>) : StationSearchState
    data class Error(val message: String) : StationSearchState
}
