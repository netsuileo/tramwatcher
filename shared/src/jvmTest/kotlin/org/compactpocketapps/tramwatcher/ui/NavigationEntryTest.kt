package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import org.compactpocketapps.tramwatcher.model.Station
import org.compactpocketapps.tramwatcher.model.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class NavigationEntryTest {
    @Test
    fun restoresStopRouteStopHistoryWithIndependentStateKeys() {
        val origin = Station("5781", "Origin", 90)
        val route = RouteSelection(443, Transport.BUS, "65", 4041)
        val destination = Station("5782", "Destination")
        val removed = mutableListOf<Any>()
        val screens =
            object : SaveableStateHolder {
                @Composable
                override fun SaveableStateProvider(
                    key: Any,
                    content: @Composable () -> Unit,
                ) = content()

                override fun removeState(key: Any) {
                    removed.add(key)
                }
            }
        val history = mutableStateOf(emptyList<NavigationEntry>())
        val navigation = NavigationState(history, screens)
        navigation.openStation(origin)
        navigation.openRoute(route)
        navigation.openStation(destination)

        val restored = decodeFromSavedState<List<NavigationEntry>>(encodeToSavedState(history.value))
        val resumed = NavigationState(mutableStateOf(restored), screens)
        assertEquals(history.value, restored)
        assertEquals(3, restored.map { it.key }.distinct().size)
        assertEquals(destination, resumed.current?.station)
        resumed.goBack()
        assertEquals(route, resumed.current?.selection)
        assertEquals(origin, resumed.current?.station)
        resumed.openStation(destination)
        assertNotEquals(restored.last().key, resumed.current?.key)
        assertEquals(listOf<Any>(restored.last().key), removed)
        resumed.goBack()
        resumed.goBack()
        assertEquals(restored.first(), resumed.current)
        resumed.goBack()
        assertNull(resumed.current)
    }
}
