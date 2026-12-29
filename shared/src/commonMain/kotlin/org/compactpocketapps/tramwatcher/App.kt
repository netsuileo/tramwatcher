package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.delay
import kotlinx.io.IOException

private const val SEARCH_DEBOUNCE_MS = 400L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val searchText = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val query = searchText.text.toString().trim()
    var searchState by remember(query) {
        mutableStateOf<StationSearchState>(if (query.isEmpty()) StationSearchState.Idle else StationSearchState.Waiting)
    }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var favorites by remember { mutableStateOf(emptyMap<String, Station>()) }
    val stationListState = rememberLazyListState()
    val favoriteListState = rememberLazyListState()

    // A changed query cancels the previous delay or request. Enter skips the delay.
    LaunchedEffect(query, searchState) {
        when (searchState) {
            StationSearchState.Waiting -> {
                delay(SEARCH_DEBOUNCE_MS)
                searchState = StationSearchState.Loading
            }

            StationSearchState.Loading -> {
                stationListState.requestScrollToItem(0)
                searchState = searchStations(query)
            }

            else -> Unit
        }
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
                searchState = searchState,
                listState = stationListState,
                favorites = favorites,
                favoriteListState = favoriteListState,

                onSearch = {
                    if (query.isNotEmpty() && searchState !is StationSearchState.Results) {
                        searchState = StationSearchState.Loading
                    }
                },
                onFavoriteChange = setFavorite,
                onStationSelected = { selectedStation = it },
            )
        } else {
            StationDetailsScreen(
                station = station,
                isFavorite = station.id in favorites,
                onFavoriteChange = { setFavorite(station, it) },
                onBack = goBack,
            )
        }
    }
}

private suspend fun searchStations(query: String): StationSearchState {
    val api = PortalApi()
    return try {
        val stations = api.getStations(query).distinctBy { it.id }
        StationSearchState.Results(stations)
    } catch (error: PortalApiException) {
        StationSearchState.Error(error.message ?: "The portal could not complete the search.")
    } catch (_: IOException) {
        StationSearchState.Error("Could not reach the portal. Try again.")
    } finally {
        api.close()
    }
}
