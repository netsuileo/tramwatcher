package org.compactpocketapps.tramwatcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.service.TransitService

private enum class Tab {
    Search,
    Settings,
}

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
    var tab by rememberSaveable { mutableStateOf(Tab.Search) }
    LaunchedEffect(store) {
        store.removeExpiredCaches()
        favorites.load()
        search.loadCatalog()
    }

    val detail = navigation.current
    SideEffect { onStatusBarAppearance(detail == null) }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = detail != null || tab == Tab.Settings,
        onBackCompleted = {
            if (tab == Tab.Settings) {
                tab = Tab.Search
            } else {
                navigation.goBack()
            }
        },
    )

    TramwatcherTheme {
        if (favorites.saveFailed) {
            AlertDialog(
                onDismissRequest = favorites::dismissError,
                text = { Text("Could not save favorites. Changes may be lost when you close the app.") },
                confirmButton = { TextButton(onClick = favorites::dismissError) { Text("OK") } },
            )
        }
        Scaffold(
            bottomBar = {
                ShortNavigationBar {
                    ShortNavigationBarItem(
                        selected = tab == Tab.Search,
                        onClick = { tab = Tab.Search },
                        iconPosition = NavigationItemIconPosition.Start,
                        icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text("Search") },
                    )
                    ShortNavigationBarItem(
                        selected = tab == Tab.Settings,
                        onClick = { tab = Tab.Settings },
                        iconPosition = NavigationItemIconPosition.Start,
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Settings") },
                    )
                }
            },
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) {
                when {
                    tab == Tab.Settings -> {
                        SettingsScreen()
                    }

                    detail == null -> {
                        StationSearchScreen(search, favorites, navigation::openStation)
                    }

                    else -> {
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
        }
    }
}
