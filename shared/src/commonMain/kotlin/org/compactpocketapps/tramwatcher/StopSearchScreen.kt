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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
internal fun StopSearchScreen(
    searchText: TextFieldState,
    isSearching: Boolean,
    listState: LazyListState,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onStopSelected: (Stop) -> Unit,
) {
    ScreenScaffold(
        topBar = {
            StopSearchAppBar(
                searchText = searchText,
                isSearching = isSearching,
                onOpenSearch = onOpenSearch,
                onCloseSearch = onCloseSearch,
            )
        },
    ) { contentModifier ->
        StopSearchResults(
            query = searchText.text.toString(),
            listState = listState,
            onStopSelected = onStopSelected,
            modifier = contentModifier,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StopSearchAppBar(
    searchText: TextFieldState,
    isSearching: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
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
                    onKeyboardAction = { focusManager.clearFocus() },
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
                SearchStopsButton(onClick = onOpenSearch)
            } else if (searchText.text.isNotEmpty()) {
                ClearSearchButton(onClick = { searchText.clearText() })
            }
        },
    )
}

@Composable
private fun SearchStopsButton(onClick: () -> Unit) {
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
private fun StopSearchResults(
    query: String,
    listState: LazyListState,
    onStopSelected: (Stop) -> Unit,
    modifier: Modifier,
) {
    val search = query.trim()
    val visibleStops = sampleStops.filter { stop ->
        stop.name.contains(search, ignoreCase = true) || stop.id.contains(search)
    }

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sample stops", style = MaterialTheme.typography.titleMedium)

        if (visibleStops.isEmpty()) {
            Text("No stops match your search.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            StopList(
                stops = visibleStops,
                listState = listState,
                onStopSelected = onStopSelected,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StopList(
    stops: List<Stop>,
    listState: LazyListState,
    onStopSelected: (Stop) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(modifier = modifier, state = listState) {
        items(stops, key = { it.id }) { stop ->
            ListItem(
                modifier = Modifier.clickable(role = Role.Button) { onStopSelected(stop) },
                headlineContent = { Text(stop.name) },
                supportingContent = { Text("Stop #${stop.id}") },
            )
        }
    }
}

internal data class Stop(val id: String, val name: String)

private val sampleStops = listOf(
    Stop("1001", "Central Station"),
    Stop("1002", "Market Square"),
    Stop("1003", "City Hall"),
    Stop("1004", "Riverside Park"),
    Stop("1005", "Museum District"),
    Stop("1006", "University"),
    Stop("1007", "Botanic Gardens"),
    Stop("1008", "West End"),
    Stop("1009", "Old Town"),
    Stop("1010", "Central Station"),
    Stop("1011", "Harbour Road"),
    Stop("1012", "Depot Junction"),
)
