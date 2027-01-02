package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.Predictions
import org.compactpocketapps.tramwatcher.service.TransitService

@Composable
internal fun rememberStationDetailsState(
    service: TransitService,
    station: Station,
): StationDetailsState {
    val expandedHeader = rememberSaveable { mutableStateOf<String?>(null) }
    val refreshCount = remember { mutableIntStateOf(0) }
    val state =
        remember(station.id) {
            StationDetailsState(expandedHeader, refreshCount)
        }
    LaunchedEffect(state, refreshCount.intValue) { state.loadPredictions(service, station) }
    LaunchedEffect(state, refreshCount.intValue) { state.loadRoutesAndSchedule(service, station) }
    return state
}

internal class StationDetailsState(
    expandedHeader: MutableState<String?>,
    private val refreshCount: MutableIntState,
) {
    var expandedHeader by expandedHeader
        private set
    var routes by mutableStateOf<LoadState<List<StationRoute>>>(LoadState.Loading)
        private set
    var predictions by mutableStateOf<LoadState<Predictions>>(LoadState.Loading)
        private set
    var predictionRefreshFailed by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var schedule by mutableStateOf<LoadState<Timetable>>(LoadState.Loading)
        private set

    val sectionsLoaded: Boolean
        get() = routes != LoadState.Loading && predictions != LoadState.Loading && schedule != LoadState.Loading

    val refreshEnabled: Boolean
        get() = !refreshing && predictions != LoadState.Loading && routes != LoadState.Loading

    fun expandHeader(header: String?) {
        expandedHeader = header
    }

    fun refresh() {
        refreshing = true
        refreshCount.intValue++
    }

    suspend fun loadPredictions(
        service: TransitService,
        station: Station,
    ) {
        val result = service.predictions(station)
        predictionRefreshFailed = result is LoadState.Error && predictions is LoadState.Ready
        if (!predictionRefreshFailed) predictions = result
        refreshing = false
    }

    suspend fun loadRoutesAndSchedule(
        service: TransitService,
        station: Station,
    ) {
        val routeResult = service.routes(station)
        routes = routeResult
        schedule =
            when (routeResult) {
                is LoadState.Ready -> service.schedule(station, routeResult.data)
                is LoadState.Error -> routeResult
                LoadState.Loading -> LoadState.Loading
            }
    }
}
