package org.compactpocketapps.tramwatcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.model.Station

@Composable
internal fun rememberFavoritesState(store: TransitStore): FavoritesState {
    val scope = rememberCoroutineScope()
    return remember(store) { FavoritesState(store, scope) }
}

internal class FavoritesState(
    private val store: TransitStore,
    private val scope: CoroutineScope,
) {
    var loaded by mutableStateOf(false)
        private set
    var stations by mutableStateOf(emptyMap<String, Station>())
        private set
    var saveFailed by mutableStateOf(false)
        private set

    suspend fun load() {
        stations = store.readFavorites()
        loaded = true
    }

    fun setFavorite(
        station: Station,
        checked: Boolean,
    ) {
        if (!loaded) return
        val updated = if (checked) stations + (station.id to station) else stations - station.id
        stations = updated
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                store.saveFavorites(updated.values)
            } catch (_: IOException) {
                saveFailed = true
            }
        }
    }

    fun dismissError() {
        saveFailed = false
    }
}
