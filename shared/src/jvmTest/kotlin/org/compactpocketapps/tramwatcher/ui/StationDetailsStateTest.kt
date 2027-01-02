package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.runBlocking
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.service.LoadState
import org.compactpocketapps.tramwatcher.service.TransitService
import org.compactpocketapps.tramwatcher.service.portal
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StationDetailsStateTest {
    @Test
    fun failedRefreshKeepsTheLastSuccessfulPredictionsUntilRecovery() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            var response = """{"r":"ok","data":[]}"""
            val api = portal { _, _ -> response }
            val service = TransitService(TransitStore(directory.path, directory.path), api)
            val station = Station("12", "Stop")
            val state = StationDetailsState(mutableStateOf(null), mutableIntStateOf(0))
            try {
                state.loadPredictions(service, station)
                val original = state.predictions
                assertIs<LoadState.Ready<*>>(original)
                response = """{"r":"error"}"""
                state.refresh()
                assertTrue(state.refreshing)
                assertSame(original, state.predictions)
                state.loadPredictions(service, station)
                assertFalse(state.refreshing)
                assertTrue(state.predictionRefreshFailed)
                assertSame(original, state.predictions)

                response = """{"r":"ok","data":[]}"""
                state.refresh()
                state.loadPredictions(service, station)
                assertFalse(state.predictionRefreshFailed)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }

    @Test
    fun restorationWaitsForBothLoadsInEitherOrderAndAcceptsErrors() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            val api =
                portal { command, _ ->
                    when (command) {
                        "getStationForecasts.php" -> """{"r":"ok","data":[]}"""
                        "getStationRoutes.php" -> """{"r":"error"}"""
                        else -> error(command)
                    }
                }
            val service = TransitService(TransitStore(directory.path, directory.path), api)
            val station = Station("12", "Stop")
            try {
                val predictionsFirst = StationDetailsState(mutableStateOf(null), mutableIntStateOf(0))
                predictionsFirst.loadPredictions(service, station)
                assertFalse(predictionsFirst.sectionsLoaded)
                predictionsFirst.loadRoutesAndSchedule(service, station)
                assertTrue(predictionsFirst.sectionsLoaded)

                val routesFirst = StationDetailsState(mutableStateOf(null), mutableIntStateOf(0))
                routesFirst.loadRoutesAndSchedule(service, station)
                assertFalse(routesFirst.sectionsLoaded)
                routesFirst.loadPredictions(service, station)
                assertTrue(routesFirst.sectionsLoaded)
            } finally {
                service.close()
                directory.deleteRecursively()
            }
        }
}
