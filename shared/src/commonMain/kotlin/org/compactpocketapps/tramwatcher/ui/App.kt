package org.compactpocketapps.tramwatcher.ui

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
import androidx.compose.runtime.SideEffect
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
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService
import org.compactpocketapps.tramwatcher.storage.StationStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    dataDirectory: String,
    cacheDirectory: String,
    onStatusBarAppearance: (isThemeLight: Boolean) -> Unit = {},
) {
    val store = remember { StationStore(dataDirectory, cacheDirectory) }
    val service = remember { TransitService(store) }
    DisposableEffect(service) { onDispose { service.close() } }

    val scope = rememberCoroutineScope()
    val favoriteListState = rememberLazyListState()
    var favorites by remember { mutableStateOf(emptyMap<String, Station>()) }
    var favoritesLoaded by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        store.removeExpiredCaches()
        favorites = store.readFavorites()
        favoritesLoaded = true
    }

    fun setFavorite(
        station: Station,
        checked: Boolean,
    ) {
        val updated =
            if (checked) {
                favorites + (station.id to station)
            } else {
                favorites - station.id
            }
        favorites = updated
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                store.saveFavorites(updated.values)
            } catch (_: IOException) {
                saveFailed = true
            }
        }
    }

    var catalog by remember { mutableStateOf<LoadState<StationCatalog>>(LoadState.Loading) }
    LaunchedEffect(catalog, favoritesLoaded) {
        if (favoritesLoaded && catalog == LoadState.Loading) catalog = service.loadCatalog()
    }

    val searchText = rememberTextFieldState()
    val searchBarState =
        rememberSearchBarState(
            animationSpecForExpand = snap(),
            animationSpecForCollapse = snap(),
        )
    val searchListState = rememberLazyListState()
    LaunchedEffect(searchText.text.toString()) {
        searchListState.requestScrollToItem(0)
    }

    var selectedStation by remember { mutableStateOf<Station?>(null) }
    SideEffect {
        // Use light status bar icons when station screen is displayed
        onStatusBarAppearance(selectedStation == null)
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
                catalog = catalog,
                searchListState = searchListState,
                favorites = favorites,
                favoriteListState = favoriteListState,
                onRetryCatalog = { if (catalog is LoadState.Error) catalog = LoadState.Loading },
                onFavoriteChange = ::setFavorite,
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
