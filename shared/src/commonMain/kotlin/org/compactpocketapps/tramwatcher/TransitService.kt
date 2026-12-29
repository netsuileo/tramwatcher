package org.compactpocketapps.tramwatcher

import kotlinx.io.IOException
import kotlin.time.Clock

internal sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

internal class TransitService(private val store: StationStore, private val api: PortalApi = PortalApi()) {
    suspend fun loadCatalog(): LoadState<StationCatalog> = load {
        val stations = store.readCatalog() ?: downloadCatalog()
        StationCatalog(stations)
    }

    suspend fun predictions(station: Station): LoadState<List<Departure>> = load {
        val forecasts = api.getStationForecasts(station.id.toInt())
        predictedDepartures(forecasts, Clock.System.now())
    }

    suspend fun routes(station: Station): LoadState<List<StationRoute>> = load {
        StationRoute.from(api.getStationRoutes(station.id.toInt()))
    }

    suspend fun schedule(station: Station, routes: List<StationRoute>): LoadState<Timetable> = load {
        loadTimetable(api, station.id.toInt(), routes, Clock.System.now())
    }

    fun close() = api.close()

    private suspend fun downloadCatalog(): List<Station> {
        val stations = api.getStations("")
        if (stations.isEmpty()) throw PortalApiException("The portal returned an empty stop list.")

        try {
            store.saveCatalog(stations)
        } catch (_: IOException) {
            // A cache write failure should not prevent searching a successful download.
        }
        return stations
    }

    private suspend fun <T> load(request: suspend () -> T): LoadState<T> = try {
        LoadState.Ready(request())
    } catch (error: PortalApiException) {
        LoadState.Error(error.message ?: "Could not load portal data.")
    } catch (_: IOException) {
        LoadState.Error("Could not reach the portal. Try again.")
    }
}
