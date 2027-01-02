package org.compactpocketapps.tramwatcher.service

import kotlinx.io.IOException
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.api.PortalApi
import org.compactpocketapps.tramwatcher.api.PortalApiException
import org.compactpocketapps.tramwatcher.api.StationRouteResponse
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.StationCatalog
import org.compactpocketapps.tramwatcher.model.StationRoute
import org.compactpocketapps.tramwatcher.model.Subroute
import org.compactpocketapps.tramwatcher.model.Timetable
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.time.Clock

internal sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data class Ready<T>(
        val data: T,
    ) : LoadState<T>

    data class Error(
        val message: String,
    ) : LoadState<Nothing>
}

internal class TransitService(
    private val store: TransitStore,
    private val api: PortalApi = PortalApi(),
) {
    suspend fun loadCatalog(): LoadState<StationCatalog> =
        load {
            val stations = store.readCatalog() ?: downloadCatalog()
            StationCatalog(stations)
        }

    suspend fun predictions(station: Station): LoadState<Predictions> =
        load {
            val forecasts = api.getStationForecasts(station.id.toInt())
            val receivedAt = Clock.System.now()
            Predictions(predictedDepartures(forecasts, receivedAt), receivedAt.cityTime())
        }

    suspend fun routes(station: Station): LoadState<List<StationRoute>> =
        load {
            val stationId = station.id.toInt()
            store.readRoutes(stationId) ?: downloadRoutes(stationId)
        }

    suspend fun subroutes(routeId: Int): LoadState<List<Subroute>> =
        load {
            store.readSubroutes(routeId) ?: api.getRouteById(routeId).also { store.saveSubroutes(routeId, it) }
        }

    suspend fun schedule(
        station: Station,
        routes: List<StationRoute>,
    ): LoadState<Timetable> =
        load {
            loadTimetable(api, store, station.id.toInt(), routes, Clock.System.now())
        }

    fun close() = api.close()

    private suspend fun downloadCatalog(): List<Station> {
        val stations = api.getStations("")
        if (stations.isEmpty()) throw PortalApiException("The portal returned an empty stop list.")

        store.saveCatalog(stations)
        return stations
    }

    private suspend fun downloadRoutes(stationId: Int): List<StationRoute> {
        val routes = stationRoutesFrom(api.getStationRoutes(stationId))
        store.saveRoutes(stationId, routes)
        return routes
    }

    private suspend fun <T> load(request: suspend () -> T): LoadState<T> =
        try {
            LoadState.Ready(request())
        } catch (error: PortalApiException) {
            LoadState.Error(error.message ?: "Could not load portal data.")
        } catch (_: IOException) {
            LoadState.Error("Could not reach the portal. Try again.")
        }
}

internal fun stationRoutesFrom(routes: List<StationRouteResponse>): List<StationRoute> =
    routes
        .map { [number, routeTypeId, id, name] ->
            StationRoute(Transport.forRoute(number, routeTypeId), number, id, name)
        }.distinct()
