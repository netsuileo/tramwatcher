package org.compactpocketapps.tramwatcher

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.io.IOException

@Composable
fun App() {
    val searchText = rememberTextFieldState()

    var searchRequest by remember { mutableStateOf<StationSearchRequest?>(null) }
    var searchState by remember { mutableStateOf<StationSearchState>(StationSearchState.Idle) }
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var favoriteStations by remember { mutableStateOf(emptyList<Station>()) }
    val stationListState = rememberLazyListState()
    val favoriteListState = rememberLazyListState()

    val submittedRequest = searchRequest
    LaunchedEffect(submittedRequest) {
        val request = submittedRequest ?: return@LaunchedEffect
        val portalApi = PortalApi()
        val result = try {
            val stations = portalApi.getStations(request.query).distinctBy { it.id }
            StationSearchState.Results(request.query, stations)
        } catch (error: PortalApiException) {
            StationSearchState.Error(error.message ?: "The portal could not complete the search.")
        } catch (_: IOException) {
            StationSearchState.Error("Could not reach the portal. Try again.")
        } finally {
            portalApi.close()
        }
        if (searchRequest === request) {
            searchState = result
        }
    }

    val submitSearch: () -> Unit = {
        if (searchState != StationSearchState.Loading) {
            stationListState.requestScrollToItem(0)
            searchState = StationSearchState.Loading
            searchRequest = StationSearchRequest(searchText.text.toString().trim())
        }
    }

    val clearSearch: () -> Unit = {
        searchRequest = null
        searchState = StationSearchState.Idle
        searchText.clearText()
    }
    val goBack: () -> Unit = {
        if (selectedStation != null) {
            selectedStation = null
        } else {
            clearSearch()
            isSearching = false
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = selectedStation != null || isSearching,
        onBackCompleted = goBack,
    )

    TramwatcherTheme {
        val station = selectedStation
        if (station == null) {
            StationSearchScreen(
                searchText = searchText,
                isSearching = isSearching,

                searchState = searchState,
                listState = stationListState,
                favoriteStations = favoriteStations,
                favoriteListState = favoriteListState,

                onSearch = submitSearch,
                onOpenSearch = { isSearching = true },
                onClearSearch = clearSearch,
                onCloseSearch = goBack,
                onStationSelected = { selectedStation = it },
            )
        } else {
            StationDetailsScreen(
                station = station,
                isFavorite = favoriteStations.any { it.id == station.id },
                onFavoriteChange = { isFavorite ->
                    favoriteStations = if (isFavorite) {
                        (favoriteStations + station).distinctBy { it.id }
                    } else {
                        favoriteStations.filterNot { it.id == station.id }
                    }
                },
                onBack = goBack,
            )
        }
    }
}

private class StationSearchRequest(val query: String)
