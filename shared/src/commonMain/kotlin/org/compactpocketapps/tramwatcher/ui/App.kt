package org.compactpocketapps.tramwatcher.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.service.TransitService

@Composable
fun App(
    dataDirectory: String,
    cacheDirectory: String,
    onStatusBarAppearance: (isThemeLight: Boolean) -> Unit = {},
) {
    val store = remember { TransitStore(dataDirectory, cacheDirectory) }
    val service = remember { TransitService(store) }
    DisposableEffect(service) { onDispose { service.close() } }

    val favorites = rememberFavoritesState(store)
    val search = rememberSearchState(service)
    val navigation = rememberNavigationState()
    LaunchedEffect(store) {
        store.removeExpiredCaches()
        favorites.load()
        search.loadCatalog()
    }

    val detail = navigation.current
    SideEffect { onStatusBarAppearance(detail == null) }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = detail != null,
        onBackCompleted = navigation::goBack,
    )

    TramwatcherTheme {
        if (favorites.saveFailed) {
            AlertDialog(
                onDismissRequest = favorites::dismissError,
                text = { Text("Could not save favorites. Changes may be lost when you close the app.") },
                confirmButton = { TextButton(onClick = favorites::dismissError) { Text("OK") } },
            )
        }
        if (detail == null) {
            StationSearchScreen(search, favorites, navigation::openStation)
        } else {
            navigation.EntryContent(detail) {
                if (detail.selection == null) {
                    StationDetailsScreen(
                        service = service,
                        station = detail.station,
                        favorites = favorites,
                        onRouteSelected = navigation::openRoute,
                        onBack = navigation::goBack,
                    )
                } else {
                    RouteScreen(
                        service = service,
                        station = detail.station,
                        selection = detail.selection,
                        onStationSelected = navigation::openStation,
                        onBack = navigation::goBack,
                    )
                }
            }
        }
    }
}
