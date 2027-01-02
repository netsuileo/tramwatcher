package org.compactpocketapps.tramwatcher.ui

import androidx.compose.animation.core.snap
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSearchState(service: TransitService): SearchState {
    val scope = rememberCoroutineScope()
    val text = rememberTextFieldState()
    val bar =
        rememberSearchBarState(
            animationSpecForExpand = snap(),
            animationSpecForCollapse = snap(),
        )
    val resultsList = rememberLazyListState()
    val favoritesList = rememberLazyListState()
    val state = remember(service) { SearchState(service, scope, text, bar, resultsList, favoritesList) }
    LaunchedEffect(state.expanded) {
        if (!state.expanded) state.clear()
    }
    LaunchedEffect(state) {
        // The first emission may be a restored query with its own scroll position.
        snapshotFlow { state.query }.drop(1).collect { resultsList.requestScrollToItem(0) }
    }
    return state
}

@OptIn(ExperimentalMaterial3Api::class)
internal class SearchState(
    private val service: TransitService,
    private val scope: CoroutineScope,
    val input: TextFieldState,
    val bar: SearchBarState,
    val resultsList: LazyListState,
    val favoritesList: LazyListState,
) {
    val query: String get() = input.text.toString()
    val expanded: Boolean get() = bar.currentValue == SearchBarValue.Expanded
    var catalog by mutableStateOf<LoadState<StationCatalog>>(LoadState.Loading)
        private set

    suspend fun loadCatalog() {
        catalog = service.loadCatalog()
    }

    fun retryCatalog() {
        if (catalog !is LoadState.Error) return
        catalog = LoadState.Loading
        scope.launch { loadCatalog() }
    }

    fun collapse() {
        scope.launch { bar.animateToCollapsed() }
    }

    fun clear() = input.clearText()
}
