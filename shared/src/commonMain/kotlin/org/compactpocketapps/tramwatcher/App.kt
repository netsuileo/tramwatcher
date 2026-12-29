package org.compactpocketapps.tramwatcher

import androidx.compose.animation.core.snap
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.io.IOException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(dataDirectory: String, cacheDirectory: String) {
    val searchText = rememberTextFieldState()
    val searchBarState = rememberSearchBarState(
        animationSpecForExpand = snap(),
        animationSpecForCollapse = snap(),
    )
    val store = remember { StationStore(dataDirectory, cacheDirectory) }
    val service = remember { TransitService(store) }
    val scope = rememberCoroutineScope()
    DisposableEffect(service) { onDispose { service.close() } }
    var catalog by remember { mutableStateOf<LoadState<StationCatalog>>(LoadState.Loading) }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var favorites by remember { mutableStateOf(emptyMap<String, Station>()) }
    var saveFailed by remember { mutableStateOf(false) }
    var favoritesLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        favorites = store.readFavorites()
        favoritesLoaded = true
    }
    LaunchedEffect(catalog, favoritesLoaded) {
        if (favoritesLoaded && catalog == LoadState.Loading) catalog = service.loadCatalog()
    }
    val stationListState = rememberLazyListState()
    val favoriteListState = rememberLazyListState()

    LaunchedEffect(searchText.text.toString()) {
        stationListState.requestScrollToItem(0)
    }

    val setFavorite: (Station, Boolean) -> Unit = { station, checked ->
        val updated = if (checked) favorites + (station.id to station) else favorites - station.id
        favorites = updated
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                store.saveFavorites(updated.values)
            } catch (_: IOException) {
                saveFailed = true
            }
        }
    }
    val goBack: () -> Unit = { selectedStation = null }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = selectedStation != null,
        onBackCompleted = goBack,
    )

    TramwatcherTheme {
        if (saveFailed) {
            AlertDialog(
                onDismissRequest = { saveFailed = false },
                text = { Text("Could not save favorites. Changes may be lost when you close the app.") },
                confirmButton = { TextButton(onClick = { saveFailed = false }) { Text("OK") } },
            )
        }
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
