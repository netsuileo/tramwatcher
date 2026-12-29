package org.compactpocketapps.tramwatcher


import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState


@Composable
fun App() {
    val searchText = rememberTextFieldState()
    var isSearching by rememberSaveable { mutableStateOf(false) }
    var selectedStop by remember { mutableStateOf<Stop?>(null) }
    val stopListState = rememberLazyListState()

    val goBack: () -> Unit = {
        if (selectedStop != null) {
            selectedStop = null
        } else {
            searchText.clearText()
            isSearching = false
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = selectedStop != null || isSearching,
        onBackCompleted = goBack,
    )

    TramwatcherTheme {
        val stop = selectedStop
        if (stop == null) {
            StopSearchScreen(
                searchText = searchText,
                isSearching = isSearching,
                listState = stopListState,
                onOpenSearch = { isSearching = true },
                onCloseSearch = goBack,
                onStopSelected = { selectedStop = it },
            )
        } else {
            StopDetailsScreen(stop = stop, onBack = goBack)
        }
    }
}
