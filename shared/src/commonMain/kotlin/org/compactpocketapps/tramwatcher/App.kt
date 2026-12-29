package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val searchText = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val service = remember { TransitService() }
    DisposableEffect(service) { onDispose { service.close() } }
    var catalog by remember { mutableStateOf<LoadState<StationCatalog>>(LoadState.Loading) }
    LaunchedEffect(catalog) {
        if (catalog == LoadState.Loading) catalog = service.loadCatalog()
    }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var favorites by remember { mutableStateOf(emptyMap<String, Station>()) }
    val stationListState = rememberLazyListState()
    val favoriteListState = rememberLazyListState()

    LaunchedEffect(searchText.text.toString()) {
        stationListState.requestScrollToItem(0)
    }

    val setFavorite: (Station, Boolean) -> Unit = { station, checked ->
        favorites = if (checked) favorites + (station.id to station) else favorites - station.id
    }
    val goBack: () -> Unit = { selectedStation = null }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = selectedStation != null,
        onBackCompleted = goBack,
    )

    TramwatcherTheme {
        val station = selectedStation
        if (station == null) {
            StationSearchScreen(
                searchText = searchText,
                searchBarState = searchBarState,
                searchState = catalog,
                listState = stationListState,
                favorites = favorites,
                favoriteListState = favoriteListState,
                onSearch = { if (catalog is LoadState.Error) catalog = LoadState.Loading },
                onFavoriteChange = setFavorite,
                onStationSelected = { selectedStation = it },
            )
        } else {
            StationDetailsScreen(
                service = service,
                station = station,
                isFavorite = station.id in favorites,
                onFavoriteChange = { setFavorite(station, it) },
                onBack = goBack,
            )
        }
    }
}
