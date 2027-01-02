package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import org.compactpocketapps.tramwatcher.model.Station
import kotlin.uuid.Uuid

@Serializable
internal data class NavigationEntry(
    val station: Station,
    val selection: RouteSelection? = null,
    val key: String = Uuid.random().toString(),
)

@Composable
internal fun rememberNavigationState(): NavigationState {
    val history = rememberSerializable { mutableStateOf(emptyList<NavigationEntry>()) }
    val screens = rememberSaveableStateHolder()
    return remember(history, screens) { NavigationState(history, screens) }
}

internal class NavigationState(
    history: MutableState<List<NavigationEntry>>,
    private val screens: SaveableStateHolder,
) {
    private var history by history
    val current: NavigationEntry? get() = history.lastOrNull()

    fun openStation(station: Station) {
        history = history + NavigationEntry(station)
    }

    fun openRoute(selection: RouteSelection) {
        val station = current?.station ?: return
        history = history + NavigationEntry(station, selection)
    }

    fun goBack() {
        val entry = current ?: return
        screens.removeState(entry.key)
        history = history.dropLast(1)
    }

    @Composable
    fun EntryContent(
        entry: NavigationEntry,
        content: @Composable () -> Unit,
    ) {
        screens.SaveableStateProvider(entry.key, content)
    }
}
