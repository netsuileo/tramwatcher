package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService

@Composable
internal fun rememberRouteState(
    service: TransitService,
    routeId: Int,
): RouteState {
    val previousExpanded = rememberSaveable { mutableStateOf(false) }
    val nextExpanded = rememberSaveable { mutableStateOf(true) }
    val state = remember(service, routeId) { RouteState(previousExpanded, nextExpanded) }
    LaunchedEffect(state) { state.load(service, routeId) }
    return state
}

internal class RouteState(
    previousExpanded: MutableState<Boolean>,
    nextExpanded: MutableState<Boolean>,
) {
    var previousExpanded by previousExpanded
        private set
    var nextExpanded by nextExpanded
        private set
    var result by mutableStateOf<LoadState<List<Subroute>>>(LoadState.Loading)
        private set

    suspend fun load(
        service: TransitService,
        routeId: Int,
    ) {
        result = service.subroutes(routeId)
    }

    fun stops(
        selection: RouteSelection,
        stationId: String,
    ): List<Station> {
        val subroutes = (result as? LoadState.Ready)?.data ?: return emptyList()
        return selection.resolve(subroutes, stationId)?.stations.orEmpty()
    }

    fun togglePrevious() {
        previousExpanded = !previousExpanded
    }

    fun toggleNext() {
        nextExpanded = !nextExpanded
    }
}
